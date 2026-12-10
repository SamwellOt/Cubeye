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
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * The three last-layer photos are taken separately, so each has its own
 * exposure and white balance. This runs every OLL and PLL case with realistic
 * sticker colours plus per-photo exposure and colour-cast drift.
 */
class LastLayerRobustnessTest {

    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    // Plausible plastic-sticker colours under a neutral light.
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
        wbA: Double,
        wbB: Double,
        noise: Double = 5.0,
    ): LastLayerCapture {
        // Every photo has its own exposure and white balance, like a phone
        // camera re-metering between captures.
        fun face(face: Face): Array<Lab> {
            val exposure = 0.80 + rng.nextDouble() * 0.40
            val fa = wbA + (rng.nextDouble() * 2 - 1) * 5.0
            val fb = wbB + (rng.nextDouble() * 2 - 1) * 5.0
            return Array(9) { i ->
                val base = palette[state.stickers[face.index * 9 + i]]
                if (i == 4) {
                    Lab(base.l * exposure, base.a + fa, base.b + fb)
                } else {
                    Lab(
                        base.l * exposure + (rng.nextDouble() * 2 - 1) * noise * 2,
                        base.a + fa + (rng.nextDouble() * 2 - 1) * noise,
                        base.b + fb + (rng.nextDouble() * 2 - 1) * noise,
                    )
                }
            }
        }
        return LastLayerCapture(u = face(Face.U), f = face(Face.F), r = face(Face.R))
    }

    @Test
    fun recognisesEveryCaseWithPerPhotoExposureAndWhiteBalanceDrift() {
        val repo = repo()
        val stateFor = CaseRecognizer(repo)
        val recognizer = LastLayerRecognizer(repo)
        val rng = Random(123)
        var checked = 0
        var failed = 0
        val misses = ArrayList<String>()
        for (setId in listOf("oll", "pll")) {
            val kind = if (setId == "oll") CaseKind.OLL else CaseKind.PLL
            for (case in repo.set(setId)!!.cases) {
                val state = stateFor.stateFor(case, kind) ?: continue
                val wbA = (rng.nextDouble() * 2 - 1) * 12.0
                val wbB = (rng.nextDouble() * 2 - 1) * 12.0
                val result = recognizer.recognize(capture(state, rng, wbA, wbB))
                checked++
                if (result.caseId != case.id) {
                    failed++
                    if (misses.size < 15) {
                        misses += "$setId ${case.id} -> ${result.stage}/${result.caseId} wb=(${"%.1f".format(wbA)},${"%.1f".format(wbB)}) ${result.errors.firstOrNull()}"
                    }
                }
            }
        }
        println("checked=$checked failed=$failed")
        misses.forEach { println("MISS $it") }
        org.junit.Assert.assertEquals(misses.joinToString("\n"), 0, failed)
    }
}
