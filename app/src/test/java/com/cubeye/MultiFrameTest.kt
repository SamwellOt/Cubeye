package com.cubeye

import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.scan.FaceStabilizer
import com.cubeye.scan.Lab
import com.cubeye.scan.MultiFrameAssembler
import com.cubeye.scan.MultiFrameSession
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MultiFrameTest {

    private val palette = listOf(
        Lab(94.0, -1.0, 2.0),
        Lab(50.0, 62.0, 40.0),
        Lab(55.0, -48.0, 38.0),
        Lab(91.0, -4.0, 78.0),
        Lab(65.0, 32.0, 58.0),
        Lab(32.0, 22.0, -52.0),
    )

    private fun noisy(lab: Lab, rng: Random, amp: Double = 3.0) = Lab(
        lab.l + (rng.nextDouble() * 2 - 1) * amp,
        lab.a + (rng.nextDouble() * 2 - 1) * amp,
        lab.b + (rng.nextDouble() * 2 - 1) * amp,
    )

    private fun face(state: FaceletCube, face: Face, rng: Random): Array<Lab> = Array(9) { i ->
        val base = palette[state.stickers[face.index * 9 + i]]
        if (i == 4) base else noisy(base, rng)
    }

    @Test
    fun mergesRepeatedObservationsAndKeepsDistinctFaces() {
        val rng = Random(5)
        val session = MultiFrameSession()
        val state = FaceletCube.solved()
        repeat(5) { session.observe(face(state, Face.F, rng)) }
        assertEquals(1, session.count)
        assertTrue(session.snapshots[0].observations.size in 2..6)

        session.observe(face(state, Face.R, rng))
        assertEquals(2, session.count)

        session.observe(face(state, Face.F, rng))
        assertEquals(2, session.count)
    }

    @Test
    fun removeLastDropsOnlyTheMostRecentFace() {
        val rng = Random(15)
        val state = FaceletCube.solved()
        val session = MultiFrameSession()
        session.observe(face(state, Face.F, rng))
        session.observe(face(state, Face.R, rng))
        session.observe(face(state, Face.B, rng))
        assertEquals(3, session.count)

        assertTrue(session.removeLast())
        assertEquals(2, session.count)
        assertEquals(palette[Face.F.index].a, session.snapshots[0].merged()[4].a, 6.0)
        assertEquals(palette[Face.R.index].a, session.snapshots[1].merged()[4].a, 6.0)

        assertTrue(session.removeLast())
        assertTrue(session.removeLast())
        assertEquals(0, session.count)
        assertTrue(!session.removeLast())
    }

    @Test
    fun stabilizerOnlyAcceptsAfterAStableRun() {
        val rng = Random(6)
        val state = FaceletCube.solved()
        val stabilizer = FaceStabilizer(needed = 2, threshold = 6.0)
        val sample = face(state, Face.U, rng)
        assertTrue(!stabilizer.offer(sample))
        assertTrue(!stabilizer.offer(sample))
        assertTrue(stabilizer.offer(sample))
        assertTrue(!stabilizer.offer(face(state, Face.R, rng)))
    }

    @Test
    fun assemblesSixFacesWhenRotatingLeft() {
        val rng = Random(7)
        val state = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, rng))
        val up = face(state, Face.U, rng)
        val down = face(state, Face.D, rng)
        // Capture order for a left-hand sweep: F, R, B, L.
        val sides = listOf(Face.F, Face.R, Face.B, Face.L).map { face(state, it, rng) }
        val result = MultiFrameAssembler.build(sides, up, down, rotateLeft = true)
        assertEquals(result.errors.toString(), 0, result.errors.size)
        assertNotNull(result.cube)
        assertEquals(state.toFaceletString(), result.cube!!.toFaceletString())
    }

    @Test
    fun assemblesSixFacesWhenRotatingRight() {
        val rng = Random(8)
        val state = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, rng))
        val up = face(state, Face.U, rng)
        val down = face(state, Face.D, rng)
        // Capture order for a right-hand sweep: F, L, B, R.
        val sides = listOf(Face.F, Face.L, Face.B, Face.R).map { face(state, it, rng) }
        val result = MultiFrameAssembler.build(sides, up, down, rotateLeft = false)
        assertEquals(result.errors.toString(), 0, result.errors.size)
        assertNotNull(result.cube)
        assertEquals(state.toFaceletString(), result.cube!!.toFaceletString())
    }

    @Test
    fun findsTheCorrectCycleEvenWhenTheSweepOrderWasMixed() {
        val rng = Random(9)
        val state = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, rng))
        val faces = Face.entries.associateWith { face(state, it, rng) }
        val sides = listOf(Face.B, Face.F, Face.L, Face.R).map { faces.getValue(it) }
        val assembly = MultiFrameAssembler.assemble(
            sides,
            faces.getValue(Face.U),
            faces.getValue(Face.D),
            preferLeft = true,
        )
        assertEquals(assembly.result.errors.toString(), 0, assembly.result.errors.size)
        assertNotNull(assembly.result.cube)
        assertTrue(assembly.result.cube!!.validate().ok)
    }

    @Test
    fun mergesUniformObservationsOfTheSameFace() {
        val rng = Random(12)
        val session = MultiFrameSession()
        repeat(6) {
            session.observe(Array(9) { noisy(palette[Face.R.index], rng) })
        }
        assertEquals(1, session.count)
        val merged = session.snapshots[0].merged()
        assertEquals(palette[Face.R.index].l, merged[4].l, 3.0)
        assertEquals(palette[Face.R.index].a, merged[4].a, 3.0)
        assertEquals(palette[Face.R.index].b, merged[4].b, 3.0)
    }

    @Test
    fun recoversWhenThePoleCapturesAreTurnedInPlane() {
        val rng = Random(13)
        val state = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, rng))
        val faces = Face.entries.associateWith { face(state, it, rng) }
        // The user showed U and D, but did not keep the front edge exactly where
        // the hint asked; each pole photo is turned by a different amount.
        val up = MultiFrameAssembler.rotateFace(faces.getValue(Face.U), 1)
        val down = MultiFrameAssembler.rotateFace(faces.getValue(Face.D), 3)
        val sides = listOf(Face.F, Face.R, Face.B, Face.L).map { faces.getValue(it) }
        val asm = MultiFrameAssembler.assemble(sides, up, down, preferLeft = true)
        assertEquals(asm.result.errors.toString(), 0, asm.result.errors.size)
        assertNotNull(asm.result.cube)
        assertTrue(asm.result.cube!!.validate().ok)
        assertEquals(state.toFaceletString(), asm.result.cube!!.toFaceletString())
    }

    @Test
    fun keepsInstructedOrderWhenNoPermutationIsValid() {
        val rng = Random(10)
        val state = FaceletCube.solved()
        val faces = Face.entries.associateWith { face(state, it, rng) }
        // Corrompe B para que a contagem de cores nunca feche um cubo legal.
        val badB = faces.getValue(Face.B).copyOf()
        badB[0] = palette[Face.R.index]
        val sides = listOf(Face.F, Face.R, Face.B, Face.L).map {
            if (it == Face.B) badB else faces.getValue(it)
        }
        val asm = MultiFrameAssembler.assemble(
            sides,
            faces.getValue(Face.U),
            faces.getValue(Face.D),
            preferLeft = true,
        )
        assertTrue(asm.result.errors.isNotEmpty())
        // Sem ordem valida, preserva o enquadramento instruido.
        assertEquals(false, asm.adjusted)
        assertEquals(sides[0].toList(), asm.ordered[2].toList()) // F
        assertEquals(sides[1].toList(), asm.ordered[1].toList()) // R
        assertEquals(sides[2].toList(), asm.ordered[5].toList()) // B
        assertEquals(sides[3].toList(), asm.ordered[4].toList()) // L
    }

    @Test
    fun reportsWhenATurnedPoleFitsMoreThanOneCube() {
        // After R2 L2 the U photo turned in-plane fits two different cubes.
        val rng = Random(16)
        val state = FaceletCube.solved().apply("R2 L2")
        val faces = Face.entries.associateWith { face(state, it, rng) }
        val sides = listOf(Face.F, Face.R, Face.B, Face.L).map { faces.getValue(it) }
        val up = faces.getValue(Face.U)
        val down = faces.getValue(Face.D)

        val turned = MultiFrameAssembler.assemble(
            sides, MultiFrameAssembler.rotateFace(up, 1), down, preferLeft = true,
        )
        assertTrue(turned.result.errors.isNotEmpty())

        // As instructed, the same cube is a certain reading.
        val instructed = MultiFrameAssembler.assemble(sides, up, down, preferLeft = true)
        assertEquals(emptyList<String>(), instructed.result.errors)
        assertEquals(state, instructed.result.cube)
    }

    @Test
    fun startingOnAnotherFaceIsNotAmbiguous() {
        val rng = Random(17)
        val state = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, rng))
        val sides = listOf(Face.R, Face.B, Face.L, Face.F).map { face(state, it, rng) }
        val asm = MultiFrameAssembler.assemble(
            sides, face(state, Face.U, rng), face(state, Face.D, rng), preferLeft = true,
        )
        assertEquals(emptyList<String>(), asm.result.errors)
        assertTrue(asm.result.cube!!.validate().ok)
    }
}
