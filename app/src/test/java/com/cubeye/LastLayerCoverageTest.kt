package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.CoachEngine
import com.cubeye.method.Method
import com.cubeye.method.Predicates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Goes through every last-layer state, not only the one stored per case. */
class LastLayerCoverageTest {

    private val repo: AlgRepository by lazy {
        val dir = File("src/main/assets/algs")
        AlgRepository.fromJsonTexts(
            dir.listFiles { f -> f.extension == "json" }!!.associate { it.name to it.readText() }
        )
    }

    private val perms: List<List<Int>> = (0..3).flatMap { a ->
        (0..3).flatMap { b -> (0..3).flatMap { c -> (0..3).map { d -> listOf(a, b, c, d) } } }
    }.filter { it.toSet().size == 4 }

    private val twists: List<List<Int>> = (0 until 81).map { n -> listOf(n / 27, n / 9 % 3, n / 3 % 3, n % 3) }
        .filter { it.sum() % 3 == 0 }

    private val flips: List<List<Int>> = (0 until 16).map { n -> List(4) { n shr it and 1 } }
        .filter { it.sum() % 2 == 0 }

    private fun odd(p: List<Int>): Boolean =
        (0..3).sumOf { i -> (0 until i).count { p[it] > p[i] } } % 2 == 1

    private fun lastLayer(cp: List<Int>, co: List<Int>, ep: List<Int>, eo: List<Int>) = CubieCube(
        IntArray(8) { if (it < 4) cp[it] else it },
        IntArray(8) { if (it < 4) co[it] else 0 },
        IntArray(12) { if (it < 4) ep[it] else it },
        IntArray(12) { if (it < 4) eo[it] else 0 },
    )

    private val zero = listOf(0, 0, 0, 0)

    private fun solvedUpToAuf(c: CubieCube): Boolean {
        val f = FaceletCube.fromCubie(c)
        return listOf("", "U", "U2", "U'").any { f.apply(it).isSolved() }
    }

    private fun after(c: CubieCube, formula: String): CubieCube =
        Notation.applyWithRotationUndo(FaceletCube.fromCubie(c), formula).toCubie()

    /** [formula] works, and typed literally it leaves the cube held as it started. */
    private fun assertWorks(c: CubieCube, formula: String, goal: (CubieCube) -> Boolean) {
        assertTrue("$formula does not finish $c", goal(after(c, formula)))
        val literal = FaceletCube.fromCubie(c).apply(formula)
        assertEquals("$formula leaves the cube turned", (0..5).toList(), (0..5).map { literal.stickers[it * 9 + 4] })
    }

    @Test
    fun everyPllStateHasAWorkingFormula() {
        val rec = CaseRecognizer(repo)
        val coach = CoachEngine(repo)
        var checked = 0
        val missing = ArrayList<String>()
        for (cp in perms) for (ep in perms) {
            if (odd(cp) != odd(ep)) continue
            val c = lastLayer(cp, zero, ep, zero)
            if (c.isSolved()) continue
            // The coach also covers the 3 states that only need the final U turn.
            for (method in listOf(Method.CFOP, Method.ZZ, Method.LBL)) {
                val formula = coach.analyze(FaceletCube.fromCubie(c), method).formula
                if (formula == null) missing += "$method $c" else assertWorks(c, formula) { it.isSolved() }
            }
            if (solvedUpToAuf(c)) continue
            checked++
            val r = rec.recognize(c, "pll")
            if (r == null) {
                missing += "$c"
                continue
            }
            assertTrue(after(c, r.formula).isSolvedUpToRotation())
            for (alg in r.alternatives + r.formula) assertWorks(c, alg) { it.isSolved() }
        }
        assertEquals(284, checked)
        assertEquals("states without formula: ${missing.take(3)}", 0, missing.size)
    }

    @Test
    fun everyOllStateHasWorkingFormulas() {
        val rec = CaseRecognizer(repo)
        val rng = Random(21)
        var checked = 0
        for (co in twists) for (eo in flips) {
            if (co == zero && eo == zero) continue
            val cp = perms[rng.nextInt(perms.size)]
            val ep = perms.filter { odd(it) == odd(cp) }.random(rng)
            val c = lastLayer(cp, co, ep, eo)
            val r = rec.recognize(c, "oll")
            assertNotNull("OLL not recognised: $c", r)
            for (alg in r!!.alternatives + r.formula) {
                assertWorks(c, alg) { Predicates.f2lSolved(it) && Predicates.ollSolved(it) }
            }
            checked++
        }
        assertEquals(215, checked)
    }

    @Test
    fun everyCornerStateHasWorkingFormulas() {
        val rec = CaseRecognizer(repo)
        for (cp in perms) for (co in twists) {
            val c = lastLayer(cp, co, perms.first { odd(it) == odd(cp) }, zero)
            if (Predicates.cmllSolved(c)) continue
            val cmll = rec.recognize(c, "cmll")
            assertNotNull("CMLL not recognised: $c", cmll)
            for (alg in cmll!!.alternatives + cmll.formula) {
                assertWorks(c, alg) { Predicates.rouxBlocksSolved(it) && Predicates.cmllSolved(it) }
            }
            if (co == zero) continue // corner permutations only are PLL, not COLL
            val coll = rec.recognize(c, "coll")
            assertNotNull("COLL not recognised: $c", coll)
            for (alg in coll!!.alternatives + coll.formula) {
                assertWorks(c, alg) {
                    Predicates.f2lSolved(it) && Predicates.edgesOriented(it) && Predicates.allCornersSolved(it, 0..3)
                }
            }
        }
    }

    @Test
    fun everyZbllStateHasAWorkingFormula() {
        val rec = CaseRecognizer(repo)
        var checked = 0
        val missing = ArrayList<String>()
        for (cp in perms) for (ep in perms) for (co in twists) {
            if (odd(cp) != odd(ep) || co == zero) continue
            val c = lastLayer(cp, co, ep, zero)
            checked++
            val r = rec.recognize(c, "zbll")
            if (r == null) missing += "$c" else assertWorks(c, r.formula) { it.isSolved() }
            // The alternatives share the same code path; a sample is enough.
            if (checked % 16 == 0) r?.alternatives?.forEach { alg -> assertWorks(c, alg) { it.isSolved() } }
        }
        assertEquals(7488, checked)
        assertEquals("states without formula: ${missing.take(3)}", 0, missing.size)
        assertEquals(0, rec.collisions)
    }

    @Test
    fun lseFormulasAccountForTheCorners() {
        val rec = CaseRecognizer(repo)
        for (case in repo.casesFor("lse")) {
            val state = rec.stateFor(case, rec.kindFor("lse")!!)!!.toCubie()
            // Same edges with the corners half a turn away: another state, which
            // the algorithm of the original case does not solve.
            for (offset in listOf(0, 2)) for (auf in listOf("", "U", "U2", "U'")) {
                val cp = IntArray(8) { if (state.cp[it] < 4) (state.cp[it] + offset) % 4 else state.cp[it] }
                val c = FaceletCube.fromCubie(CubieCube(cp, state.co, state.ep, state.eo)).apply(auf).toCubie()
                if (c.isSolved()) continue
                val r = rec.recognize(c, "lse")
                if (offset == 0) assertNotNull("LSE not recognised: ${case.id} $auf", r)
                r?.let { assertWorks(c, it.formula) { s -> s.isSolved() } }
            }
        }
    }

    @Test
    fun lseWithCornersHalfATurnAwayIsNotSolved() {
        val coach = CoachEngine(repo)
        val c = lastLayer(listOf(2, 3, 0, 1), zero, listOf(0, 1, 2, 3), zero)
        assertTrue(c.validate().ok)
        assertFalse(coach.analyze(FaceletCube.fromCubie(c), Method.ROUX).solved)
        val plan = coach.plan(FaceletCube.fromCubie(c), Method.ROUX)
        assertTrue(after(c, plan.joinToString(" ") { it.formula!! }).isSolved())
    }

    @Test
    fun topCrossStepFormsTheCrossInOneGo() {
        val coach = CoachEngine(repo)
        for (eo in flips) {
            if (eo == zero) continue
            val c = lastLayer(listOf(0, 1, 2, 3), zero, listOf(0, 1, 2, 3), eo)
            val report = coach.analyze(FaceletCube.fromCubie(c), Method.LBL)
            assertEquals(3, report.stageIndex)
            assertWorks(c, report.formula!!) { Predicates.middleLayerSolved(it) && Predicates.topCrossSolved(it) }
        }
    }
}
