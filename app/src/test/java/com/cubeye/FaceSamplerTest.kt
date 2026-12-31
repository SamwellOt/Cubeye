package com.cubeye

import com.cubeye.scan.ColorMath
import com.cubeye.scan.FaceSampler
import com.cubeye.scan.Lab
import com.cubeye.scan.PixelSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.floor

/** Runs the sampler over a drawn face, without Android bitmaps. */
class FaceSamplerTest {

    private val white = 0xF4F7FB // the app's own canonical white
    private val red = 0xC42D32
    private val green = 0x28A055
    private val yellow = 0xF0D02D
    private val blue = 0x2D55B9

    /** A face that fills the 62% guide, with dark plastic between the stickers. */
    private class FaceImage(
        override val width: Int,
        override val height: Int,
        private val stickers: List<Int>,
    ) : PixelSource {
        private val side = minOf(width, height) * 0.62

        override fun pixel(x: Int, y: Int): Int {
            val fx = (x - (width - side) / 2) / side * 3
            val fy = (y - (height - side) / 2) / side * 3
            if (fx < -0.06 || fy < -0.06 || fx > 3.06 || fy > 3.06) return 0x808080
            val c = floor(fx).toInt()
            val r = floor(fy).toInt()
            val inside = c in 0..2 && r in 0..2 && fx - c in 0.06..0.94 && fy - r in 0.06..0.94
            return if (inside) stickers[r * 3 + c] else 0x0A0A0A
        }
    }

    private fun lab(rgb: Int): Lab =
        ColorMath.rgbToLab((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)

    private fun assertFace(expected: List<Int>, actual: Array<Lab>?) {
        assertNotNull(actual)
        for (i in 0..8) assertEquals("célula $i", 0.0, lab(expected[i]).distance(actual!![i]), 0.01)
    }

    @Test
    fun brightWhiteStickersAreReadAsWhite() {
        val stickers = listOf(white, red, green, yellow, white, blue, red, white, green)
        for ((w, h) in listOf(480 to 343, 480 to 640, 100 to 300, 300 to 100)) {
            val image = FaceImage(w, h, stickers)
            assertFace(stickers, FaceSampler.sample(image))
            assertFace(stickers, FaceSampler.sampleAdaptive(image))
        }
    }

    @Test
    fun oneBlackCellDoesNotEraseTheOtherEight() {
        val stickers = listOf(0x020202, red, green, yellow, red, blue, red, yellow, green)
        val image = FaceImage(480, 640, stickers)
        assertFace(stickers, FaceSampler.sample(image))
        // The video mode still discards a frame with an unreadable cell.
        assertNull(FaceSampler.sampleAdaptive(image))
    }
}
