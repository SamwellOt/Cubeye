package com.cubeye

import com.cubeye.cube.FaceletCube
import com.cubeye.method.Predicates
import com.cubeye.method.StageSolvers
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StageSolverTest {

    @Test
    fun crossSolverWorks() {
        val rng = Random(42)
        repeat(20) {
            val scramble = Scrambles.randomMoveScramble(20, rng)
            val cube = FaceletCube.solved().apply(scramble).toCubie()
            val sol = StageSolvers.solveCross(cube)
            assertNotNull("no cross solution for $scramble", sol)
            var after = cube
            for (m in sol!!) after = FaceletCube.fromCubie(after).apply(m).toCubie()
            assertTrue("cross not solved: $scramble -> $sol", Predicates.crossSolved(after))
        }
    }

    @Test
    fun eoLineSolverWorks() {
        val rng = Random(43)
        repeat(20) {
            val scramble = Scrambles.randomMoveScramble(20, rng)
            val cube = FaceletCube.solved().apply(scramble).toCubie()
            val sol = StageSolvers.solveEoLine(cube)
            assertNotNull("no EOLine solution for $scramble", sol)
            var c = cube
            for (m in sol!!) {
                val f = FaceletCube.fromCubie(c).apply(m).toCubie()
                c = f
            }
            assertTrue("EOLine not solved: $scramble -> $sol", Predicates.eolineSolved(c))
        }
    }
}
