package com.cubeye.alg

import android.content.Context
import com.cubeye.cube.CubieCube
import com.cubeye.cube.CubieMove
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.cube.asMove
import com.cubeye.method.Predicates
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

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
    /** [formula] first, then the other algorithms of the case adapted the same way. */
    val alternatives: List<String>,
    val signature: String,
    /**
     * Algorithm adapted to the cube's current orientation: optional whole-cube
     * rotation + AUF + alg + rotation back + AUF. This is what the user executes;
     * the cube always ends up held as it started.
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

    /** [auf] is the number of U turns still needed after [alg] to finish the case. */
    data class Indexed(val case: AlgCaseJson, val alg: String, val auf: Int)

    /** An algorithm that ends with the cube held as it started, and its net effect. */
    private class ClosedAlg(val text: String, val effect: CubieMove)

    private val indexes = HashMap<String, Map<String, Indexed>>()
    private val closedAlgs = ConcurrentHashMap<String, ClosedAlg>()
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
        representative(case, kind)?.first

    fun recognize(input: CubieCube, setId: String): RecognizedCase? {
        val kind = kinds[setId] ?: return null
        val index = indexFor(setId) ?: return null
        for (rot in Rotations.all) {
            val start = if (rot.alg.isBlank()) input else heldAs(input, rot)
            val signature = uTurns.map { start.apply(it) }
                .filter { precondition(it, kind) }
                .map { signature(it, kind) }
                .firstOrNull { it in index } ?: continue
            val entry = index.getValue(signature)
            val body = adapt(start, entry.alg, kind) ?: continue
            fun held(formula: String) = joinAlgs(rot.alg, formula, rot.inverseAlg)
            return RecognizedCase(
                setId = setId,
                case = entry.case,
                alg = entry.alg,
                alternatives = (listOf(body) + entry.case.algs.filter { it != entry.alg }
                    .mapNotNull { adapt(start, it, kind) }).distinct().map(::held),
                signature = signature,
                formula = held(body),
            )
        }
        return null
    }

    /**
     * Turns a published algorithm into the sequence that really finishes [start]:
     * AUF before, algorithm, rotation back to the initial grip, AUF after.
     */
    private fun adapt(start: CubieCube, alg: String, kind: CaseKind): String? {
        val closed = runCatching { closed(alg, kind) }.getOrNull() ?: return null
        // Fewest extra turns first: none, only before, only after, both.
        for ((pre, post) in AUF_PAIRS) {
            val after = start.apply(uTurns[pre]).apply(closed.effect).apply(uTurns[post])
            if (targetOk(after, kind)) return joinAlgs(AUF[pre], closed.text, AUF[post])
        }
        return null
    }

    private fun closed(alg: String, kind: CaseKind): ClosedAlg {
        val roux = kind == CaseKind.CMLL || kind == CaseKind.LSE
        return closedAlgs.getOrPut(if (roux) "roux|$alg" else alg) {
            // Some Roux algorithms end with the M slice half a turn away. The blocks
            // are fine and only the slice has to come back, not the whole cube.
            val slice = if (roux && !endsHome(alg) && endsHome("$alg M2")) "$alg M2" else alg
            val text = joinAlgs(slice, Notation.closingRotation(slice))
            ClosedAlg(text, FaceletCube.solved().apply(text).toCubie().asMove())
        }
    }

    private fun endsHome(alg: String): Boolean =
        Notation.applyWithRotationUndo(FaceletCube.solved(), alg).centresHome()

    /** The same cube after turning it by [rot], with the colours named after the new faces. */
    private fun heldAs(input: CubieCube, rot: Rotations.Rotation): CubieCube {
        val turned = Notation.rotate(FaceletCube.fromCubie(input), rot.matrix).stickers
        val names = IntArray(6)
        for (face in 0..5) names[turned[face * 9 + 4]] = face
        return FaceletCube.fromFaces(IntArray(54) { names[turned[it]] }).toCubie()
    }

    private fun joinAlgs(vararg parts: String): String =
        parts.filter { it.isNotBlank() }.joinToString(" ")

    @Synchronized
    fun indexFor(setId: String): Map<String, Indexed>? {
        indexes[setId]?.let { return it }
        val set = repo.set(setId) ?: return null
        val kind = kinds[setId] ?: return null
        val map = HashMap<String, Indexed>()
        for (case in set.cases) {
            val (state, alg) = representative(case, kind) ?: continue
            val base = state.toCubie().asMove()
            var added = false
            // The algorithm may leave the last layer 0-3 U turns away from done, so
            // each of those states belongs to the case too. The AUF before the
            // algorithm is tried at lookup time.
            for (post in 0..3) {
                val c = CubieCube.SOLVED.apply(uTurns[(4 - post) % 4]).apply(base)
                if (!precondition(c, kind)) continue
                val clash = (0..3).any { u ->
                    val other = map[signature(c.apply(uTurns[u]), kind)]
                    other != null && other.case.id != case.id
                }
                if (clash) collisions++
                map.putIfAbsent(signature(c, kind), Indexed(case, alg, post))
                added = true
            }
            if (added) indexedCases++
        }
        indexes[setId] = map
        return map
    }

    // ------------------------------------------------------------------

    /**
     * State solved by a published algorithm of the case, and that algorithm.
     * Algorithms that end with the centres back in place are preferred: the ones
     * that do not (slice and wide turns) need a final rotation.
     */
    private fun representative(case: AlgCaseJson, kind: CaseKind): Pair<FaceletCube, String>? {
        for (keepsCentres in listOf(true, false)) for (alg in case.algs) {
            val cube = runCatching {
                if (endsHome(alg) != keepsCentres) return@runCatching null
                val effect = FaceletCube.fromFaces(IntArray(54) { it }).apply(closed(alg, kind).text).stickers
                val state = IntArray(54)
                for (j in 0..53) state[effect[j]] = j / 9
                FaceletCube.fromFaces(state)
            }.getOrNull() ?: continue
            if (precondition(cube.toCubie(), kind)) return cube to alg
        }
        return null
    }

    private fun targetOk(after: CubieCube, kind: CaseKind): Boolean = when (kind) {
        CaseKind.OLL -> Predicates.f2lSolved(after) && Predicates.ollSolved(after)
        CaseKind.PLL -> after.isSolved()
        CaseKind.COLL -> Predicates.f2lSolved(after) && Predicates.edgesOriented(after) &&
            Predicates.allCornersSolved(after, 0..3)
        CaseKind.CMLL -> Predicates.rouxBlocksSolved(after) && Predicates.cmllSolved(after)
        CaseKind.ZBLL -> after.isSolved()
        CaseKind.LSE -> after.isSolved()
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
        CaseKind.LSE -> Predicates.rouxBlocksSolved(c) && Predicates.cmllSolved(c) && !c.isSolved()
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
        } + "|" + c.cp[0] // the corners may still be an AUF away from the blocks
        CaseKind.ELL -> "E|" + (0..3).joinToString(",") { c.ep[it].toString() } + "|" +
            (0..3).joinToString(",") { c.eo[it].toString() }
    }

    private companion object {
        val AUF = listOf("", "U", "U2", "U'")
        val AUF_PAIRS = (0..3).flatMap { post -> (0..3).map { pre -> pre to post } }
            .sortedBy { (pre, post) -> minOf(pre, 1) + minOf(post, 1) }
        val uTurns: List<CubieMove> = AUF.map { FaceletCube.solved().apply(it).toCubie().asMove() }
    }
}
