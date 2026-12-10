package com.cubeye.alg

import android.content.Context
import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.Predicates
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AlgCaseJson(
    val id: String,
    val title: String = id,
    val group: String = "",
    val goal: String = "",
    val setup: String = "",
    val algs: List<String> = emptyList(),
) {
    val primaryAlg: String? get() = algs.firstOrNull()
}

@Serializable
data class AlgSetJson(
    val id: String,
    val title: String,
    val method: String = "",
    val puzzle: String = "",
    val source: String = "",
    val cases: List<AlgCaseJson> = emptyList(),
)

data class AlgSet(
    val json: AlgSetJson,
) {
    val id: String get() = json.id
    val title: String get() = json.title
    val cases: List<AlgCaseJson> get() = json.cases
}

/**
 * Loads the bundled algorithm catalogue. All data is on-device; nothing leaves
 * the phone. Sources are credited per set in the JSON metadata and in the About
 * screen (SpeedCubeDB / CubeSkills via MIT-licensed community datasets).
 */
class AlgRepository private constructor(
    val sets: Map<String, AlgSet>,
) {
    fun set(id: String): AlgSet? = sets[id]
    fun casesFor(id: String): List<AlgCaseJson> = sets[id]?.cases ?: emptyList()
    fun all(): List<AlgSet> = sets.values.sortedBy { it.title }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        fun fromJsonTexts(texts: Map<String, String>): AlgRepository {
            val sets = LinkedHashMap<String, AlgSet>()
            for ((name, text) in texts) {
                val parsed = runCatching { json.decodeFromString<AlgSetJson>(text) }.getOrNull() ?: continue
                if (parsed.cases.isEmpty()) continue
                sets[parsed.id.ifBlank { name.substringBeforeLast('.') }] = AlgSet(parsed)
            }
            return AlgRepository(sets)
        }

        fun fromAssets(context: Context): AlgRepository {
            val assets = context.assets
            val names = assets.list("algs").orEmpty().filter { it.endsWith(".json") }
            val texts = LinkedHashMap<String, String>()
            for (n in names) {
                texts[n] = assets.open("algs/$n").bufferedReader().use { it.readText() }
            }
            return fromJsonTexts(texts)
        }
    }
}

enum class CaseKind { OLL, PLL, COLL, CMLL, ZBLL, LSE, ELL }

data class RecognizedCase(
    val setId: String,
    val case: AlgCaseJson,
    /** Algorithm as published. */
    val alg: String,
    val alternatives: List<String>,
    val signature: String,
    /**
     * Algorithm adapted to the cube's current orientation: optional whole-cube
     * rotation + AUF + alg + inverse rotation. This is what the user executes.
     */
    val formula: String,
)

/**
 * Case recogniser that is invariant under all 24 whole-cube orientations.
 *
 * For every case we take the published algorithm, apply it to a solved cube,
 * and keep the resulting state as the case representative. This guarantees that
 * the algorithm really solves the state (including the subtle behaviour of
 * algorithms containing x/y/z rotations or M/S slices), unlike deriving a state
 * from a raw token-reversal.
 */
class CaseRecognizer(private val repo: AlgRepository) {

    data class Indexed(val case: AlgCaseJson, val alg: String, val auf: Int)

    private val indexes = HashMap<String, Map<String, Indexed>>()
    private val kinds = mapOf(
        "oll" to CaseKind.OLL,
        "pll" to CaseKind.PLL,
        "coll" to CaseKind.COLL,
        "cmll" to CaseKind.CMLL,
        "zbll" to CaseKind.ZBLL,
        "lse" to CaseKind.LSE,
    )

    var collisions: Int = 0
        private set
    var indexedCases: Int = 0
        private set

    fun kindFor(setId: String): CaseKind? = kinds[setId]

    /** First valid representative state for a case (used by tests and the UI). */
    fun stateFor(case: AlgCaseJson, kind: CaseKind): FaceletCube? =
        candidateStates(case, kind).firstOrNull()?.first

    fun recognize(input: CubieCube, setId: String): RecognizedCase? {
        val kind = kinds[setId] ?: return null
        val index = indexFor(setId) ?: return null
        val inputFace = FaceletCube.fromCubie(input)
        for (rot in Rotations.all) {
            var st = Notation.rotate(inputFace, rot.matrix)
            for (u in 0..3) {
                val c = runCatching { st.toCubie() }.getOrNull()
                if (c != null && precondition(c, kind)) {
                    val sig = signature(c, kind)
                    val hit = index[sig]
                    if (hit != null) {
                        val undo = when (hit.auf) {
                            1 -> "U'"
                            2 -> "U2"
                            3 -> "U"
                            else -> ""
                        }
                        val formula = listOf(rot.alg, undo, hit.alg, rot.inverseAlg)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        return RecognizedCase(
                            setId = setId,
                            case = hit.case,
                            alg = hit.alg,
                            alternatives = hit.case.algs,
                            signature = sig,
                            formula = formula,
                        )
                    }
                }
                st = st.apply("U")
            }
        }
        return null
    }

    @Synchronized
    fun indexFor(setId: String): Map<String, Indexed>? {
        indexes[setId]?.let { return it }
        val set = repo.set(setId) ?: return null
        val kind = kinds[setId] ?: return null
        val map = HashMap<String, Indexed>()
        for (case in set.cases) {
            val candidates = candidateStates(case, kind)
            var added = false
            for ((state, alg) in candidates) {
                var st = state
                for (u in 0..3) {
                    val c = runCatching { st.toCubie() }.getOrNull()
                    if (c != null && precondition(c, kind)) {
                        val sig = signature(c, kind)
                        val prev = map.putIfAbsent(sig, Indexed(case, alg, u))
                        if (prev != null && prev.case.id != case.id) collisions++
                        added = true
                    }
                    st = st.apply("U")
                }
                if (added) break
            }
            if (added) indexedCases++
        }
        indexes[setId] = map
        return map
    }

    // ------------------------------------------------------------------

    private fun candidateStates(case: AlgCaseJson, kind: CaseKind): List<Pair<FaceletCube, String>> {
        val out = ArrayList<Pair<FaceletCube, String>>()
        val seeds = ArrayList<Pair<FaceletCube, String>>()
        for (alg in case.algs) {
            val st = runCatching { Notation.inverseState(FaceletCube.solved(), alg) }.getOrNull() ?: continue
            seeds += st to alg
        }
        for ((raw, alg) in seeds) {
            for (rot in Rotations.all) {
                val st = Notation.rotate(raw, rot.matrix)
                val c = runCatching { st.toCubie() }.getOrNull() ?: continue
                if (!precondition(c, kind)) continue
                val after = runCatching { Notation.applyWithRotationUndo(st, alg).toCubie() }.getOrNull() ?: continue
                if (!targetOk(after, kind)) continue
                out += st to alg
                break
            }
            if (out.isNotEmpty()) break
        }
        return out
    }

    private fun targetOk(after: CubieCube, kind: CaseKind): Boolean = when (kind) {
        CaseKind.OLL -> Predicates.f2lSolved(after) && Predicates.ollSolved(after)
        CaseKind.PLL -> after.isSolvedUpToRotation()
        CaseKind.COLL -> Predicates.f2lSolved(after) && Predicates.edgesOriented(after) &&
            Predicates.allCornersSolved(after, 0..3)
        CaseKind.CMLL -> Predicates.rouxBlocksSolved(after) && Predicates.cmllSolved(after)
        CaseKind.ZBLL -> after.isSolvedUpToRotation()
        CaseKind.LSE -> Predicates.rouxBlocksSolved(after) && Predicates.cmllSolved(after) &&
            Predicates.lseSolved(after)
        CaseKind.ELL -> Predicates.f2lSolved(after) && Predicates.cornersSolvedUpToAuf(after) &&
            Predicates.lseSolved(after)
    }

    private fun precondition(c: CubieCube, kind: CaseKind): Boolean = when (kind) {
        CaseKind.OLL -> Predicates.f2lSolved(c) && !Predicates.ollSolved(c)
        CaseKind.PLL -> Predicates.f2lSolved(c) && Predicates.ollSolved(c) && !c.isSolved()
        CaseKind.COLL -> Predicates.f2lSolved(c) && Predicates.edgesOriented(c) &&
            !Predicates.allCornersSolved(c, 0..3)
        CaseKind.CMLL -> Predicates.rouxBlocksSolved(c) && !Predicates.cmllSolved(c)
        CaseKind.ZBLL -> Predicates.f2lSolved(c) && Predicates.edgesOriented(c) &&
            !Predicates.ollSolved(c)
        CaseKind.LSE -> Predicates.rouxBlocksSolved(c) && Predicates.cmllSolved(c) &&
            !Predicates.lseSolved(c)
        CaseKind.ELL -> Predicates.f2lSolved(c) && Predicates.cornersSolvedUpToAuf(c) &&
            !Predicates.lseSolved(c)
    }

    private fun signature(c: CubieCube, kind: CaseKind): String = when (kind) {
        CaseKind.OLL -> "O|" + (0..3).joinToString(",") { c.co[it].toString() } + "|" +
            (0..3).joinToString(",") { c.eo[it].toString() }
        CaseKind.PLL -> "P|" + (0..3).joinToString(",") { c.cp[it].toString() } + "|" +
            (0..3).joinToString(",") { c.ep[it].toString() }
        CaseKind.COLL -> "C|" + (0..3).joinToString(",") { c.cp[it].toString() } + "|" +
            (0..3).joinToString(",") { c.co[it].toString() }
        CaseKind.CMLL -> "M|" + (0..3).joinToString(",") { c.cp[it].toString() } + "|" +
            (0..3).joinToString(",") { c.co[it].toString() }
        CaseKind.ZBLL -> "Z|" + (0..3).joinToString(",") { c.cp[it].toString() } + "|" +
            (0..3).joinToString(",") { c.co[it].toString() } + "|" +
            (0..3).joinToString(",") { c.ep[it].toString() } + "|" +
            (0..3).joinToString(",") { c.eo[it].toString() }
        CaseKind.LSE -> "L|" + Predicates.LSE_EDGES.joinToString(",") {
            "${c.ep[it]}:${c.eo[it]}"
        }
        CaseKind.ELL -> "E|" + (0..3).joinToString(",") { c.ep[it].toString() } + "|" +
            (0..3).joinToString(",") { c.eo[it].toString() }
    }
}
