package com.cubeye.method

import com.cubeye.cube.CubieCube

/** Piece-level predicates used by every method coach. */
object Predicates {

    fun cornerSolved(c: CubieCube, i: Int): Boolean = c.cp[i] == i && c.co[i] == 0
    fun edgeSolved(c: CubieCube, i: Int): Boolean = c.ep[i] == i && c.eo[i] == 0

    fun allCornersSolved(c: CubieCube, range: IntRange): Boolean = range.all { cornerSolved(c, it) }
    fun allEdgesSolved(c: CubieCube, range: IntRange): Boolean = range.all { edgeSolved(c, it) }

    fun crossSolved(c: CubieCube): Boolean = allEdgesSolved(c, 4..7)

    /** All pieces of the first two layers (everything except the U layer). */
    fun f2lSolved(c: CubieCube): Boolean =
        allCornersSolved(c, 4..7) && allEdgesSolved(c, 4..11)

    fun ollSolved(c: CubieCube): Boolean =
        (0..3).all { c.co[it] == 0 } && (0..3).all { c.eo[it] == 0 }

    fun pllSolved(c: CubieCube): Boolean = c.isSolved()

    fun llPermutedOnly(c: CubieCube): Boolean =
        f2lSolved(c) && ollSolved(c) && !c.isSolved()

    // Roux -------------------------------------------------------------

    /** 1x2x3 block on the left: DL, FL, BL edges + DLF, DBL corners. */
    fun rouxFirstBlockSolved(c: CubieCube): Boolean =
        edgeSolved(c, 6) && edgeSolved(c, 9) && edgeSolved(c, 10) &&
            cornerSolved(c, 5) && cornerSolved(c, 6)

    /** 1x2x3 block on the right: DR, FR, BR edges + DFR, DBR corners. */
    fun rouxSecondBlockSolved(c: CubieCube): Boolean =
        edgeSolved(c, 4) && edgeSolved(c, 8) && edgeSolved(c, 11) &&
            cornerSolved(c, 4) && cornerSolved(c, 7)

    fun rouxBlocksSolved(c: CubieCube): Boolean =
        rouxFirstBlockSolved(c) && rouxSecondBlockSolved(c)

    /** CMLL: the four U corners are solved, allowing a free AUF. */
    fun cmllSolved(c: CubieCube): Boolean {
        var st = c
        repeat(4) {
            if (allCornersSolved(st, 0..3)) return true
            st = st.apply(com.cubeye.cube.Moves.base[0])
        }
        return false
    }

    fun cornersSolvedUpToAuf(c: CubieCube): Boolean = cmllSolved(c)

    /** Last six edges after CMLL: UR, UF, UL, UB, DF, DB. */
    val LSE_EDGES = intArrayOf(0, 1, 2, 3, 5, 7)
    fun lseSolved(c: CubieCube): Boolean = LSE_EDGES.all { edgeSolved(c, it) }

    // ZZ ---------------------------------------------------------------

    fun edgesOriented(c: CubieCube): Boolean = (0..11).all { c.eo[it] == 0 }

    /** EOLine: all edges oriented and the DF/DB line edges solved. */
    fun eolineSolved(c: CubieCube): Boolean =
        edgesOriented(c) && edgeSolved(c, 5) && edgeSolved(c, 7)

    fun eocrossSolved(c: CubieCube): Boolean = edgesOriented(c) && crossSolved(c)

    /** ZZ F2L: both 1x2x3 blocks solved with EO preserved. */
    fun zzF2lSolved(c: CubieCube): Boolean = edgesOriented(c) && rouxBlocksSolved(c)

    // Beginner LBL ------------------------------------------------------

    fun bottomCrossSolved(c: CubieCube): Boolean = crossSolved(c)
    fun bottomLayerSolved(c: CubieCube): Boolean = allCornersSolved(c, 4..7) && crossSolved(c)
    fun middleLayerSolved(c: CubieCube): Boolean =
        bottomLayerSolved(c) && allEdgesSolved(c, 8..11)
    fun topCrossSolved(c: CubieCube): Boolean = (0..3).all { c.eo[it] == 0 }
    fun topFaceSolved(c: CubieCube): Boolean = topCrossSolved(c) && (0..3).all { c.co[it] == 0 }
    fun cubeSolved(c: CubieCube): Boolean = c.isSolved()
}
