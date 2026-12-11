package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseKind
import com.cubeye.alg.CaseRecognizer
import com.cubeye.analysis.Metrics
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.CoachEngine
import com.cubeye.method.Method
import com.cubeye.method.Predicates
import com.cubeye.method.StageSolvers
import com.cubeye.solver.Kociemba
import com.cubeye.solver.Scrambles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class CoachTest {
    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!.associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    @Test
    fun cfopStagesGiveWorkingFormulas() {
        val repo = repo()
        val coach = CoachEngine(repo)
        val cube = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, Random(3)))

        val cross = coach.analyze(cube, Method.CFOP)
        assertEquals(0, cross.stageIndex)
        assertNotNull(cross.formula)
        var c = Notation.applyWithRotationUndo(cube, cross.formula!!)
        assertTrue(Predicates.crossSolved(c.toCubie()))

        var guard = 0
        while (!Predicates.f2lSolved(c.toCubie()) && guard++ < 6) {
            val f2l = coach.analyze(c, Method.CFOP)
            assertEquals(1, f2l.stageIndex)
            assertNotNull("F2L formula missing", f2l.formula)
            c = Notation.applyWithRotationUndo(c, f2l.formula!!)
        }
        assertTrue(Predicates.f2lSolved(c.toCubie()))

        val oll = coach.analyze(c, Method.CFOP)
        if (oll.stageIndex == 2) {
            assertNotNull(oll.formula)
            val after = Notation.applyWithRotationUndo(c, oll.formula!!).toCubie()
            assertTrue("OLL did not orient", Predicates.ollSolved(after))
            val pll = coach.analyze(Notation.applyWithRotationUndo(c, oll.formula!!), Method.CFOP)
            if (!pll.solved) {
                assertNotNull(pll.formula)
                val solved = Notation.applyWithRotationUndo(
                    Notation.applyWithRotationUndo(c, oll.formula!!), pll.formula!!
                ).toCubie()
                assertTrue("PLL did not solve", solved.isSolved())
            }
        }
    }

    @Test
    fun cfopPlanShowsEveryRemainingFormula() {
        val coach = CoachEngine(repo())
        val cube = FaceletCube.solved().apply(Scrambles.randomMoveScramble(20, Random(9)))

        val plan = coach.plan(cube, Method.CFOP)
        assertTrue("plan should have several steps, got ${plan.size}", plan.size >= 2)

        var state = cube
        plan.forEachIndexed { i, step ->
            assertNotNull("step $i (${step.title}) has no formula", step.formula)
            val next = Notation.applyWithRotationUndo(state, step.formula!!)
            val report = coach.analyze(next, Method.CFOP)
            assertTrue(
                "step $i did not advance the method",
                report.solved || report.stageIndex >= step.stageIndex,
            )
            state = next
        }
        assertTrue("plan did not finish the solve", state.toCubie().isSolved())
    }

    @Test
    fun ollAndPllFormulasAreCorrect() {
        val repo = repo()
        val rec = CaseRecognizer(repo)
        val coach = CoachEngine(repo)
        val ollSet = repo.set("oll")!!
        for (case in ollSet.cases.take(8)) {
            val state = rec.stateFor(case, CaseKind.OLL) ?: continue
            val report = coach.analyze(state, Method.CFOP)
            assertNotNull("no OLL formula for ${case.id}", report.formula)
            val after = Notation.applyWithRotationUndo(state, report.formula!!).toCubie()
            assertTrue("OLL formula failed for ${case.id}: ${report.formula}", Predicates.ollSolved(after))
        }
        val pllSet = repo.set("pll")!!
        for (case in pllSet.cases.take(8)) {
            val state = rec.stateFor(case, CaseKind.PLL) ?: continue
            val report = coach.analyze(state, Method.CFOP)
            assertNotNull("no PLL formula for ${case.id}", report.formula)
            val after = Notation.applyWithRotationUndo(state, report.formula!!).toCubie()
            assertTrue("PLL formula failed for ${case.id}: ${report.formula}", after.isSolved())
        }
    }

    @Test
    fun metricsAreSane() {
        Kociemba.ensureInitialized()
        val cube = Scrambles.randomState(Random(5))
        val sol = Kociemba.solveBest(cube)
        assertNotNull(sol)
        val m = Metrics.compute(cube, sol)
        assertTrue(m.solutionMoves in 1..22)
        assertTrue(m.difficulty in 0..100)
        assertEquals(m.difficulty, m.distancePoints + m.piecesPoints + m.orientationPoints)
        assertTrue(m.orientationPercent in 0..100)
        assertTrue(m.probabilityAtMost in 0.0..1.0)
        assertTrue(m.piecesSolved in 0..20)
        assertTrue(m.speedEstimates.isNotEmpty())
        println("metrics: moves=${m.solutionMoves} diff=${m.difficulty} stage=${m.cfopStage} p<=d=${m.probabilityAtMost}")
    }

    @Test
    fun solvedCubeHasZeroComplexity() {
        val m = Metrics.compute(FaceletCube.solved(), null)
        assertEquals(0, m.difficulty)
        assertEquals(0, m.distancePoints)
        assertEquals(0, m.piecesPoints)
        assertEquals(0, m.orientationPoints)
        assertEquals(0, m.solutionMoves)
        assertEquals("Resolvido", m.cfopStage)
    }
}
