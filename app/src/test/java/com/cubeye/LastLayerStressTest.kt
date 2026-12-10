package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseKind
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.scan.ColorMath
import com.cubeye.scan.Lab
import com.cubeye.scan.LastLayerCapture
import com.cubeye.scan.LastLayerRecognizer
import com.cubeye.scan.MultiFrameAssembler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Real captures are messier than the idealised per-photo drift: exposure can
 * swing a lot, a sticker can pick up colour from its neighbour, and the top
 * photo may be turned in-plane. These cases must still resolve to the right
 * OLL/PLL.
 */
class LastLayerStressTest {

    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    private val palette = listOf(
        ColorMath.rgbToLab(235, 235, 228), // U branco
        ColorMath.rgbToLab(196, 45, 50),   // R vermelho
        ColorMath.rgbToLab(40, 160, 85),   // F verde
        ColorMath.rgbToLab(240, 208, 45),  // D amarelo
        ColorMath.rgbToLab(238, 122, 35),  // L laranja
        ColorMath.rgbToLab(45, 85, 185),   // B azul
    )

    private fun capture(
        state: FaceletCube,
        rng: Random,
        castA: Double,
        castB: Double,
        noise: Double,
        spill: Double,
    ): LastLayerCapture {
        fun face(face: Face): Array<Lab> {
            val exposure = 0.7 + rng.nextDouble() * 0.6
            val fa = castA + (rng.nextDouble() * 2 - 1) * 8.0
            val fb = castB + (rng.nextDouble() * 2 - 1) * 8.0
            return Array(9) { i ->
                val base = palette[state.stickers[face.index * 9 + i]]
                var a = base.a + fa
                var b = base.b + fb
                if (i != 4 && spill > 0 && rng.nextDouble() < 0.4) {
                    val other = palette[rng.nextInt(6)]
                    a = a * (1 - spill) + other.a * spill
                    b = b * (1 - spill) + other.b * spill
                }
                Lab(
                    base.l * exposure + (if (i == 4) 0.0 else (rng.nextDouble() * 2 - 1) * noise * 2),
                    a + (if (i == 4) 0.0 else (rng.nextDouble() * 2 - 1) * noise),
                    b + (if (i == 4) 0.0 else (rng.nextDouble() * 2 - 1) * noise),
                )
            }
        }
        return LastLayerCapture(u = face(Face.U), f = face(Face.F), r = face(Face.R))
    }

    @Test
    fun recognisesEveryCaseWithExposureSpillAndNoise() {
        val repo = repo()
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        val rng = Random(4242)
        var failed = 0
        val misses = ArrayList<String>()
        for (setId in listOf("oll", "pll")) {
            val kind = if (setId == "oll") CaseKind.OLL else CaseKind.PLL
            for (case in repo.set(setId)!!.cases) {
                val state = stateFor.stateFor(case, kind) ?: continue
                val castA = (rng.nextDouble() * 2 - 1) * 8.0
                val castB = (rng.nextDouble() * 2 - 1) * 8.0
                val result = recognizer.recognize(capture(state, rng, castA, castB, 8.0, 0.08))
                if (result.caseId != case.id) {
                    failed++
                    if (misses.size < 10) {
                        misses += "$setId ${case.id} -> ${result.stage}/${result.caseId} " +
                            result.errors.firstOrNull()
                    }
                }
            }
        }
        assertEquals(misses.joinToString("\n"), 0, failed)
    }

    @Test
    fun recognisesWhenTheTopPhotoIsTurnedInPlane() {
        val repo = repo()
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        for ((id, kind) in listOf(
            "OLL 27" to CaseKind.OLL,
            "OLL 1" to CaseKind.OLL,
            "PLL T" to CaseKind.PLL,
            "PLL Ua" to CaseKind.PLL,
        )) {
            val case = repo.set(if (kind == CaseKind.OLL) "oll" else "pll")!!
                .cases.first { it.id == id }
            val state = stateFor.stateFor(case, kind)!!
            val base = capture(state, Random(id.hashCode()), 0.0, 0.0, 6.0, 0.10)
            for (turn in 0..3) {
                val rotated = LastLayerCapture(
                    MultiFrameAssembler.rotateFace(base.u, turn),
                    base.f,
                    base.r,
                )
                val result = recognizer.recognize(rotated)
                assertEquals("$id com U girado $turn×90°", id, result.caseId)
            }
        }
    }
}
