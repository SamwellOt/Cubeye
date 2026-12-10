package com.cubeye

import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Moves
import com.cubeye.cube.Notation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeModelTest {

    @Test
    fun solvedCubeIsSolved() {
        val c = FaceletCube.solved()
        assertTrue(c.isSolved())
        assertTrue(c.toCubie().isSolved())
        assertTrue(c.toCubie().validate().ok)
    }

    @Test
    fun fourQuarterTurnsRestoreCube() {
        for (face in listOf("U", "R", "F", "D", "L", "B", "M", "E", "S", "r", "l", "u", "d", "f", "b", "x", "y", "z")) {
            var c = FaceletCube.solved()
            repeat(4) { c = c.apply(face) }
            assertTrue("$face x4 should be solved", c.isSolved())
        }
    }

    @Test
    fun sexyMoveOrderIsSix() {
        var c = FaceletCube.solved()
        repeat(6) { c = c.apply("R U R' U'") }
        assertTrue(c.isSolved())
    }

    @Test
    fun inverseRestoresScramble() {
        val scramble = "R U2 F' L D B2 R' U F2 D' L2 B U' R2 F D2 L' B'"
        val c = FaceletCube.solved().apply(scramble)
        assertNotEquals(FaceletCube.solved(), c)
        val back = c.apply(Notation.parse(scramble).reversed().map { it.inverse() })
        assertTrue(back.isSolved())
    }

    @Test
    fun cubieRoundTrip() {
        val scramble = "F R U' R' U' R U R' F' R U R' U' R' F R F'"
        val c = FaceletCube.solved().apply(scramble)
        val cubie = c.toCubie()
        val rebuilt = FaceletCube.fromCubie(cubie)
        assertEquals(c.toFaceletString(), rebuilt.toFaceletString())
    }

    @Test
    fun formattingRoundTripPreservesState() {
        val alg = "R U2 F' L D B2 R' U F2 D' L2 B U' R2 F D2 L' B' M E S r' u2"
        val moves = Notation.parse(alg)
        val formatted = Notation.format(moves)
        val a = FaceletCube.solved().apply(moves)
        val b = FaceletCube.solved().apply(formatted)
        assertEquals(a.toFaceletString(), b.toFaceletString())
    }

    @Test
    fun rotationNormalisationMatchesEquivalentFaceMove() {
        // y R is the same physical move as B in the original frame.
        val a = Notation.applyWithRotationUndo(FaceletCube.solved(), "y R")
        val b = FaceletCube.solved().apply("B")
        assertEquals(b.toFaceletString(), a.toFaceletString())

        // R y U == R U (y does not change a U turn).
        val c = Notation.applyWithRotationUndo(FaceletCube.solved(), "R y U")
        val d = FaceletCube.solved().apply("R U")
        assertEquals(d.toFaceletString(), c.toFaceletString())
    }

    @Test
    fun moveDefinitionsMatchStandardCubieTables() {
        // Values from Kociemba's classic moveCube table.
        assertEquals(listOf(3, 0, 1, 2, 4, 5, 6, 7), Moves.base[0].cp.toList())
        assertEquals(listOf(4, 1, 2, 0, 7, 5, 6, 3), Moves.base[3].cp.toList())
        assertEquals(listOf(1, 5, 2, 3, 0, 4, 6, 7), Moves.base[6].cp.toList())
    }

    @Test
    fun validationCatchesInvalidState() {
        val c = FaceletCube.solved()
        val f = c.stickers.copyOf()
        // Swap a U sticker with an R sticker to create an impossible piece.
        val tmp = f[0]; f[0] = f[9]; f[9] = tmp
        val invalid = FaceletCube.fromFaces(f)
        assertTrue(invalid.validate().errors.isNotEmpty())
    }

    @Test
    fun cubieMoveCompositionIsAssociative() {
        // (U R) applied to a cube equals U then R.
        val a = CubieCube.SOLVED.apply(Moves.base[0]).apply(Moves.base[3])
        var b = FaceletCube.solved().apply("U").apply("R").toCubie()
        assertEquals(a.cp.toList(), b.cp.toList())
        assertEquals(a.co.toList(), b.co.toList())
        assertEquals(a.ep.toList(), b.ep.toList())
        assertEquals(a.eo.toList(), b.eo.toList())
    }
}
