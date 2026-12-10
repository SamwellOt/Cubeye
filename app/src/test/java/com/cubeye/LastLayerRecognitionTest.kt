package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseKind
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.scan.Lab
import com.cubeye.scan.LastLayerCapture
import com.cubeye.scan.LastLayerRecognizer
import com.cubeye.scan.LastLayerStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LastLayerRecognitionTest {

    private val palette = listOf(
        Lab(94.0, -1.0, 2.0),    // U branco
        Lab(50.0, 62.0, 40.0),   // R vermelho
        Lab(55.0, -48.0, 38.0),  // F verde
        Lab(91.0, -4.0, 78.0),   // D amarelo
        Lab(65.0, 32.0, 58.0),   // L laranja
        Lab(32.0, 22.0, -52.0),  // B azul
    )

    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    private fun face(state: FaceletCube, face: Face, palette: List<Lab>, rng: Random, amp: Double): Array<Lab> {
        return Array(9) { i ->
            val base = palette[state.stickers[face.index * 9 + i]]
            if (i == 4) base else Lab(
                base.l + (rng.nextDouble() * 2 - 1) * amp,
                base.a + (rng.nextDouble() * 2 - 1) * amp,
                base.b + (rng.nextDouble() * 2 - 1) * amp,
            )
        }
    }

    private fun capture(
        state: FaceletCube,
        palette: List<Lab> = this.palette,
        seed: Int = 1,
        amp: Double = 4.0,
    ): LastLayerCapture {
        val rng = Random(seed)
        return LastLayerCapture(
            u = face(state, Face.U, palette, rng, amp),
            f = face(state, Face.F, palette, rng, amp),
            r = face(state, Face.R, palette, rng, amp),
        )
    }

    @Test
    fun everyOllCaseIsRecognisedFromThreeFaces() {
        val repo = repo()
        val cases = repo.set("oll")!!
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        var checked = 0
        var failed = 0
        for (case in cases.cases) {
            val state = stateFor.stateFor(case, CaseKind.OLL) ?: continue
            val result = recognizer.recognize(capture(state, seed = case.id.hashCode()))
            checked++
            if (result.stage != LastLayerStage.OLL || result.caseId != case.id) {
                failed++
                println("OLL MISS ${case.id} -> ${result.stage}/${result.caseId} ${result.errors}")
            }
            assertTrue("${case.id}: ${result.errors}", result.verified || result.errors.isNotEmpty())
            if (result.verified && result.formula != null) {
                assertTrue("${case.id}: OLL formula did not predict a PLL", result.predicted.isNotEmpty())
            }
        }
        println("OLL checked=$checked failed=$failed")
        assertEquals(0, failed)
    }

    @Test
    fun everyPllCaseIsRecognisedFromThreeFaces() {
        val repo = repo()
        val cases = repo.set("pll")!!
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        var checked = 0
        var failed = 0
        for (case in cases.cases) {
            val state = stateFor.stateFor(case, CaseKind.PLL) ?: continue
            val result = recognizer.recognize(capture(state, seed = case.id.hashCode()))
            checked++
            if (result.stage != LastLayerStage.PLL || result.caseId != case.id) {
                failed++
                println("PLL MISS ${case.id} -> ${result.stage}/${result.caseId} ${result.errors}")
            }
            assertTrue("${case.id}: ${result.errors}", result.verified || result.errors.isNotEmpty())
        }
        println("PLL checked=$checked failed=$failed")
        assertEquals(0, failed)
    }

    @Test
    fun recognitionIsInvariantUnderAuf() {
        val repo = repo()
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        val oll = stateFor.stateFor(repo.set("oll")!!.cases.first { it.id == "OLL 27" }, CaseKind.OLL)!!
        val pll = stateFor.stateFor(repo.set("pll")!!.cases.first { it.id == "PLL T" }, CaseKind.PLL)!!
        for (turn in listOf("", "U", "U2", "U'")) {
            val ollState = if (turn.isBlank()) oll else oll.apply(turn)
            val pllState = if (turn.isBlank()) pll else pll.apply(turn)
            val ollResult = recognizer.recognize(capture(ollState, seed = turn.hashCode()))
            val pllResult = recognizer.recognize(capture(pllState, seed = turn.hashCode() + 7))
            assertEquals("OLL 27 with AUF '$turn'", "OLL 27", ollResult.caseId)
            assertEquals("PLL T with AUF '$turn'", "PLL T", pllResult.caseId)
        }
    }

    @Test
    fun worksWithANonStandardButConsistentColourScheme() {
        val repo = repo()
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        // Reassign the three opposite pairs to different axes and swap within
        // pairs. This is a real-world "custom colour scheme" that still uses
        // white/yellow, red/orange and green/blue as opposites.
        val pairs = listOf(
            palette[0] to palette[3], // white / yellow
            palette[1] to palette[4], // red / orange
            palette[2] to palette[5], // green / blue
        )
        val order = listOf(0, 1, 2).shuffled(Random(9))
        val scheme = MutableList(6) { palette[it] }
        for (axis in 0..2) {
            val (a, b) = pairs[order[axis]]
            val swap = (axis % 2) == 1
            val first = if (swap) b else a
            val second = if (swap) a else b
            when (axis) {
                0 -> { scheme[0] = first; scheme[3] = second }
                1 -> { scheme[1] = first; scheme[4] = second }
                else -> { scheme[2] = first; scheme[5] = second }
            }
        }
        val cases = listOf(
            "oll" to CaseKind.OLL,
            "pll" to CaseKind.PLL,
        )
        for ((setId, kind) in cases) {
            val case = repo.set(setId)!!.cases.first()
            val state = stateFor.stateFor(case, kind)!!
            val result = recognizer.recognize(capture(state, palette = scheme, seed = 11))
            assertEquals("$setId under custom scheme: ${result.errors}", case.id, result.caseId)
        }
    }

    @Test
    fun solvedLastLayerIsReportedAsSolved() {
        val recognizer = LastLayerRecognizer(repo())
        val result = recognizer.recognize(capture(FaceletCube.solved(), seed = 3))
        assertEquals(LastLayerStage.SOLVED, result.stage)
        assertTrue(result.verified)
    }

    @Test
    fun pllSkipWithAufIsReportedAsSolved() {
        val recognizer = LastLayerRecognizer(repo())
        for (turn in listOf("U", "U2", "U'")) {
            val state = FaceletCube.solved().apply(turn)
            val result = recognizer.recognize(capture(state, seed = turn.hashCode()))
            assertEquals("AUF '$turn'", LastLayerStage.SOLVED, result.stage)
            assertTrue("AUF '$turn': ${result.errors}", result.verified)
            assertTrue("AUF '$turn' deve citar AUF: ${result.note}", result.note?.contains("AUF") == true)
        }
    }

    @Test
    fun noisyCaptureStillRecognisesPll() {
        val repo = repo()
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        val state = stateFor.stateFor(
            repo.set("pll")!!.cases.first { it.id == "PLL Ua" },
            CaseKind.PLL,
        )!!
        val result = recognizer.recognize(capture(state, seed = 21, amp = 9.0))
        assertNotNull(result.caseId)
        assertEquals("PLL Ua", result.caseId)
    }
}
