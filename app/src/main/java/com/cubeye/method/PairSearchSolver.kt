package com.cubeye.method

import com.cubeye.cube.CubieCube
import com.cubeye.cube.Moves

/**
 * Generic IDA* fallback for an F2L pair. The published-algorithm pool covers
 * almost every human case, but a real scrambled cube can put the pair in a
 * configuration the 41 diagrams do not describe (for example both pieces in
 * other unsolved slots). This search always finds a valid continuation while
 * preserving the cross and the pairs that are already solved.
 */
object PairSearchSolver {

    private val cornerDest: Array<IntArray> = Array(18) { mi ->
        val cp = Moves.base[mi].cp
        IntArray(8) { slot ->
            var found = -1
            for (i in 0..7) if (cp[i] == slot) { found = i; break }
            require(found >= 0)
            found
        }
    }
    private val cornerTwist: Array<IntArray> = Array(18) { mi ->
        val co = Moves.base[mi].co
        IntArray(8) { slot -> co[cornerDest[mi][slot]] }
    }
    private val edgeDest: Array<IntArray> = Array(18) { mi ->
        val ep = Moves.base[mi].ep
        IntArray(12) { slot ->
            var found = -1
            for (i in 0..11) if (ep[i] == slot) { found = i; break }
            require(found >= 0)
            found
        }
    }
    private val edgeFlip: Array<IntArray> = Array(18) { mi ->
        val eo = Moves.base[mi].eo
        IntArray(12) { slot -> eo[edgeDest[mi][slot]] }
    }

    // 576 pair states per slot: (corner slot*3+ori) * 24 + (edge slot*2+ori).
    private val pairDist: Array<IntArray> by lazy { Array(4) { buildPairTable(it) } }

    private fun encode(cSlot: Int, cOri: Int, eSlot: Int, eOri: Int): Int =
        (cSlot * 3 + cOri) * 24 + (eSlot * 2 + eOri)

    private fun buildPairTable(slot: Int): IntArray {
        val dist = IntArray(576) { -1 }
        val queue = IntArray(576)
        val start = encode(4 + slot, 0, 8 + slot, 0)
        dist[start] = 0
        var head = 0
        var tail = 0
        queue[tail++] = start
        while (head < tail) {
            val code = queue[head++]
            val d = dist[code]
            val cs = code / 24 / 3
            val co = (code / 24) % 3
            val es = (code % 24) / 2
            val eo = code % 2
            for (m in 0 until 18) {
                val ncs = cornerDest[m][cs]
                val nco = (co + cornerTwist[m][cs]) % 3
                val nes = edgeDest[m][es]
                val neo = (eo + edgeFlip[m][es]) % 2
                val nc = encode(ncs, nco, nes, neo)
                if (dist[nc] < 0) {
                    dist[nc] = d + 1
                    queue[tail++] = nc
                }
            }
        }
        return dist
    }

    private fun pairDistance(slot: Int, c: CubieCube): Int {
        val cs = c.cp.indexOfFirst { it == 4 + slot }
        val es = c.ep.indexOfFirst { it == 8 + slot }
        if (cs < 0 || es < 0) return 99
        val d = pairDist[slot][encode(cs, c.co[cs], es, c.eo[es])]
        return if (d < 0) 99 else d
    }

    private val ZZ_MOVES = intArrayOf(
        0, 1, 2,      // U
        9, 10, 11,    // D
        3, 4, 5,      // R
        12, 13, 14,   // L
        7,            // F2
        16,           // B2
    )

    fun solve(
        cube: CubieCube,
        slot: Int,
        requireEo: Boolean = false,
        timeMs: Long = 1200,
        maxNodes: Int = 2_000_000,
    ): List<String>? {
        val targetCorner = 4 + slot
        val targetEdge = 8 + slot
        val preserved = (0..3).filter { it != slot && F2lSolver.slotSolved(cube, it) }
        val moves = if (requireEo) ZZ_MOVES else IntArray(18) { it }
        val deadline = System.nanoTime() + timeMs * 1_000_000
        var nodes = 0
        val path = ArrayList<Int>(16)

        fun heuristic(c: CubieCube): Int {
            var h = pairDistance(slot, c)
            h = maxOf(h, StageSolvers.crossDistance(c))
            for (s in preserved) h = maxOf(h, pairDistance(s, c))
            if (requireEo) {
                val eo = c.eo.count { it != 0 }
                h = maxOf(h, (eo + 3) / 4)
            }
            return h
        }

        fun goal(c: CubieCube): Boolean {
            if (!F2lSolver.slotSolved(c, slot)) return false
            if (!Predicates.crossSolved(c)) return false
            if (preserved.any { !F2lSolver.slotSolved(c, it) }) return false
            if (requireEo && !Predicates.edgesOriented(c)) return false
            return true
        }

        fun dfs(c: CubieCube, g: Int, bound: Int, lastFace: Int): Boolean {
            if (++nodes > maxNodes || System.nanoTime() > deadline) return false
            val h = heuristic(c)
            if (g + h > bound) return false
            if (h == 0 && goal(c)) return true
            if (g >= bound) return false
            for (m in moves) {
                val face = m / 3
                if (face == lastFace) continue
                val next = c.apply(Moves.base[m])
                path += m
                if (dfs(next, g + 1, bound, face)) return true
                path.removeAt(path.size - 1)
            }
            return false
        }

        var bound = heuristic(cube)
        while (bound <= 16 && System.nanoTime() < deadline) {
            nodes = 0
            path.clear()
            if (dfs(cube, 0, bound, -1)) {
                return path.map { Moves.baseAlgs[it] }
            }
            bound++
        }
        return null
    }
}
