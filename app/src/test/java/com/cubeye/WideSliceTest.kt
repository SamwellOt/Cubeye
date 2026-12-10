package com.cubeye

import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Moves
import com.cubeye.cube.Notation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WideSliceTest {
    private fun eq(a: String, b: String) {
        val x = FaceletCube.solved().apply(a).toFaceletString()
        val y = FaceletCube.solved().apply(b).toFaceletString()
        assertEquals("$a != $b", y, x)
    }

    @Test
    fun wideIdentities() {
        eq("r", "R M'")
        eq("l", "L M")
        eq("u", "U E'")
        eq("d", "D E")
        eq("f", "F S")
        eq("b", "B S'")
        eq("x", "R M' L'")
        eq("y", "U E' D'")
        eq("z", "F S B'")
    }

    @Test
    fun sliceIdentities() {
        eq("M", "L' R x'")
        eq("E", "D' U y'")
        eq("S", "F' B z")
    }

    @Test
    fun zbllAlgPreservesEo() {
        val alg = "F' r U R' U' L' U l"
        val c = Notation.applyWithRotationUndo(FaceletCube.solved(), alg).toCubie()
        println("eo=" + c.eo.joinToString())
        println("cp=" + c.cp.joinToString() + " co=" + c.co.joinToString())
        println("ep=" + c.ep.joinToString())
        assertTrue(c.eo.all { it == 0 })
    }
}
