package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.cube.FaceletCube
import com.cubeye.method.CoachEngine
import com.cubeye.method.Method
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class CoachPlanTest {

    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!.associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    /**
     * The user types the steps one after another on a real cube, so the joined
     * text has to solve it with no rotation undone in between.
     */
    @Test
    fun planTypedLiterallySolvesTheCube() {
        val coach = CoachEngine(repo())
        for (method in listOf(Method.CFOP, Method.ROUX, Method.ZZ, Method.LBL, Method.KOCIEMBA)) {
            val rng = Random(77)
            repeat(12) {
                val start = Scrambles.randomState(rng)
                val plan = coach.plan(start, method)
                val end = start.apply(plan.joinToString(" ") { it.formula!! })
                assertTrue("$method plan does not solve $start: ${plan.map { it.formula }}", end.isSolved())
            }
        }
    }

    @Test
    fun cfopPlanDoesNotFallBackInTheLastLayer() {
        val coach = CoachEngine(repo())
        val rng = Random(78)
        repeat(12) {
            val start = Scrambles.randomState(rng)
            val late = coach.plan(start, Method.CFOP).filter { it.stageIndex >= 2 }
            assertFalse("fallback for $start", late.any { it.fallback })
        }
    }

    @Test
    fun plansHandleSolvedAndAlmostSolvedCubes() {
        val coach = CoachEngine(repo())
        for (method in Method.entries) {
            assertTrue(coach.analyze(FaceletCube.solved(), method).solved)
            assertEquals(0, coach.plan(FaceletCube.solved(), method).size)
        }
        for (method in listOf(Method.CFOP, Method.ROUX, Method.ZZ, Method.LBL, Method.KOCIEMBA)) {
            for (move in listOf("U", "U2", "U'", "D", "R", "M2 E2 S2")) {
                val start = FaceletCube.solved().apply(move)
                val plan = coach.plan(start, method)
                assertTrue("$method after $move", start.apply(plan.joinToString(" ") { it.formula!! }).isSolved())
                if (move.startsWith("U")) {
                    assertEquals("$method after $move", 1, plan.size)
                    assertFalse("$method after $move", plan.single().fallback)
                }
            }
        }
    }
}
