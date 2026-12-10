package com.cubeye.scan

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Moves
import com.cubeye.cube.Notation
import com.cubeye.method.Predicates

/**
 * Three-face scan of the last layer: U (top), F (front) and R (right).
 *
 * The user confirms that F2L is solved, so every U-layer position contains a
 * piece with a U-coloured sticker. This makes the orientation of all eight
 * last-layer pieces recoverable from U + F + R:
 *
 *  - the U sticker of every corner/edge is visible on the U face;
 *  - the two side stickers of URF and one side sticker of UFL/UBR/UR/UF are
 *    visible on the top rows of F and R, which reveals the corner twist;
 *  - the remaining twist (ULB) is fixed by the corner-orientation sum.
 *
 * The permutation is then found by enumerating the 4! x 4! possible U-layer
 * permutations (288 after the parity constraint) and keeping the ones whose
 * visible stickers match the scan. This is small enough to run on the phone
 * and avoids fragile hard-coded "2-sided PLL" lookup tables.
 */
data class LastLayerCapture(
    val u: Array<Lab>,
    val f: Array<Lab>,
    val r: Array<Lab>,
) {
    init {
        require(u.size == 9 && f.size == 9 && r.size == 9)
    }
}

enum class LastLayerStage { OLL, PLL, SOLVED, UNKNOWN }

data class PredictedCase(
    val setId: String,
    val caseId: String,
    val title: String,
)

data class LastLayerResult(
    val stage: LastLayerStage,
    val caseId: String? = null,
    val caseTitle: String? = null,
    val formula: String? = null,
    val alternatives: List<String> = emptyList(),
    val learnSetId: String? = null,
    val learnCaseId: String? = null,
    val predicted: List<PredictedCase> = emptyList(),
    val candidates: Int = 0,
    val verified: Boolean = false,
    val errors: List<String> = emptyList(),
    val note: String? = null,
)

class LastLayerRecognizer(private val repo: AlgRepository) {

    private val recognizer = CaseRecognizer(repo)

    private companion object {
        const val U = 0
        const val R = 1
        const val F = 2
        const val L = 4
        const val B = 5

        /** Hue (a,b) radius that still means the same sticker colour. */
        const val HUE_MERGE = 18.0
    }

    /** A visible sticker: model facelet index. */
    private data class Cell(val facelet: Int)

    private val cells: List<Cell> = buildList(15) {
        for (i in 0..8) add(Cell(i))
        for (i in 0..2) add(Cell(18 + i))
        for (i in 0..2) add(Cell(9 + i))
    }

    fun recognize(capture: LastLayerCapture): LastLayerResult {
        val assignments = classify(capture)
        if (assignments.isEmpty()) {
            return LastLayerResult(
                LastLayerStage.UNKNOWN,
                errors = listOf("Não consegui separar as cores das três faces. Tente outra iluminação."),
            )
        }

        val isU = BooleanArray(15) { assignments.first()[it] == U }
        val orientation = orientation(isU)
            ?: return LastLayerResult(
                LastLayerStage.UNKNOWN,
                errors = listOf(
                    "As orientações não fecham. Confirme que o F2L está resolvido e que " +
                        "U foi capturada com a frente para baixo, e F/R com a última camada " +
                        "para cima.",
                ),
            )
        val (co, eo) = orientation
        val solvedOrientation = co.all { it == 0 } && eo.all { it == 0 }

        // Build every last-layer permutation compatible with the scan.
        val candidates = LinkedHashMap<String, CubieCube>()
        for (assignment in assignments) {
            for (cube in permutationCandidates(co, eo, assignment)) {
                candidates.putIfAbsent(cube.toFacelets().joinToString(","), cube)
            }
        }
        if (candidates.isEmpty()) {
            return LastLayerResult(
                LastLayerStage.UNKNOWN,
                errors = listOf(
                    "Nenhum estado da última camada bate com as cores lidas. " +
                        "Confira a orientação: U com a frente para baixo na imagem, e F/R " +
                        "com a última camada para cima. O F2L precisa estar resolvido.",
                ),
            )
        }

        if (solvedOrientation && candidates.values.all { isSolvedUpToAuf(it) }) {
            val needsAuf = candidates.values.any { !it.isSolved() }
            return LastLayerResult(
                LastLayerStage.SOLVED,
                caseTitle = "Última camada resolvida",
                candidates = candidates.size,
                verified = true,
                note = if (needsAuf) {
                    "OLL e PLL já estão concluídos; falta só o AUF (gire a face de cima)."
                } else {
                    "OLL e PLL já estão concluídos."
                },
            )
        }

        val setId = if (solvedOrientation) "pll" else "oll"
        val stage = if (solvedOrientation) LastLayerStage.PLL else LastLayerStage.OLL

        val recognised = candidates.values.mapNotNull { c ->
            runCatching { recognizer.recognize(c, setId) }.getOrNull()
        }
        if (recognised.isEmpty()) {
            return LastLayerResult(
                stage,
                candidates = candidates.size,
                errors = listOf(
                    "As orientações foram lidas, mas o caso não está no catálogo " +
                        "($setId). Confira a última camada no modo de 6 faces.",
                ),
            )
        }

        val caseIds = recognised.map { it.case.id }.distinct()
        if (caseIds.size > 1) {
            return LastLayerResult(
                stage,
                candidates = candidates.size,
                errors = listOf("Leitura ambígua: " + caseIds.joinToString()),
                note = "Gire levemente o cubo e capture de novo para desempatar.",
            )
        }

        val case = recognised.first()
        val formulas = recognised.map { it.formula }.distinct()
        val chosen = chooseFormula(formulas, candidates.values.toList(), solvedOrientation)
            ?: formulas.firstOrNull()
        val verified = chosen != null &&
            candidates.values.all { verifies(it, chosen, solvedOrientation) }

        val predicted = if (!solvedOrientation && chosen != null) {
            predictPll(candidates.values.toList(), chosen)
        } else {
            emptyList()
        }

        return LastLayerResult(
            stage = stage,
            caseId = case.case.id,
            caseTitle = case.case.title,
            formula = chosen,
            alternatives = case.alternatives,
            learnSetId = setId,
            learnCaseId = case.case.id,
            predicted = predicted,
            candidates = candidates.size,
            verified = verified,
            note = when {
                !verified -> "A fórmula foi identificada, mas não pôde ser verificada em " +
                    "todas as leituras. Confira o estado no modo de 6 faces se algo não encaixar."
                candidates.size > 1 -> "${candidates.size} permutações compatíveis com as 3 faces; " +
                    "a fórmula vale para todas."
                else -> null
            },
        )
    }

    // ------------------------------------------------------------------
    // Colour reading
    // ------------------------------------------------------------------

    /** Chromaticity distance; exposure changes lightness but not hue much. */
    private fun hueDistance(a: Lab, b: Lab): Double {
        val da = a.a - b.a
        val db = a.b - b.b
        return kotlin.math.sqrt(da * da + db * db)
    }

    /** Canonical sRGB anchors, grouped by the standard opposite pairs. */
    private val canonicalPairs: List<Pair<Lab, Lab>> = listOf(
        ColorMath.rgbToLab(244, 247, 251) to ColorMath.rgbToLab(250, 204, 21), // white / yellow
        ColorMath.rgbToLab(239, 68, 68) to ColorMath.rgbToLab(249, 115, 22),   // red / orange
        ColorMath.rgbToLab(34, 197, 94) to ColorMath.rgbToLab(59, 130, 246),   // green / blue
    )

    /**
     * The colour on the face opposite [centre], using the standard opposite
     * pairs. Naming the pair instead of a single colour keeps red/orange and
     * green/blue from being confused in poor light.
     */
    private fun oppositeReference(centre: Lab): Lab {
        var best: Pair<Lab, Lab> = canonicalPairs.first()
        var bestD = Double.MAX_VALUE
        for (pair in canonicalPairs) {
            val d = minOf(centre.distance(pair.first), centre.distance(pair.second))
            if (d < bestD) {
                bestD = d
                best = pair
            }
        }
        return if (centre.distance(best.first) <= centre.distance(best.second)) {
            best.second
        } else {
            best.first
        }
    }

    /** The 15 labs in the same order as [cells]. */
    private fun visibleLabs(capture: LastLayerCapture): List<Lab> = buildList(15) {
        for (i in 0..8) add(capture.u[i])
        for (i in 0..2) add(capture.f[i])
        for (i in 0..2) add(capture.r[i])
    }

    /**
     * Splits the 15 visible stickers into face colours.
     *
     * The three faces come from three separate photos, so exposure and white
     * balance differ between them. Grouping by **hue** instead of the full Lab
     * distance makes the same colour cluster across photos (lightness is
     * ignored) while red/orange and green/blue, which are far apart in hue,
     * stay separate. The measured U/F/R centres seed three clusters; every
     * other cluster is named through the standard opposite pairs.
     *
     * Returns more than one assignment when a cluster sits between the two
     * remaining colours (for example under very warm light).
     */
    private fun classify(capture: LastLayerCapture): List<IntArray> {
        val labs = visibleLabs(capture)
        val lRef = oppositeReference(capture.r[4])
        val bRef = oppositeReference(capture.f[4])

        data class Cluster(
            var mean: Lab,
            var label: Int,
            val members: MutableList<Int>,
        )

        val clusters = ArrayList<Cluster>(5)
        clusters += Cluster(capture.u[4], U, mutableListOf(4))
        clusters += Cluster(capture.f[4], F, mutableListOf())
        clusters += Cluster(capture.r[4], R, mutableListOf())

        for (i in labs.indices) {
            if (i == 4) continue
            var best: Cluster? = null
            var bestD = Double.MAX_VALUE
            for (c in clusters) {
                val d = hueDistance(labs[i], c.mean)
                if (d < bestD) { bestD = d; best = c }
            }
            if (best != null && bestD <= HUE_MERGE) {
                best.members += i
                best.mean = ColorMath.robustAverage(best.members.map { labs[it] })
            } else {
                clusters += Cluster(labs[i], -1, mutableListOf(i))
            }
        }

        val resolved = LinkedHashMap<String, IntArray>()
        fun addAssignment(labels: Map<Cluster, Int>) {
            val a = IntArray(labs.size) { -1 }
            for (g in clusters) {
                val label = labels[g] ?: g.label
                if (label < 0) continue
                for (idx in g.members) a[idx] = label
            }
            resolved.putIfAbsent(a.joinToString(","), a)
        }

        val unlabelled = clusters.filter { it.label == -1 }
        if (unlabelled.isEmpty()) {
            addAssignment(emptyMap())
            return resolved.values.toList()
        }

        val base = HashMap<Cluster, Int>()
        for (g in clusters) if (g.label != -1) base[g] = g.label

        val ambiguous = ArrayList<Cluster>()
        for (g in unlabelled) {
            val dl = hueDistance(g.mean, lRef)
            val db = hueDistance(g.mean, bRef)
            if (kotlin.math.abs(dl - db) < 8.0) {
                ambiguous += g
            } else {
                base[g] = if (dl < db) L else B
            }
        }

        when (ambiguous.size) {
            0 -> addAssignment(base)
            1 -> {
                addAssignment(base + (ambiguous[0] to L))
                addAssignment(base + (ambiguous[0] to B))
            }
            2 -> {
                addAssignment(base + (ambiguous[0] to L) + (ambiguous[1] to B))
                addAssignment(base + (ambiguous[0] to B) + (ambiguous[1] to L))
            }
            else -> {
                val fallback = HashMap(base)
                for (g in ambiguous) {
                    fallback[g] = if (hueDistance(g.mean, lRef) < hueDistance(g.mean, bRef)) L else B
                }
                addAssignment(fallback)
            }
        }
        if (resolved.isEmpty()) addAssignment(emptyMap())
        return resolved.values.toList()
    }

    // ------------------------------------------------------------------
    // Orientation
    // ------------------------------------------------------------------

    /** Corner/edge orientations from the "is this sticker the U colour" map. */
    private fun orientation(isU: BooleanArray): Pair<IntArray, IntArray>? {
        val byFacelet = HashMap<Int, Boolean>(15)
        for ((i, cell) in cells.withIndex()) byFacelet[cell.facelet] = isU[i]

        fun u(facelet: Int): Boolean = byFacelet[facelet] ?: false

        val co = IntArray(4) { -1 }
        // URF = U8, R9, F20
        co[0] = when {
            u(8) -> 0
            u(9) -> 1
            u(20) -> 2
            else -> return null
        }
        // UFL = U6, F18, L38 (L is not visible; a non-U F18 means L holds U)
        co[1] = when {
            u(6) -> 0
            u(18) -> 1
            else -> 2
        }
        // ULB = U0, L0, B2 (neither side visible; resolved by the twist sum)
        co[2] = if (u(0)) 0 else -1
        // UBR = U2, B0, R11
        co[3] = when {
            u(2) -> 0
            u(11) -> 2
            else -> 1
        }
        if (co[2] < 0) {
            val known = co[0] + co[1] + co[3]
            co[2] = (3 - known % 3) % 3
            if (co[2] == 0) return null
        }
        if (co.sum() % 3 != 0) return null

        val eo = intArrayOf(
            if (u(5)) 0 else 1,
            if (u(7)) 0 else 1,
            if (u(3)) 0 else 1,
            if (u(1)) 0 else 1,
        )
        if (eo.sum() % 2 != 0) return null
        return co to eo
    }

    // ------------------------------------------------------------------
    // Permutations
    // ------------------------------------------------------------------

    private val perms4: List<IntArray> by lazy { permutations(4) }

    private fun permutationCandidates(
        co: IntArray,
        eo: IntArray,
        visibleColors: IntArray,
    ): List<CubieCube> {
        val out = ArrayList<CubieCube>()
        for (cp4 in perms4) {
            for (ep4 in perms4) {
                if (parity(cp4) != parity(ep4)) continue
                val cp = intArrayOf(cp4[0], cp4[1], cp4[2], cp4[3], 4, 5, 6, 7)
                val ep = intArrayOf(ep4[0], ep4[1], ep4[2], ep4[3], 4, 5, 6, 7, 8, 9, 10, 11)
                val coFull = IntArray(8)
                co.copyInto(coFull, 0, 0, 4)
                val eoFull = IntArray(12)
                eo.copyInto(eoFull, 0, 0, 4)
                val cube = CubieCube(cp, coFull, ep, eoFull)
                val facelets = runCatching { cube.toFacelets() }.getOrNull() ?: continue
                if (matches(facelets, visibleColors)) out += cube
            }
        }
        return out
    }

    private fun matches(facelets: IntArray, visibleColors: IntArray): Boolean {
        for ((i, cell) in cells.withIndex()) {
            val want = visibleColors[i]
            if (want >= 0 && facelets[cell.facelet] != want) return false
        }
        return true
    }

    private fun permutations(n: Int): List<IntArray> {
        val out = ArrayList<IntArray>()
        val work = IntArray(n) { it }
        fun swap(i: Int, j: Int) {
            val t = work[i]
            work[i] = work[j]
            work[j] = t
        }
        fun generate(k: Int) {
            if (k == n) {
                out += work.copyOf()
                return
            }
            for (i in k until n) {
                swap(k, i)
                generate(k + 1)
                swap(k, i)
            }
        }
        generate(0)
        return out
    }

    private fun parity(a: IntArray): Int {
        var sum = 0
        for (i in a.size - 1 downTo 1) {
            for (j in i - 1 downTo 0) if (a[j] > a[i]) sum++
        }
        return sum and 1
    }

    // ------------------------------------------------------------------
    // Formula validation / prediction
    // ------------------------------------------------------------------

    /** True when a U turn (AUF) is all that separates the state from solved. */
    private fun isSolvedUpToAuf(cube: CubieCube): Boolean {
        var c = cube
        repeat(4) {
            if (c.isSolved()) return true
            c = c.apply(Moves.base[0])
        }
        return false
    }

    private fun chooseFormula(
        formulas: List<String>,
        candidates: List<CubieCube>,
        solvedOrientation: Boolean,
    ): String? {
        for (f in formulas) {
            if (candidates.all { verifies(it, f, solvedOrientation) }) return f
        }
        return formulas.firstOrNull()
    }

    private fun verifies(cubie: CubieCube, formula: String, solvedOrientation: Boolean): Boolean {
        return runCatching {
            val start = FaceletCube.fromCubie(cubie)
            val after = Notation.applyWithRotationUndo(start, formula)
            val afterCubie = after.toCubie()
            if (solvedOrientation) {
                afterCubie.isSolvedUpToRotation()
            } else {
                Predicates.f2lSolved(afterCubie) && Predicates.ollSolved(afterCubie)
            }
        }.getOrDefault(false)
    }

    private fun predictPll(candidates: List<CubieCube>, formula: String): List<PredictedCase> {
        val found = LinkedHashMap<String, PredictedCase>()
        for (c in candidates) {
            val after = runCatching {
                Notation.applyWithRotationUndo(FaceletCube.fromCubie(c), formula).toCubie()
            }.getOrNull() ?: continue
            if (after.isSolvedUpToRotation()) {
                found.putIfAbsent("solved", PredictedCase("pll", "solved", "Resolvido"))
                continue
            }
            val r = runCatching { recognizer.recognize(after, "pll") }.getOrNull() ?: continue
            found.putIfAbsent(r.case.id, PredictedCase("pll", r.case.id, r.case.title))
        }
        return found.values.toList()
    }
}
