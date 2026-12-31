package com.cubeye.solver

import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Face
import cs.min2phase.Search
import kotlin.random.Random

data class SolveResult(
    val moves: List<String>,
    val raw: String,
    val elapsedMs: Long,
) {
    val moveCount: Int get() = moves.size
    fun alg(): String = moves.joinToString(" ")
}

/**
 * Bridge to Shuang Chen's min2phase (Kociemba two-phase) solver.
 *
 * min2phase is dual-licensed GPLv3 / MIT; this project uses it under the MIT
 * option. See assets/licenses/min2phase-README.md.
 */
object Kociemba {
    @Volatile private var initialized = false
    @Volatile var initMillis: Long = 0
        private set

    fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val t0 = System.nanoTime()
            Search.init()
            initMillis = (System.nanoTime() - t0) / 1_000_000
            initialized = true
        }
    }

    /**
     * Returns a solution of at most [maxDepth] moves, or null if none was found
     * inside the probe budget. The search is deterministic for a given state and
     * budget, which is what the UI wants.
     */
    fun solve(
        cube: FaceletCube,
        maxDepth: Int = 21,
        probeMax: Long = 50_000_000,
        probeMin: Long = 0,
    ): SolveResult? {
        ensureInitialized()
        if (cube.isSolved()) return SolveResult(emptyList(), "", 0)
        val facelets = cube.toFaceletString()
        val t0 = System.nanoTime()
        val raw = Search().solution(facelets, maxDepth, probeMax, probeMin, 0)
        val elapsed = (System.nanoTime() - t0) / 1_000_000
        if (raw.isBlank() || raw.startsWith("Error")) return null
        val moves = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (moves.isEmpty()) return null
        // Defensive verification: a solver bug must never produce a wrong formula.
        val check = try {
            cube.apply(moves.joinToString(" ")).isSolved()
        } catch (_: Exception) {
            false
        }
        if (!check) return null
        return SolveResult(moves, raw.trim(), elapsed)
    }

    /** Tries a few depth budgets and keeps the shortest valid solution found. */
    fun solveBest(cube: FaceletCube, budgets: IntArray = intArrayOf(20, 21, 22)): SolveResult? {
        if (cube.isSolved()) return SolveResult(emptyList(), "", 0)
        var best: SolveResult? = null
        for (d in budgets) {
            val r = solve(cube, maxDepth = d) ?: continue
            if (best == null || r.moveCount < best!!.moveCount) best = r
        }
        return best
    }
}

object Scrambles {
    private fun permutation(n: Int, rng: Random): IntArray {
        val a = IntArray(n) { it }
        for (i in n - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val t = a[i]; a[i] = a[j]; a[j] = t
        }
        return a
    }

    private fun parity(a: IntArray): Int {
        var s = 0
        for (i in a.size - 1 downTo 1) for (j in i - 1 downTo 0) if (a[j] > a[i]) s++
        return s and 1
    }

    fun randomState(rng: Random = Random.Default): FaceletCube {
        val cp = permutation(8, rng)
        val ep = permutation(12, rng)
        val co = IntArray(8) { rng.nextInt(3) }
        co[7] = (3 - co.take(7).sum() % 3) % 3
        val eo = IntArray(12) { rng.nextInt(2) }
        eo[11] = eo.take(11).sum() % 2
        if (parity(cp) != parity(ep)) {
            val t = ep[0]; ep[0] = ep[1]; ep[1] = t
        }
        val cubie = CubieCube(cp, co, ep, eo)
        if (cubie.isSolved()) return randomState(rng)
        return FaceletCube.fromCubie(cubie)
    }

    /** Random-state scramble: solve a random state, then invert the solution. */
    fun randomStateScramble(rng: Random = Random.Default): String {
        val state = randomState(rng)
        val solution = Kociemba.solveBest(state) ?: return randomMoveScramble(20, rng)
        return solution.moves.reversed().joinToString(" ") { invertMove(it) }
    }

    fun randomMoveScramble(length: Int = 20, rng: Random = Random.Default): String {
        val faces = charArrayOf('U', 'R', 'F', 'D', 'L', 'B')
        val out = ArrayList<String>(length)
        var last = ' '
        var last2 = ' '
        while (out.size < length) {
            val f = faces[rng.nextInt(faces.size)]
            if (f == last) continue
            // Avoid a redundant sequence on parallel faces, e.g. R L R.
            if (f == last2 && Face.fromLetter(f)?.opposite?.letter == last) continue
            val amount = listOf("", "2", "'")[rng.nextInt(3)]
            out += "$f$amount"
            last2 = last
            last = f
        }
        return out.joinToString(" ")
    }

    fun invertMove(m: String): String {
        val face = m[0]
        return when {
            m.endsWith("2") -> "$face" + "2"
            m.endsWith("'") -> "$face"
            else -> "$face" + "'"
        }
    }

    fun inverseAlg(alg: String): String =
        alg.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.reversed().joinToString(" ") { invertMove(it) }
}
