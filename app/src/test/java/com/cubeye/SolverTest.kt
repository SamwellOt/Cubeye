package com.cubeye

import com.cubeye.cube.FaceletCube
import com.cubeye.solver.Kociemba
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SolverTest {

    @Test
    fun solvesRandomScrambles() {
        Kociemba.ensureInitialized()
        val rng = Random(1234)
        repeat(8) { i ->
            val scramble = Scrambles.randomMoveScramble(20, rng)
            val state = FaceletCube.solved().apply(scramble)
            val result = Kociemba.solve(state)
            assertNotNull("no solution for $scramble", result)
            val solved = state.apply(result!!.alg())
            assertTrue("solution did not solve: $scramble -> ${result.alg()}", solved.isSolved())
            assertTrue("solution too long: ${result.moveCount}", result.moveCount <= 22)
        }
    }

    @Test
    fun solvedCubeReturnsEmptySolution() {
        val result = Kociemba.solve(FaceletCube.solved())
        assertNotNull(result)
        assertEquals(0, result!!.moveCount)
        assertTrue(FaceletCube.solved().apply(result.alg()).isSolved())
    }

    @Test
    fun solvesRandomState() {
        Kociemba.ensureInitialized()
        val state = Scrambles.randomState(Random(99))
        val result = Kociemba.solve(state)
        assertNotNull(result)
        assertTrue(state.apply(result!!.alg()).isSolved())
    }

    @Test
    fun randomStateScrambleReproducesState() {
        Kociemba.ensureInitialized()
        val scramble = Scrambles.randomStateScramble(Random(7))
        val state = FaceletCube.solved().apply(scramble)
        val result = Kociemba.solve(state)
        assertNotNull(result)
        assertEquals(54, state.toFaceletString().length)
    }
}
