package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.F2lSolver
import com.cubeye.method.Predicates
import com.cubeye.method.StageSolvers
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class F2lSolverTest {
    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!.associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    @Test
    fun solvesF2lFromCross() {
        val solver = F2lSolver(repo())
        val rng = Random(11)
        repeat(4) { n ->
            val scramble = Scrambles.randomMoveScramble(20, rng)
            var cube = FaceletCube.solved().apply(scramble).toCubie()
            val cross = StageSolvers.solveCross(cube)
            assertNotNull(cross)
            var f = FaceletCube.fromCubie(cube)
            for (m in cross!!) f = f.apply(m)
            cube = f.toCubie()
            assertTrue(Predicates.crossSolved(cube))

            var guard = 0
            while (!Predicates.f2lSolved(cube) && guard++ < 8) {
                val sol = solver.solve(cube)
                assertNotNull("no F2L solution at step $guard, scramble=$scramble", sol)
                f = Notation.applyWithRotationUndo(FaceletCube.fromCubie(cube), sol!!.formula)
                cube = f.toCubie()
            }
            assertTrue("F2L not solved: $scramble", Predicates.f2lSolved(cube))
            println("case $n ok")
        }
    }

    @Test
    fun zzF2lKeepsEdgesOriented() {
        val solver = F2lSolver(repo())
        val rng = Random(12)
        repeat(3) {
            val scramble = Scrambles.randomMoveScramble(20, rng)
            var cube = FaceletCube.solved().apply(scramble).toCubie()
            val eo = StageSolvers.solveEoLine(cube)
            assertNotNull(eo)
            var f = FaceletCube.fromCubie(cube)
            for (m in eo!!) f = f.apply(m)
            cube = f.toCubie()
            assertTrue(Predicates.eolineSolved(cube))
            var guard = 0
            while (!Predicates.zzF2lSolved(cube) && guard++ < 8) {
                val sol = solver.solve(cube, requireEo = true)
                assertNotNull("no ZZ F2L solution", sol)
                f = Notation.applyWithRotationUndo(FaceletCube.fromCubie(cube), sol!!.formula)
                cube = f.toCubie()
            }
            assertTrue(Predicates.zzF2lSolved(cube))
        }
    }
}
