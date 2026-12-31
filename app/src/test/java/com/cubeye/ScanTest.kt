package com.cubeye

import com.cubeye.cube.FaceletCube
import com.cubeye.scan.ColorMath
import com.cubeye.scan.Lab
import com.cubeye.scan.ScanSession
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ScanTest {

    private val palette = listOf(
        Lab(94.0, -1.0, 2.0),    // U branco
        Lab(50.0, 62.0, 40.0),   // R vermelho
        Lab(55.0, -48.0, 38.0),  // F verde
        Lab(91.0, -4.0, 78.0),   // D amarelo
        Lab(65.0, 32.0, 58.0),   // L laranja
        Lab(32.0, 22.0, -52.0),  // B azul
    )

    private fun noisy(lab: Lab, rng: Random, amp: Double = 4.0): Lab = Lab(
        lab.l + (rng.nextDouble() * 2 - 1) * amp,
        lab.a + (rng.nextDouble() * 2 - 1) * amp,
        lab.b + (rng.nextDouble() * 2 - 1) * amp,
    )

    @Test
    fun hungarianSolvesSimpleAssignment() {
        val cost = arrayOf(
            doubleArrayOf(1.0, 9.0, 9.0, 9.0),
            doubleArrayOf(9.0, 1.0, 9.0, 9.0),
            doubleArrayOf(9.0, 9.0, 1.0, 9.0),
            doubleArrayOf(9.0, 9.0, 9.0, 1.0),
        )
        val a = ColorMath.hungarian(cost)
        assertEquals(listOf(0, 1, 2, 3), a.toList())
    }

    @Test
    fun reconstructsScrambledCubeFromSyntheticSamples() {
        val rng = Random(77)
        repeat(5) {
            val state = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, rng))
            val session = ScanSession()
            for (f in 0..5) {
                val samples = Array(9) { i ->
                    noisy(palette[state.stickers[f * 9 + i]], rng)
                }
                // The centre is a fixed anchor.
                samples[4] = palette[f]
                session.addFace(samples)
            }
            val result = session.build()
            assertTrue(result.errors.toString(), result.errors.isEmpty())
            assertNotNull(result.cube)
            assertEquals(state.toFaceletString(), result.cube!!.toFaceletString())
        }
    }

    @Test
    fun reportsAmbiguousCentres() {
        val rng = Random(78)
        val session = ScanSession()
        for (f in 0..5) {
            val samples = Array(9) { i -> noisy(palette[0], rng) }
            samples[4] = palette[0]
            session.addFace(samples)
        }
        val result = session.build()
        assertTrue(result.errors.isNotEmpty())
    }

    @Test
    fun sixCopiesOfOneFaceAreNotASolvedCube() {
        // Without noise the assignment has no preference and used to return a
        // valid solved cube, with full quality and no error.
        for (colour in listOf(Lab(0.0, 0.0, 0.0), palette[0], palette[1])) {
            val session = ScanSession()
            repeat(6) { session.addFace(Array(9) { colour }) }
            assertTrue(session.build().errors.isNotEmpty())
        }
    }

    @Test
    fun repeatedFaceIsNamedInTheFirstError() {
        val rng = Random(80)
        val session = ScanSession()
        // R captured again where L was expected.
        for (f in listOf(0, 1, 2, 3, 1, 5)) session.addFace(Array(9) { noisy(palette[f], rng, 0.8) })
        assertTrue(session.build().errors.first().startsWith("As faces R e L têm o mesmo centro"))
    }
}
