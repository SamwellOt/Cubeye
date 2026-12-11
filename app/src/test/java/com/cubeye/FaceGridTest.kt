package com.cubeye

import com.cubeye.scan.FaceGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FaceGridTest {

    /** A flat profile with dark grooves (a few pixels wide) at [grooves]. */
    private fun profile(n: Int = 120, base: Double = 150.0, vararg grooves: Int): DoubleArray =
        DoubleArray(n) { i ->
            if (grooves.any { kotlin.math.abs(i - it) <= 1 }) 25.0 else base
        }

    /** The four lines of a face whose two internal grooves are at [a] and [b]. */
    private fun face(vararg internal: Int, n: Int = 120, base: Double = 150.0): DoubleArray {
        require(internal.size == 2)
        val cell = internal[1] - internal[0]
        return profile(n, base, internal[0] - cell, internal[0], internal[1], internal[1] + cell)
    }

    @Test
    fun findsTheTwoInternalGroovesAndDerivesTheCellCentres() {
        val lines = FaceGrid.internalLines(face(41, 61))
        assertNotNull(lines)
        assertEquals(41.0, lines!!.first, 1.0)
        assertEquals(61.0, lines.second, 1.0)
        assertEquals(20.0, lines.cell, 1.0)

        val centres = lines.centres()
        assertEquals(lines.first - lines.cell / 2.0, centres[0], 0.001)
        assertEquals(lines.first + lines.cell / 2.0, centres[1], 0.001)
        assertEquals(lines.second + lines.cell / 2.0, centres[2], 0.001)
        assertEquals(centres[1] - centres[0], centres[2] - centres[1], 0.001)
    }

    @Test
    fun rejectsProfilesWithoutACompleteGrid() {
        assertNull(FaceGrid.internalLines(DoubleArray(120) { 140.0 }))
        assertNull(FaceGrid.internalLines(profile(grooves = intArrayOf(61))))
        // Internal grooves without the outer face borders.
        assertNull(FaceGrid.internalLines(profile(grooves = intArrayOf(41, 61))))
        // Four grooves, but no pair implies a face that fits the window.
        assertNull(FaceGrid.internalLines(profile(grooves = intArrayOf(10, 20, 30, 40))))
    }

    @Test
    fun rejectsGridsThatDoNotFitInsideTheWindow() {
        // Predicted left border is outside the profile.
        assertNull(FaceGrid.internalLines(profile(grooves = intArrayOf(15, 35, 55))))
        // Too wide to be one cell (more than 40% of the window).
        assertNull(FaceGrid.internalLines(profile(grooves = intArrayOf(20, 100))))
        // The four lines are regular but the implied face is far off centre.
        assertNull(FaceGrid.internalLines(profile(grooves = intArrayOf(5, 15, 35, 45))))
    }

    @Test
    fun findsInternalGroovesWithoutOuterBordersWhenAGuidePriorIsGiven() {
        // On a real cube the black grooves are visible but the outer face
        // borders often are not. The guide prior supplies the scale.
        val lines = FaceGrid.internalLines(
            profile(grooves = intArrayOf(41, 61)),
            expectedCell = 20.0,
            requireOuter = false,
        )
        assertNotNull(lines)
        assertEquals(41.0, lines!!.first, 1.0)
        assertEquals(61.0, lines.second, 1.0)
    }

    @Test
    fun rejectsAGridWhoseScaleIsFarFromTheGuide() {
        assertNull(
            FaceGrid.internalLines(
                profile(grooves = intArrayOf(20, 100)),
                expectedCell = 20.0,
                requireOuter = false,
            )
        )
    }

    @Test
    fun rejectsFlatOrLowContrastProfiles() {
        // A wall/table with almost no luminance variation must never become a
        // face, even if smoothing creates tiny local minima.
        assertNull(FaceGrid.internalLines(DoubleArray(120) { 140.0 }))
        assertNull(
            FaceGrid.internalLines(
                DoubleArray(120) { 140.0 + if (it % 7 == 0) -3.0 else 1.0 },
                expectedCell = 20.0,
                requireOuter = false,
            )
        )
    }

    @Test
    fun prefersTheStrongestCompleteGrid() {
        // A weak groove far away must not win over the real four-line grid.
        val grid = face(41, 61)
        for (i in 10..11) grid[i] = 120.0
        val lines = FaceGrid.internalLines(grid)
        assertNotNull(lines)
        assertEquals(41.0, lines!!.first, 1.0)
        assertEquals(61.0, lines.second, 1.0)
    }
}
