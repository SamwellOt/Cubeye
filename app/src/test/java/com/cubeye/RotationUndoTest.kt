package com.cubeye

import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import org.junit.Assert.assertEquals
import org.junit.Test

class RotationUndoTest {
    private fun eqUndo(a: String, b: String) {
        val x = Notation.applyWithRotationUndo(FaceletCube.solved(), a).toFaceletString()
        val y = FaceletCube.solved().apply(b).toFaceletString()
        assertEquals("$a (with undo) != $b", y, x)
    }

    @Test
    fun trailingRotationIsANoOp() {
        eqUndo("M x", "M")
        eqUndo("R U x", "R U")
        eqUndo("R U x'", "R U")
        eqUndo("R U M x", "R U M")
        eqUndo("R U M x'", "R U M")
    }

    @Test
    fun leadingRotationRelabelsMoves() {
        eqUndo("x R", "R")
        eqUndo("x M", "M")
        eqUndo("y M", "S")
        eqUndo("z M", "E")
    }

    @Test
    fun fullZbllMinusTrailingRotation() {
        eqUndo("R' U' R U' R' U R U L U' R' U M x", "R' U' R U' R' U R U L U' R' U M")
    }
}
