package com.cubeye.method

import com.cubeye.cube.CubieCube
import com.cubeye.cube.Moves

/**
 * Exact breadth-first solvers for the small sub-problems that are cheap to
 * enumerate. They return a shortest face-turn sequence for the requested pieces,
 * which is exactly what a human coach wants for the cross and EOLine steps.
 *
 * The BFS loops are written without per-node allocations: they run on a phone
 * during the first analysis and must stay well under a second.
 */
object StageSolvers {

    private val base = Moves.base

    /** dest[m][slot] = slot that the piece currently at [slot] moves to. */
    private val dest: Array<IntArray> = Array(18) { mi ->
        val ep = base[mi].ep
        IntArray(12) { slot ->
            var found = -1
            for (i in 0..11) if (ep[i] == slot) { found = i; break }
            require(found >= 0)
            found
        }
    }

    /** flip[m][slot] = orientation change when the piece at [slot] is moved by m. */
    private val flip: Array<IntArray> = Array(18) { mi ->
        val eo = base[mi].eo
        IntArray(12) { slot -> eo[dest[mi][slot]] }
    }

    // ------------------------------------------------------------------
    // CFOP cross: the four D-layer edges, 12P4 * 2^4 = 190,080 states.
    // ------------------------------------------------------------------

    private val CROSS_PIECES = intArrayOf(4, 5, 6, 7)
    private val crossDist: ByteArray by lazy { buildCrossTable() }

    private fun buildCrossTable(): ByteArray {
        val dist = ByteArray(1 shl 20) { 0xFF.toByte() }
        val queue = IntArray(1 shl 20)
        val start = (4) or (5 shl 4) or (6 shl 8) or (7 shl 12)
        dist[start] = 0
        var head = 0
        var tail = 0
        queue[tail++] = start
        while (head < tail) {
            val code = queue[head++]
            val d = dist[code].toInt() and 0xFF
            if (d >= 12) continue
            val s0 = code and 0xF
            val s1 = (code ushr 4) and 0xF
            val s2 = (code ushr 8) and 0xF
            val s3 = (code ushr 12) and 0xF
            val o0 = (code ushr 16) and 1
            val o1 = (code ushr 17) and 1
            val o2 = (code ushr 18) and 1
            val o3 = (code ushr 19) and 1
            for (m in 0 until 18) {
                val dm = dest[m]
                val fm = flip[m]
                val n0 = dm[s0]; val n1 = dm[s1]; val n2 = dm[s2]; val n3 = dm[s3]
                val nc = n0 or (n1 shl 4) or (n2 shl 8) or (n3 shl 12) or
                    ((o0 xor fm[s0]) shl 16) or ((o1 xor fm[s1]) shl 17) or
                    ((o2 xor fm[s2]) shl 18) or ((o3 xor fm[s3]) shl 19)
                if ((dist[nc].toInt() and 0xFF) == 0xFF) {
                    dist[nc] = (d + 1).toByte()
                    queue[tail++] = nc
                }
            }
        }
        return dist
    }

    /** Exact distance (in face turns) from the current cross state to a solved cross. */
    fun crossDistance(cube: CubieCube): Int {
        val s0 = cube.ep.indexOfFirst { it == 4 }
        val s1 = cube.ep.indexOfFirst { it == 5 }
        val s2 = cube.ep.indexOfFirst { it == 6 }
        val s3 = cube.ep.indexOfFirst { it == 7 }
        if (s0 < 0 || s1 < 0 || s2 < 0 || s3 < 0) return 99
        val code = s0 or (s1 shl 4) or (s2 shl 8) or (s3 shl 12) or
            (cube.eo[s0] shl 16) or (cube.eo[s1] shl 17) or
            (cube.eo[s2] shl 18) or (cube.eo[s3] shl 19)
        val d = crossDist[code].toInt() and 0xFF
        return if (d == 0xFF) 99 else d
    }

    fun solveCross(cube: CubieCube): List<String>? {
        if (Predicates.crossSolved(cube)) return emptyList()
        val p0 = CROSS_PIECES[0]; val p1 = CROSS_PIECES[1]
        val p2 = CROSS_PIECES[2]; val p3 = CROSS_PIECES[3]
        val s0 = cube.ep.indexOfFirst { it == p0 }
        val s1 = cube.ep.indexOfFirst { it == p1 }
        val s2 = cube.ep.indexOfFirst { it == p2 }
        val s3 = cube.ep.indexOfFirst { it == p3 }
        if (s0 < 0 || s1 < 0 || s2 < 0 || s3 < 0) return null
        val o0 = cube.eo[s0]; val o1 = cube.eo[s1]
        val o2 = cube.eo[s2]; val o3 = cube.eo[s3]
        var code = s0 or (s1 shl 4) or (s2 shl 8) or (s3 shl 12) or
            (o0 shl 16) or (o1 shl 17) or (o2 shl 18) or (o3 shl 19)
        var d = crossDist[code].toInt() and 0xFF
        if (d == 0xFF) return null
        val out = ArrayList<String>(d)
        while (d > 0) {
            val cs0 = code and 0xF
            val cs1 = (code ushr 4) and 0xF
            val cs2 = (code ushr 8) and 0xF
            val cs3 = (code ushr 12) and 0xF
            val co0 = (code ushr 16) and 1
            val co1 = (code ushr 17) and 1
            val co2 = (code ushr 18) and 1
            val co3 = (code ushr 19) and 1
            var advanced = false
            for (m in 0 until 18) {
                val dm = dest[m]; val fm = flip[m]
                val n0 = dm[cs0]; val n1 = dm[cs1]; val n2 = dm[cs2]; val n3 = dm[cs3]
                val nc = n0 or (n1 shl 4) or (n2 shl 8) or (n3 shl 12) or
                    ((co0 xor fm[cs0]) shl 16) or ((co1 xor fm[cs1]) shl 17) or
                    ((co2 xor fm[cs2]) shl 18) or ((co3 xor fm[cs3]) shl 19)
                if ((crossDist[nc].toInt() and 0xFF) == d - 1) {
                    out += Moves.baseAlgs[m]
                    code = nc
                    d--
                    advanced = true
                    break
                }
            }
            if (!advanced) return null
        }
        return out
    }

    // ------------------------------------------------------------------
    // ZZ EOLine: edge orientation + DF/DB. eo(12) + slot5(4) + slot7(4).
    // ------------------------------------------------------------------

    private val eoLineDist: ByteArray by lazy { buildEoLineTable() }

    private fun buildEoLineTable(): ByteArray {
        val dist = ByteArray(1 shl 20) { 0xFF.toByte() }
        val queue = IntArray(1 shl 20)
        val start = (5 shl 12) or (7 shl 16)
        dist[start] = 0
        var head = 0
        var tail = 0
        queue[tail++] = start
        while (head < tail) {
            val code = queue[head++]
            val d = dist[code].toInt() and 0xFF
            if (d >= 13) continue
            val eoMask = code and 0xFFF
            val s5 = (code ushr 12) and 0xF
            val s7 = (code ushr 16) and 0xF
            for (m in 0 until 18) {
                val ep = base[m].ep
                val meo = base[m].eo
                var nmask = 0
                for (i in 0..11) {
                    val bit = (eoMask ushr ep[i]) and 1
                    if ((bit xor meo[i]) != 0) nmask = nmask or (1 shl i)
                }
                val nc = nmask or (dest[m][s5] shl 12) or (dest[m][s7] shl 16)
                if ((dist[nc].toInt() and 0xFF) == 0xFF) {
                    dist[nc] = (d + 1).toByte()
                    queue[tail++] = nc
                }
            }
        }
        return dist
    }

    fun solveEoLine(cube: CubieCube): List<String>? {
        if (Predicates.eolineSolved(cube)) return emptyList()
        val s5 = cube.ep.indexOfFirst { it == 5 }
        val s7 = cube.ep.indexOfFirst { it == 7 }
        if (s5 < 0 || s7 < 0) return null
        var eoMask = 0
        for (i in 0..11) if (cube.eo[i] != 0) eoMask = eoMask or (1 shl i)
        var code = eoMask or (s5 shl 12) or (s7 shl 16)
        var d = eoLineDist[code].toInt() and 0xFF
        if (d == 0xFF) return null
        val out = ArrayList<String>(d)
        while (d > 0) {
            val cmask = code and 0xFFF
            val cs5 = (code ushr 12) and 0xF
            val cs7 = (code ushr 16) and 0xF
            var advanced = false
            for (m in 0 until 18) {
                val ep = base[m].ep
                val meo = base[m].eo
                var nmask = 0
                for (i in 0..11) {
                    val bit = (cmask ushr ep[i]) and 1
                    if ((bit xor meo[i]) != 0) nmask = nmask or (1 shl i)
                }
                val nc = nmask or (dest[m][cs5] shl 12) or (dest[m][cs7] shl 16)
                if ((eoLineDist[nc].toInt() and 0xFF) == d - 1) {
                    out += Moves.baseAlgs[m]
                    code = nc
                    d--
                    advanced = true
                    break
                }
            }
            if (!advanced) return null
        }
        return out
    }
}
