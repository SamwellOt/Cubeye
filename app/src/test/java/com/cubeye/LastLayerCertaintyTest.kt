package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseKind
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.CubieCube
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.Predicates
import com.cubeye.scan.ColorMath
import com.cubeye.scan.Lab
import com.cubeye.scan.LastLayerCapture
import com.cubeye.scan.LastLayerRecognizer
import com.cubeye.scan.LastLayerStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** The last-layer scan must not present a wrong reading as a certain one. */
class LastLayerCertaintyTest {

    private val repo: AlgRepository = AlgRepository.fromJsonTexts(
        File("src/main/assets/algs").listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() },
    )
    private val recognizer = LastLayerRecognizer(repo)

    private val palette = listOf(
        ColorMath.rgbToLab(235, 235, 228), // U branco
        ColorMath.rgbToLab(196, 45, 50),   // R vermelho
        ColorMath.rgbToLab(40, 160, 85),   // F verde
        ColorMath.rgbToLab(240, 208, 45),  // D amarelo
        ColorMath.rgbToLab(238, 122, 35),  // L laranja
        ColorMath.rgbToLab(45, 85, 185),   // B azul
    )

    /** Every last layer with OLL done: 4! x 4! permutations with equal parity. */
    private val orientedStates: List<FaceletCube> by lazy {
        val perms = (0..3).flatMap { a ->
            (0..3).flatMap { b -> (0..3).map { c -> listOf(a, b, c, 6 - a - b - c) } }
        }.filter { it.toSet() == setOf(0, 1, 2, 3) }
        perms.flatMap { cp ->
            perms.map { ep ->
                CubieCube((cp + (4..7)).toIntArray(), IntArray(8), (ep + (4..11)).toIntArray(), IntArray(12))
            }
        }.filter { it.validate().ok }.map { FaceletCube.fromCubie(it) }
    }

    /** Colours of the six side stickers that the F and R photos show. */
    private fun sideRow(state: FaceletCube): List<Int> =
        state.stickers.slice(18..20) + state.stickers.slice(9..11)

    private fun capture(state: FaceletCube, rng: Random, noise: Double): LastLayerCapture {
        fun jitter() = (rng.nextDouble() * 2 - 1) * noise
        fun face(face: Face) = Array(9) { i ->
            val base = palette[state.stickers[face.index * 9 + i]]
            if (i == 4) base else Lab(base.l + jitter(), base.a + jitter(), base.b + jitter())
        }
        return LastLayerCapture(face(Face.U), face(Face.F), face(Face.R))
    }

    private fun solves(state: FaceletCube, formula: String, pll: Boolean): Boolean {
        val after = Notation.applyWithRotationUndo(state, formula).toCubie()
        return if (pll) {
            after.isSolvedUpToRotation()
        } else {
            Predicates.f2lSolved(after) && Predicates.ollSolved(after)
        }
    }

    @Test
    fun aCostlierNeighbourIsNeverReportedAsThePll() {
        val rng = Random(31)
        assertEquals(288, orientedStates.size)
        for (state in orientedStates) {
            val result = recognizer.recognize(capture(state, rng, noise = 2.0))
            val turns = listOf("", "U", "U2", "U'")
            if (turns.any { state.apply(it).isSolved() }) {
                assertEquals("$state", LastLayerStage.SOLVED, result.stage)
            } else {
                val message = "$state -> ${result.stage}/${result.caseId}: ${result.formula} ${result.errors}"
                assertTrue(message, solves(state, result.formula.orEmpty(), pll = true))
                assertTrue(message, result.verified)
            }
        }
    }

    @Test
    fun instructedFramingWinsWhenATurnedTopPhotoFitsEquallyWell() {
        // These states also fit F and R with the U photo turned in-plane.
        val states = listOf(
            "LUUUUUBUULBFRRRRRRRFBFFFFFFDDDDDDDDDULULLLLLLRRFBBBBBB",
            "BULUUUUUULBFRRRRRRRLBFFFFFFDDDDDDDDDRRFLLLLLLUFUBBBBBB",
            "RUBUUUUUUBRLRRRRRRFFRFFFFFFDDDDDDDDDFLLLLLLLLUBUBBBBBB",
        )
        for (text in states) {
            val state = FaceletCube.fromFaceletString(text)
            for (seed in 0 until 25) {
                val result = recognizer.recognize(capture(state, Random(seed), noise = 5.0))
                assertTrue("$text seed=$seed: ${result.formula}", solves(state, result.formula!!, pll = false))
            }
        }
    }

    @Test
    fun alternativesWorkFromTheCapturedAngle() {
        val cases = CaseRecognizer(repo)
        for ((setId, id, kind) in listOf(
            Triple("oll", "OLL 27", CaseKind.OLL),
            Triple("oll", "OLL 45", CaseKind.OLL),
            Triple("pll", "PLL T", CaseKind.PLL),
        )) {
            val base = cases.stateFor(repo.set(setId)!!.cases.first { it.id == id }, kind)!!
            for (turn in listOf("U", "U2", "U'")) {
                val state = base.apply(turn)
                val result = recognizer.recognize(capture(state, Random(1), noise = 3.0))
                assertEquals(id, result.caseId)
                assertTrue("$id sem alternativas: ${result.alternatives} ${result.note}", result.alternatives.size > 1)
                for (alg in result.alternatives) {
                    assertTrue("$id após '$turn': $alg", solves(state, alg, kind == CaseKind.PLL))
                }
                assertEquals(result.formula, result.alternatives.first())
            }
        }
    }

    @Test
    fun pllSkipThatStillNeedsAufIsPredicted() {
        val case = repo.set("oll")!!.cases.first { it.id == "OLL 27" }
        val base = CaseRecognizer(repo).stateFor(case, CaseKind.OLL)!!
        val formula = recognizer.recognize(capture(base, Random(1), noise = 0.0)).formula!!
        for (turn in listOf("U", "U2", "U'")) {
            val state = Notation.inverseState(FaceletCube.solved().apply(turn), formula)
            val result = recognizer.recognize(capture(state, Random(2), noise = 2.0))
            assertEquals("OLL 27", result.caseId)
            assertEquals("AUF '$turn'", "solved", result.predicted.firstOrNull()?.caseId)
        }
    }

    @Test
    fun anUndecidedStickerIsNotReportedAsCertain() {
        // Two states that differ only by red/orange, photographed with those
        // stickers exactly between both colours: either reading fits.
        val redOrange = setOf(Face.R.index, Face.L.index)
        val (a, b) = orientedStates.firstNotNullOf { x ->
            orientedStates.firstOrNull { y ->
                x != y && sideRow(x).zip(sideRow(y)).all { (p, q) -> p == q || setOf(p, q) == redOrange }
            }?.let { x to it }
        }
        val clean = capture(a, Random(5), noise = 0.0)
        val blurred = LastLayerCapture(clean.u, clean.f.copyOf(), clean.r.copyOf())
        sideRow(a).zip(sideRow(b)).forEachIndexed { i, (p, q) ->
            (if (i < 3) blurred.f else blurred.r)[i % 3] = palette[p].mix(palette[q])
        }
        val result = recognizer.recognize(blurred)
        assertFalse(result.note.orEmpty(), result.note.orEmpty().contains("célula(s) em dúvida"))
        assertFalse("${result.caseId} ${result.note}", result.verified)
        assertTrue(result.note.orEmpty().isNotBlank())
    }

    @Test
    fun solvedReadingWithADoubtfulCellIsNotCertain() {
        val capture = capture(FaceletCube.solved(), Random(3), noise = 2.0)
        capture.u[0] = palette[Face.B.index] // a reflection on one corner
        val result = recognizer.recognize(capture)
        assertEquals(LastLayerStage.SOLVED, result.stage)
        assertFalse(result.verified)
        assertTrue(result.note.orEmpty(), result.note.orEmpty().contains("em dúvida"))
    }
}
