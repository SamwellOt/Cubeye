package com.cubeye.scan

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Moves
import com.cubeye.cube.Notation
import com.cubeye.method.Predicates
import kotlin.math.hypot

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
 * Instead of trusting each sampled sticker as an exact colour, every sticker is
 * turned into the *set* of colours it could be (with a generous hue radius for
 * the three measured face centres and "L or B" for anything else). The
 * recogniser then enumerates every physically valid last-layer state and keeps
 * the ones that disagree with the fewest stickers. This is what makes the scan
 * survive glare, colour spill and even one or two misread cells: the cube
 * geometry decides, not a single noisy pixel.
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

        /**
         * A sticker whose normalised hue is farther than this from the best
         * state's predicted colour counts as a disagreement.
         */
        const val CONFIDENT_DISTANCE = 36.0

        /** How many of the 15 visible cells may disagree before we give up. */
        const val MAX_MISMATCH = 4

        /** States within this total cost of the best one are materialised. */
        const val COST_MARGIN = 24.0

        /** Best-scoring states kept for case identification. */
        const val MAX_STATES = 96

        /**
         * Readings within this cost of the best one cannot be told apart by
         * colour. In simulated captures most wrong readings win by less than
         * this, while a correct one normally wins by 12 or more.
         */
        const val AMBIGUITY_MARGIN = 6.0

        /** Hard cap on materialised states inside the cost margin. */
        const val MAX_CANDIDATES = 4096

        /** Score differences below this are floating-point noise, not evidence. */
        const val SCORE_EPSILON = 1e-6
    }

    /** Canonical sRGB anchors in the standard U/R/F/D/L/B order. */
    private val canonicalLab: Array<Lab> by lazy {
        arrayOf(
            ColorMath.rgbToLab(244, 247, 251), // U branco
            ColorMath.rgbToLab(239, 68, 68),   // R vermelho
            ColorMath.rgbToLab(34, 197, 94),   // F verde
            ColorMath.rgbToLab(250, 204, 21),  // D amarelo
            ColorMath.rgbToLab(249, 115, 22),  // L laranja
            ColorMath.rgbToLab(59, 130, 246),  // B azul
        )
    }

    fun recognize(capture: LastLayerCapture): LastLayerResult {
        // The U photo is the only one where the four in-plane orientations
        // matter. Try them all: if the user faced the top with the front at the
        // top instead of the bottom, the right rotation still recovers the case.
        var costs: Array<DoubleArray>? = null
        var search: Search? = null
        var doubtCount = MAX_MISMATCH + 1
        var bestScore = Double.MAX_VALUE
        for (turn in 0..3) {
            val candidate = if (turn == 0) {
                capture
            } else {
                LastLayerCapture(
                    MultiFrameAssembler.rotateFace(capture.u, turn),
                    capture.f,
                    capture.r,
                )
            }
            val candidateCosts = stickerCosts(candidate)
            val candidateSearch = searchStates(candidateCosts)
            val best = candidateSearch.best ?: continue
            val details = visibleCostDetails(best, candidateCosts)
            val doubts = details.count { it > CONFIDENT_DISTANCE }
            val score = doubts * 10_000.0 + details.sum()
            // About 1% of the states still fit F and R when the U photo is turned.
            // Both readings then cost the same up to rounding, so a later turn
            // must be really better to replace the instructed framing.
            if (score < bestScore - SCORE_EPSILON) {
                bestScore = score
                costs = candidateCosts
                search = candidateSearch
                doubtCount = doubts
            }
        }
        val chosenCosts = costs ?: return LastLayerResult(
            LastLayerStage.UNKNOWN,
            errors = listOf("Não encontrei nenhum estado possível para o que foi lido."),
        )
        val chosenSearch = search ?: return LastLayerResult(
            LastLayerStage.UNKNOWN,
            errors = listOf("Não encontrei nenhum estado possível para o que foi lido."),
        )
        val doubts = doubtCount
        if (doubts > MAX_MISMATCH) {
            return LastLayerResult(
                LastLayerStage.UNKNOWN,
                candidates = chosenSearch.states.size,
                errors = listOf(
                    "Não consegui ler a última camada com segurança: $doubts " +
                        "células não batem com nenhum estado possível. Confirme que o F2L " +
                        "está resolvido, que U foi capturada com a frente para baixo e que " +
                        "F/R foram capturadas com a última camada para cima. Aproxime o " +
                        "cubo, evite reflexos e capture de novo.",
                ),
            )
        }

        val bestCube = chosenSearch.best
            ?: return LastLayerResult(
                LastLayerStage.UNKNOWN,
                errors = listOf("Não encontrei nenhum estado possível para o que foi lido."),
            )

        // Cheapest first. Every reading the colours cannot tell from the best one
        // must agree with the answer, or the answer is not certain. Costlier ones
        // lost by a clear margin and say nothing about it.
        val ranked = chosenSearch.states.map { it to visibleCost(it, chosenCosts) }.sortedBy { it.second }
        val close = ranked.filter { it.second <= ranked.first().second + AMBIGUITY_MARGIN }.map { it.first }

        if (isSolvedUpToAuf(bestCube)) {
            val certain = doubts == 0 && close.all { isSolvedUpToAuf(it) }
            val needsAuf = !bestCube.isSolved()
            return LastLayerResult(
                LastLayerStage.SOLVED,
                caseTitle = "Última camada resolvida",
                candidates = close.size,
                verified = certain,
                note = (
                    if (needsAuf) {
                        "OLL e PLL já estão concluídos; falta só o AUF (gire a face de cima)."
                    } else {
                        "OLL e PLL já estão concluídos."
                    }
                    ) + if (certain) {
                    ""
                } else {
                    " A leitura das cores ficou em dúvida; se o cubo não estiver assim, capture de novo."
                },
            )
        }

        val pllStage = isOriented(bestCube)
        val setId = if (pllStage) "pll" else "oll"
        val stage = if (pllStage) LastLayerStage.PLL else LastLayerStage.OLL

        // Cheapest first: the geometry itself decides which mirror case is right.
        val ordered = close.filter { isOriented(it) == pllStage }

        val recognised = ordered.mapNotNull { cube ->
            runCatching { recognizer.recognize(cube, setId) }.getOrNull()?.let { cube to it }
        }
        // The answer must come from the cheapest state. If the catalogue does not
        // know it, a costlier neighbour is a different case, not a fallback.
        if (recognised.firstOrNull()?.first !== ordered.first()) {
            return LastLayerResult(
                stage,
                candidates = ordered.size,
                errors = listOf(
                    "As cores foram lidas, mas o estado não está no catálogo ($setId). " +
                        "Confira a última camada no modo de 6 faces.",
                ),
            )
        }

        // Keep the case of the cheapest state; use the others only to warn when
        // a second case is practically as plausible.
        val case = recognised.first().second
        val chosenCubes = recognised
            .filter { it.second.case.id == case.case.id }
            .map { it.first }
        val runnerUp = recognised.firstOrNull { it.second.case.id != case.case.id }
            ?.second?.case?.title

        val formulas = recognised.filter { it.second.case.id == case.case.id }
            .map { it.second.formula }.distinct()
        val chosen = chooseFormula(formulas, chosenCubes, pllStage) ?: formulas.firstOrNull()
        val verified = chosen != null && doubts == 0 && close.all { verifies(it, chosen, pllStage) }

        val predicted = if (!pllStage && chosen != null) {
            predictPll(ordered, chosen)
        } else {
            emptyList()
        }

        return LastLayerResult(
            stage = stage,
            caseId = case.case.id,
            caseTitle = case.case.title,
            formula = chosen,
            alternatives = if (chosen == null) {
                emptyList()
            } else {
                (listOf(chosen) + case.alternatives).distinct()
            },
            learnSetId = setId,
            learnCaseId = case.case.id,
            predicted = predicted,
            candidates = ordered.size,
            verified = verified,
            note = when {
                doubts > 0 -> "$doubts célula(s) em dúvida; a leitura veio da " +
                    "geometria do cubo. Se o caso parecer errado, capture de novo."
                runnerUp != null -> "Também compatível com $runnerUp; capture de novo se " +
                    "a fórmula não resolver."
                !verified -> "A fórmula foi identificada, mas não pôde ser verificada em " +
                    "todas as leituras. Confira o estado no modo de 6 faces se algo não encaixar."
                ordered.size > 1 -> "${ordered.size} estados compatíveis com as 3 faces; " +
                    "a fórmula vale para todos."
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
        return hypot(da, db)
    }

    /** The 15 labs in the same order as the visible cells. */
    private fun visibleLabs(capture: LastLayerCapture): List<Lab> = buildList(15) {
        for (i in 0..8) add(capture.u[i])
        for (i in 0..2) add(capture.f[i])
        for (i in 0..2) add(capture.r[i])
    }

    /**
     * Per-cell cost of painting that sticker with each possible colour.
     *
     * The centre of a face is a known colour, so its a,b offset from the
     * canonical anchor is measured. That offset mixes two things a single photo
     * cannot separate: the cast of the photo (shared by all its stickers) and
     * the shade of that sticker on this cube (shared by that colour in every
     * photo). Half goes to each. Blaming the photo for everything moved the
     * expected red of a cube with a dull green towards orange, and near-perfect
     * photos were read as another PLL. L and B have no measured centre and take
     * the mean offset as their shade. The result is continuous, so a noisy
     * sticker merely adds a small penalty instead of becoming a hard wrong
     * label; that is what lets the geometry pick the right PLL even when L and B
     * are not directly visible.
     */
    private fun stickerCosts(capture: LastLayerCapture): Array<DoubleArray> {
        val labs = visibleLabs(capture)
        val canon = canonicalLab
        val faceCanon = faceCanonicalMap(capture)
        val photoFace = intArrayOf(U, F, R)
        val photoCentre = arrayOf(capture.u[4], capture.f[4], capture.r[4])
        val offsets = Array(3) { p ->
            val c = canon[faceCanon[photoFace[p]]]
            doubleArrayOf(photoCentre[p].a - c.a, photoCentre[p].b - c.b)
        }
        val meanOffset = DoubleArray(2) { k -> offsets.sumOf { it[k] } / 3.0 }

        return Array(labs.size) { i ->
            val photo = when {
                i < 9 -> 0
                i < 12 -> 1
                else -> 2
            }
            val lab = labs[i]
            val cast = offsets[photo]
            DoubleArray(6) { colour ->
                if (colour == 3) {
                    1_000.0 // D never appears on the last layer
                } else if (i == 4 && colour != U) {
                    1_000.0 // the U centre is fixed
                } else {
                    val anchor = canon[faceCanon[colour]]
                    val shade = offsets.getOrElse(photoFace.indexOf(colour)) { meanOffset }
                    hypot(
                        lab.a - anchor.a - (cast[0] + shade[0]) / 2.0,
                        lab.b - anchor.b - (cast[1] + shade[1]) / 2.0,
                    )
                }
            }
        }
    }

    /**
     * Maps each physical face to the canonical colour it shows.
     *
     * The three measured centres name U, F and R directly. Finding which
     * canonical colour each centre is closest to, then taking the standard
     * opposites, supports custom colour schemes that permute the usual
     * white/yellow, red/orange and green/blue pairs without changing the cube
     * geometry.
     */
    private fun faceCanonicalMap(capture: LastLayerCapture): IntArray {
        val canon = canonicalLab
        val map = IntArray(6) { it }
        val measured = arrayOfNulls<Lab>(6)
        measured[U] = capture.u[4]
        measured[F] = capture.f[4]
        measured[R] = capture.r[4]

        val used = HashSet<Int>()
        for (face in intArrayOf(U, F, R)) {
            val lab = measured[face]!!
            var best = -1
            var bestD = Double.MAX_VALUE
            for (c in 0..5) {
                if (c in used) continue
                val d = hueDistance(lab, canon[c])
                if (d < bestD) {
                    bestD = d
                    best = c
                }
            }
            if (best < 0) return IntArray(6) { it }
            used += best
            map[face] = best
        }
        map[3] = oppositeCanonical(map[U])
        map[4] = oppositeCanonical(map[R])
        map[5] = oppositeCanonical(map[F])
        return map
    }

    /** Standard opposite pairs: white/yellow, red/orange, green/blue. */
    private fun oppositeCanonical(colour: Int): Int = when (colour) {
        U -> 3        // white <-> yellow
        3 -> U
        R -> L        // red <-> orange
        L -> R
        F -> B        // green <-> blue
        B -> F
        else -> colour
    }

    // ------------------------------------------------------------------
    // State search
    // ------------------------------------------------------------------

    private data class Search(val best: CubieCube?, val states: List<CubieCube>)

    private val perms4: List<IntArray> by lazy { permutations(4) }

    private val cornerOrientations: List<IntArray> by lazy {
        val out = ArrayList<IntArray>(27)
        for (a in 0..2) for (b in 0..2) for (c in 0..2) for (d in 0..2) {
            if ((a + b + c + d) % 3 == 0) out += intArrayOf(a, b, c, d)
        }
        out
    }

    private val edgeOrientations: List<IntArray> by lazy {
        val out = ArrayList<IntArray>(8)
        for (a in 0..1) for (b in 0..1) for (c in 0..1) for (d in 0..1) {
            if ((a + b + c + d) % 2 == 0) out += intArrayOf(a, b, c, d)
        }
        out
    }

    /**
     * Enumerates every physically valid last-layer state (4! x 4! permutations
     * with matching parity, 3^3 corner twists and 2^3 edge flips) and keeps the
     * ones with the lowest colour cost against the measured stickers.
     *
     * The first pass only finds the cheapest total; the second pass materialises
     * the states within [COST_MARGIN] of it. Two short passes are still cheap
     * (about 62k states each) and avoid allocating a cube for every state.
     */
    private fun searchStates(costs: Array<DoubleArray>): Search {
        val cp = IntArray(8) { it }
        val ep = IntArray(12) { it }

        var bestCost = Double.MAX_VALUE
        for (cp4 in perms4) {
            cp[0] = cp4[0]; cp[1] = cp4[1]; cp[2] = cp4[2]; cp[3] = cp4[3]
            val cpParity = parity(cp4)
            for (ep4 in perms4) {
                if (cpParity != parity(ep4)) continue
                ep[0] = ep4[0]; ep[1] = ep4[1]; ep[2] = ep4[2]; ep[3] = ep4[3]
                for (co in cornerOrientations) {
                    for (eo in edgeOrientations) {
                        val cost = visibleCost(cp, co, ep, eo, costs)
                        if (cost < bestCost) bestCost = cost
                    }
                }
            }
        }
        if (bestCost == Double.MAX_VALUE) return Search(null, emptyList())

        val coFull = IntArray(8)
        val eoFull = IntArray(12)
        val candidates = ArrayList<Pair<Double, CubieCube>>()
        var bestCube: CubieCube? = null
        var bestSeen = Double.MAX_VALUE
        val limit = bestCost + COST_MARGIN

        for (cp4 in perms4) {
            cp[0] = cp4[0]; cp[1] = cp4[1]; cp[2] = cp4[2]; cp[3] = cp4[3]
            val cpParity = parity(cp4)
            for (ep4 in perms4) {
                if (cpParity != parity(ep4)) continue
                ep[0] = ep4[0]; ep[1] = ep4[1]; ep[2] = ep4[2]; ep[3] = ep4[3]
                for (co in cornerOrientations) {
                    for (eo in edgeOrientations) {
                        val cost = visibleCost(cp, co, ep, eo, costs)
                        if (cost > limit) continue
                        co.copyInto(coFull)
                        eo.copyInto(eoFull)
                        val cube = CubieCube(
                            cp.copyOf(), coFull.copyOf(), ep.copyOf(), eoFull.copyOf(),
                        )
                        if (cost < bestSeen) {
                            bestSeen = cost
                            bestCube = cube
                        }
                        if (candidates.size < MAX_CANDIDATES) candidates += cost to cube
                    }
                }
            }
        }
        if (candidates.isEmpty()) return Search(bestCube, listOfNotNull(bestCube))
        // Keep the cheapest states even when more than MAX_STATES candidates fit
        // inside the margin: enumeration order must not decide the answer.
        candidates.sortBy { it.first }
        val best = candidates.take(MAX_STATES).map { it.second }.toMutableList()
        bestCube?.let { cube ->
            if (best.none { it === cube }) best.add(0, cube)
        }
        return Search(bestCube ?: best.first(), best)
    }

    private fun visibleCost(cube: CubieCube, costs: Array<DoubleArray>): Double =
        visibleCost(cube.cp, cube.co, cube.ep, cube.eo, costs)

    private fun visibleCost(
        cp: IntArray,
        co: IntArray,
        ep: IntArray,
        eo: IntArray,
        costs: Array<DoubleArray>,
    ): Double {
        var cost = 0.0

        // U face (facelets U1..U9 in the order used by the capture).
        cost += colourCost(costs, 0, cornerColour(cp[2], co[2], 0))   // ULB
        cost += colourCost(costs, 1, edgeColour(ep[3], eo[3], 0))     // UB
        cost += colourCost(costs, 2, cornerColour(cp[3], co[3], 0))   // UBR
        cost += colourCost(costs, 3, edgeColour(ep[2], eo[2], 0))     // UL
        cost += colourCost(costs, 5, edgeColour(ep[0], eo[0], 0))     // UR
        cost += colourCost(costs, 6, cornerColour(cp[1], co[1], 0))   // UFL
        cost += colourCost(costs, 7, edgeColour(ep[1], eo[1], 0))     // UF
        cost += colourCost(costs, 8, cornerColour(cp[0], co[0], 0))   // URF

        // Top row of F: F1 (UFL), F2 (UF), F3 (URF).
        cost += colourCost(costs, 9, cornerColour(cp[1], co[1], 1))
        cost += colourCost(costs, 10, edgeColour(ep[1], eo[1], 1))
        cost += colourCost(costs, 11, cornerColour(cp[0], co[0], 2))

        // Top row of R: R1 (URF), R2 (UR), R3 (UBR).
        cost += colourCost(costs, 12, cornerColour(cp[0], co[0], 1))
        cost += colourCost(costs, 13, edgeColour(ep[0], eo[0], 1))
        cost += colourCost(costs, 14, cornerColour(cp[3], co[3], 2))
        return cost
    }

    /** Per-cell cost of the state's predicted colour, capped so one glare cannot dominate. */
    private fun colourCost(costs: Array<DoubleArray>, cell: Int, colour: Int): Double =
        minOf(costs[cell][colour], CONFIDENT_DISTANCE)

    /** Per-cell distances between the best state and the measured stickers. */
    private fun visibleCostDetails(cube: CubieCube, costs: Array<DoubleArray>): DoubleArray {
        val cp = cube.cp
        val co = cube.co
        val ep = cube.ep
        val eo = cube.eo
        return doubleArrayOf(
            costs[0][cornerColour(cp[2], co[2], 0)],
            costs[1][edgeColour(ep[3], eo[3], 0)],
            costs[2][cornerColour(cp[3], co[3], 0)],
            costs[3][edgeColour(ep[2], eo[2], 0)],
            costs[5][edgeColour(ep[0], eo[0], 0)],
            costs[6][cornerColour(cp[1], co[1], 0)],
            costs[7][edgeColour(ep[1], eo[1], 0)],
            costs[8][cornerColour(cp[0], co[0], 0)],
            costs[9][cornerColour(cp[1], co[1], 1)],
            costs[10][edgeColour(ep[1], eo[1], 1)],
            costs[11][cornerColour(cp[0], co[0], 2)],
            costs[12][cornerColour(cp[0], co[0], 1)],
            costs[13][edgeColour(ep[0], eo[0], 1)],
            costs[14][cornerColour(cp[3], co[3], 2)],
        )
    }

    /** Colour of the sticker at [slot] of a corner position with orientation [o]. */
    private fun cornerColour(piece: Int, o: Int, slot: Int): Int =
        CubieCube.CORNER_COLOR[piece][(slot - o + 3) % 3]

    /** Colour of the sticker at [slot] of an edge position with orientation [o]. */
    private fun edgeColour(piece: Int, o: Int, slot: Int): Int =
        CubieCube.EDGE_COLOR[piece][(slot - o + 2) % 2]

    private fun isOriented(cube: CubieCube): Boolean =
        (0..3).all { cube.co[it] == 0 } && (0..3).all { cube.eo[it] == 0 }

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
        pllStage: Boolean,
    ): String? {
        for (f in formulas) {
            if (candidates.all { verifies(it, f, pllStage) }) return f
        }
        return formulas.firstOrNull()
    }

    private fun verifies(cubie: CubieCube, formula: String, pllStage: Boolean): Boolean {
        return runCatching {
            val start = FaceletCube.fromCubie(cubie)
            val after = Notation.applyWithRotationUndo(start, formula)
            val afterCubie = after.toCubie()
            if (pllStage) {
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
            // A PLL skip that still needs an AUF is not in the catalogue either.
            if (isSolvedUpToAuf(after)) {
                found.putIfAbsent("solved", PredictedCase("pll", "solved", "Resolvido"))
                continue
            }
            val r = runCatching { recognizer.recognize(after, "pll") }.getOrNull() ?: continue
            found.putIfAbsent(r.case.id, PredictedCase("pll", r.case.id, r.case.title))
        }
        return found.values.toList()
    }
}
