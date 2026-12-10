package com.cubeye.analysis

import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.method.F2lSolver
import com.cubeye.method.Predicates
import com.cubeye.solver.SolveResult
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.roundToInt

data class SpeedEstimate(
    val label: String,
    val tps: Double,
    val seconds: Double,
)

data class MethodEstimate(
    val name: String,
    val moves: Int,
    val seconds: Double,
    /** How many times more moves than the two-phase solution. */
    val efficiency: Double,
)

data class CubeMetrics(
    val solutionMoves: Int,
    val solutionAlg: String,
    val solutionMs: Long,
    val piecesSolved: Int,
    val cornersSolved: Int,
    val edgesSolved: Int,
    val f2lPairs: Int,
    val cfopStage: String,
    val difficulty: Int,
    val difficultyLabel: String,
    /** Breakdown of [difficulty]; the three parts add up to it. */
    val distancePoints: Int,
    val piecesPoints: Int,
    val orientationPoints: Int,
    /** Share of the orientation term that is pending (0..100). */
    val orientationPercent: Int,
    val probabilityAtMost: Double,
    val probabilityExactly: Double,
    val statesAtDistance: Double,
    val informationBits: Double,
    val speedEstimates: List<SpeedEstimate>,
    val methodEstimates: List<MethodEstimate>,
    val note: String,
)

object Metrics {

    private const val TOTAL_STATES = 4.3252003274489856e19

    // Distance distribution of the 3x3x3 in the half-turn metric. Counts up to
    // distance 15 are exact (cube20.org); 16-20 are the published approximations.
    private val DISTANCE_COUNTS = doubleArrayOf(
        1.0,
        18.0,
        243.0,
        3240.0,
        43239.0,
        574908.0,
        7618438.0,
        100803036.0,
        1332343288.0,
        17596479795.0,
        232248063316.0,
        3063288809012.0,
        40374425656248.0,
        531653418284628.0,
        6989320578825358.0,
        91365146187124313.0,
        1.1e18,
        1.2e19,
        2.9e19,
        1.5e18,
        4.9e8,
    )

    // Counts from distance 16 upwards are published approximations, so the
    // array sums to slightly more than the real state count. Normalising by
    // the array's own sum keeps probabilities inside 0..1.
    private val DISTRIBUTION_TOTAL: Double = DISTANCE_COUNTS.sum()

    fun compute(
        cube: FaceletCube,
        solution: SolveResult?,
        referenceTps: Double = 3.5,
    ): CubeMetrics {
        val c: CubieCube = runCatching { cube.toCubie() }.getOrDefault(CubieCube.SOLVED)
        val cornersSolved = (0..7).count { Predicates.cornerSolved(c, it) }
        val edgesSolved = (0..11).count { Predicates.edgeSolved(c, it) }
        val piecesSolved = cornersSolved + edgesSolved
        val pairs = (0..3).count { F2lSolver.slotSolved(c, it) }
        val stage = when {
            c.isSolved() -> "Resolvido"
            !Predicates.crossSolved(c) -> "Cruz"
            !Predicates.f2lSolved(c) -> "F2L"
            !Predicates.ollSolved(c) -> "OLL"
            else -> "PLL"
        }
        val moves = solution?.moveCount ?: 0
        val d = moves.coerceIn(0, 20)
        val statesAt = DISTANCE_COUNTS[d]
        val atMost = (DISTANCE_COUNTS.take(d + 1).sum() / DISTRIBUTION_TOTAL).coerceIn(0.0, 1.0)
        val exactly = (statesAt / DISTRIBUTION_TOTAL).coerceIn(0.0, 1.0)
        val infoBits = runCatching { log2(TOTAL_STATES / statesAt) }.getOrDefault(0.0)

        val orient = (c.co.sum().toDouble() / 16.0 + c.eo.sum().toDouble() / 12.0) / 2.0
        // Three independent slices of the score: how far the state is from
        // solved (60%), how many pieces are still out of place (25%) and how
        // much orientation is pending (15%). The rounded slices are added up,
        // so the numbers shown in the UI always match the total.
        val distancePoints = (60.0 * d / 20.0).roundToInt()
        val piecesPoints = (25.0 * (20 - piecesSolved) / 20.0).roundToInt()
        val orientationPoints = (15.0 * orient.coerceIn(0.0, 1.0)).roundToInt()
        val difficulty = (distancePoints + piecesPoints + orientationPoints).coerceIn(0, 100)
        val label = when {
            difficulty <= 30 -> "Fácil"
            difficulty <= 55 -> "Médio"
            difficulty <= 75 -> "Difícil"
            else -> "Muito difícil"
        }

        val tpsLevels = listOf(
            "Iniciante" to 1.2,
            "Casual" to 2.0,
            "Intermediário" to 3.0,
            "Avançado" to 4.5,
            "Expert" to 6.0,
            "Elite" to 9.0,
            "Recorde" to 12.0,
        )
        val cfopMoves = 57
        val speed = tpsLevels.map { (name, tps) ->
            SpeedEstimate(name, tps, cfopMoves / tps)
        }
        val methodEstimates = listOf(
            MethodEstimate("Kociemba", moves, moves / referenceTps, 1.0),
            MethodEstimate("CFOP", 57, 57 / referenceTps, 57.0 / moves.coerceAtLeast(1)),
            MethodEstimate("Roux", 48, 48 / referenceTps, 48.0 / moves.coerceAtLeast(1)),
            MethodEstimate("ZZ", 52, 52 / referenceTps, 52.0 / moves.coerceAtLeast(1)),
            MethodEstimate("Camada por camada", 110, 110 / referenceTps, 110.0 / moves.coerceAtLeast(1)),
        )
        val note = when {
            d >= 20 -> "Distância 20: o limite teórico (Deus = 20). A solução two-phase pode ser 1–2 movimentos mais longa que a ótima."
            d == 19 -> "Distância 19: quase no limite de 20 movimentos. A solução two-phase não é necessariamente a ótima."
            d >= 17 -> "Distância ${d}: típica de embaralhamentos aleatórios (a maioria fica entre 17 e 18)."
            d <= 5 -> "Estado muito perto da solução — bom para treinar a última camada."
            else -> "Distância ${d} movimentos (solução two-phase; a ótima pode ser mais curta)."
        }
        return CubeMetrics(
            solutionMoves = moves,
            solutionAlg = solution?.alg() ?: "",
            solutionMs = solution?.elapsedMs ?: 0,
            piecesSolved = piecesSolved,
            cornersSolved = cornersSolved,
            edgesSolved = edgesSolved,
            f2lPairs = pairs,
            cfopStage = stage,
            difficulty = difficulty,
            difficultyLabel = label,
            distancePoints = distancePoints,
            piecesPoints = piecesPoints,
            orientationPoints = orientationPoints,
            orientationPercent = (orient * 100).roundToInt().coerceIn(0, 100),
            probabilityAtMost = atMost,
            probabilityExactly = exactly,
            statesAtDistance = statesAt,
            informationBits = infoBits,
            speedEstimates = speed,
            methodEstimates = methodEstimates,
            note = note,
        )
    }

    /** log2 of the number of legal states compatible with a partial scan. */
    fun uncertaintyBits(completions: Long): Double =
        if (completions <= 1) 0.0 else ln(completions.toDouble()) / ln(2.0)
}
