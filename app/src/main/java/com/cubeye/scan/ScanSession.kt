package com.cubeye.scan

import android.graphics.Bitmap
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube

data class ScanBuildResult(
    val cube: FaceletCube?,
    val errors: List<String>,
    val quality: Double,
)

/**
 * Collects the 9 LAB samples of each of the six faces and reconstructs the cube.
 *
 * The important trick is that colours are never classified one face at a time.
 * All 54 stickers are clustered together in CIELAB, with the six face centres as
 * seeds, and the assignment is solved globally with a capacity of nine stickers
 * per colour (Hungarian algorithm). This is robust to lighting, white balance
 * and non-standard cube colour schemes.
 */
class ScanSession {
    val faces = ArrayList<Array<Lab>>(6)

    val capturedCount: Int get() = faces.size

    fun addFace(samples: Array<Lab>) {
        require(samples.size == 9)
        if (faces.size < 6) faces.add(samples)
    }

    fun removeLast() {
        if (faces.isNotEmpty()) faces.removeAt(faces.size - 1)
    }

    fun reset() = faces.clear()

    fun build(): ScanBuildResult {
        if (faces.size != 6) {
            return ScanBuildResult(null, listOf("Escaneie as 6 faces (${faces.size}/6)."), 0.0)
        }
        val samples = ArrayList<Lab>(54)
        for (f in faces) samples.addAll(f)

        val centers = Array(6) { faces[it][4] }

        // k-means with the six face centres as fixed-order seeds.
        val assign = IntArray(54)
        repeat(24) {
            var changed = false
            for (i in 0 until 54) {
                var best = 0
                var bestD = Double.MAX_VALUE
                for (c in 0..5) {
                    val d = samples[i].distance(centers[c])
                    if (d < bestD) { bestD = d; best = c }
                }
                if (assign[i] != best) { assign[i] = best; changed = true }
            }
            val sums = Array(6) { doubleArrayOf(0.0, 0.0, 0.0) }
            val counts = IntArray(6)
            for (i in 0 until 54) {
                val c = assign[i]
                sums[c][0] += samples[i].l
                sums[c][1] += samples[i].a
                sums[c][2] += samples[i].b
                counts[c]++
            }
            for (c in 0..5) {
                if (counts[c] > 0) {
                    centers[c] = Lab(
                        sums[c][0] / counts[c],
                        sums[c][1] / counts[c],
                        sums[c][2] / counts[c],
                    )
                }
            }
            if (!changed) return@repeat
        }

        // Global capacity-9 assignment. Slot j belongs to colour j/9.
        val cost = Array(54) { i ->
            DoubleArray(54) { j ->
                val c = j / 9
                var d = samples[i].distance(centers[c])
                if (i % 9 == 4 && c != i / 9) d += 1_000_000.0
                d
            }
        }
        val assignment = ColorMath.hungarian(cost)
        val colors = IntArray(54) { assignment[it] / 9 }
        val quality = run {
            var total = 0.0
            for (i in 0 until 54) total += samples[i].distance(centers[colors[i]])
            (1.0 - (total / 54.0) / 45.0).coerceIn(0.0, 1.0)
        }
        val cube = FaceletCube.fromFaces(colors)
        val validation = cube.validate()
        val errors = ArrayList<String>()
        // The colours are named by the centres. With two equal centres (the same
        // face captured twice, or dark photos) the naming is arbitrary, and
        // uniform faces would even pass the physical validation.
        for (a in 0..5) {
            for (b in a + 1..5) {
                if (faces[a][4].distance(faces[b][4]) < MIN_CENTRE_DISTANCE) {
                    errors.add(
                        "As faces ${Face.fromIndex(a).letter} e ${Face.fromIndex(b).letter} têm o mesmo " +
                            "centro. Capture cada face uma única vez, com boa luz.",
                    )
                }
            }
        }
        if (!validation.ok) errors.addAll(validation.errors)

        // Extra check: each centre must have ended up in its own face.
        for (f in 0..5) {
            if (colors[f * 9 + 4] != f) {
                errors.add("A face ${Face.fromIndex(f).letter} não foi reconhecida com segurança.")
            }
        }
        val counts = IntArray(6)
        for (x in colors) counts[x]++
        if (counts.any { it != 9 }) {
            errors.add("Distribuição de cores inválida: ${counts.joinToString()}")
        }
        return ScanBuildResult(cube, errors.distinct(), quality)
    }

    private companion object {
        /** Two centres closer than this in CIELAB look like the same colour. */
        const val MIN_CENTRE_DISTANCE = 5.0
    }
}

/**
 * Reconstructs the 3x3 sticker grid of one face from the luminance profile of
 * the central window of a camera frame.
 *
 * The black plastic between the stickers appears as two deep valleys in the
 * column average (and in the row average) of the frame. Those two lines are
 * exactly one cell apart, so the nine cell centres can be extrapolated from
 * them. That adapts to the cube's distance and position, which the fixed crop
 * used by the manual scan cannot do.
 */
object FaceGrid {
    /** Positions of the two internal grid lines, in profile-index units. */
    data class Lines(val first: Double, val second: Double) {
        val cell: Double get() = second - first

        /** Centres of the three sticker columns/rows, in profile-index units. */
        fun centres(): DoubleArray = doubleArrayOf(
            first - cell / 2.0,
            first + cell / 2.0,
            second + cell / 2.0,
        )
    }

    /**
     * Finds the two internal grooves of a face whose four dark grid lines
     * (both internal grooves plus the two face borders) are visible and
     * regularly spaced. Returns null when the frame has no clear 3x3 grid
     * (mid-turn, background, too far, too close, or a partial face).
     */
    fun internalLines(
        profile: DoubleArray,
        expectedCell: Double = -1.0,
        requireOuter: Boolean = true,
    ): Lines? {
        val n = profile.size
        if (n < 18) return null
        // A groove is a few pixels wide; the ±1 average keeps it while killing
        // noise. Flat-bottomed valleys are collapsed to their centre so the
        // extrapolated outer lines stay on the face border.
        val smooth = DoubleArray(n) { i ->
            var sum = 0.0
            var count = 0
            for (k in maxOf(0, i - 1)..minOf(n - 1, i + 1)) {
                sum += profile[k]
                count++
            }
            sum / count
        }
        val mean = smooth.average()
        var variance = 0.0
        for (v in smooth) variance += (v - mean) * (v - mean)
        val sd = kotlin.math.sqrt(variance / n)
        // A real face has bright stickers separated by dark grooves, so the
        // luminance profile must have meaningful contrast. A flat wall, table or
        // a mid-turn frame has almost no variance and must not become a face.
        if (sd < 4.0) return null
        val valleyLimit = mean - 0.45 * sd

        val minima = ArrayList<Int>()
        var i = 1
        while (i < n - 1) {
            val v = smooth[i]
            if (v <= smooth[i - 1] && v <= smooth[i + 1] && v <= valleyLimit) {
                var j = i
                while (j + 1 < n - 1 && kotlin.math.abs(smooth[j + 1] - v) < 1e-9) j++
                minima.add((i + j) / 2)
                i = j + 1
            } else {
                i++
            }
        }
        if (minima.size < if (requireOuter) 4 else 2) return null

        var best: Lines? = null
        var bestScore = 0.0
        for (ai in 0 until minima.size - 1) {
            for (bi in ai + 1 until minima.size) {
                val a = minima[ai]
                val b = minima[bi]
                val cell = (b - a).toDouble()
                val frac = cell / n
                // One cell is roughly a sixth to a third of the window.
                if (frac < 0.10 || frac > 0.40) continue
                // When the guide already tells us roughly how wide one cell is,
                // reject pairs that would mean a very different cube distance.
                if (expectedCell > 0 && (cell < expectedCell * 0.65 || cell > expectedCell * 1.45)) {
                    continue
                }
                // The two internal grooves imply the face borders one cell
                // outwards. When those borders are required they must also be
                // visible as dark lines; otherwise the pair may be a groove plus
                // a cube-edge shadow.
                val outerLeft = a - cell
                val outerRight = b + cell
                if (outerLeft < 0.0 || outerRight > n - 1.0) continue
                if (requireOuter) {
                    val tolerance = cell * 0.15
                    if (!hasLine(minima, outerLeft, tolerance)) continue
                    if (!hasLine(minima, outerRight, tolerance)) continue
                }
                // The guide keeps the face roughly centred.
                if (kotlin.math.abs((a + b) / 2.0 - (n - 1) / 2.0) > 0.20 * n) continue
                val pa = prominence(smooth, a)
                val pb = prominence(smooth, b)
                if (pa < 3.0 || pb < 3.0) continue
                val score = pa + pb
                if (score > bestScore) {
                    bestScore = score
                    best = Lines(a.toDouble(), b.toDouble())
                }
            }
        }
        return best
    }

    private fun hasLine(minima: List<Int>, position: Double, tolerance: Double): Boolean =
        minima.any { kotlin.math.abs(it - position) <= tolerance }

    /** How much darker a valley is than its surroundings. */
    private fun prominence(values: DoubleArray, index: Int): Double {
        val radius = maxOf(3, values.size / 60)
        var sum = 0.0
        var count = 0
        for (k in maxOf(0, index - radius)..minOf(values.size - 1, index + radius)) {
            if (kotlin.math.abs(k - index) <= 1) continue
            sum += values[k]
            count++
        }
        return if (count == 0) 0.0 else sum / count - values[index]
    }
}

/** Read-only view of an image, so the sampling can be tested without Android. */
internal interface PixelSource {
    val width: Int
    val height: Int

    /** Packed 0xAARRGGBB colour of one pixel. */
    fun pixel(x: Int, y: Int): Int
}

private class BitmapPixels(private val bitmap: Bitmap) : PixelSource {
    override val width: Int = bitmap.width
    override val height: Int = bitmap.height
    override fun pixel(x: Int, y: Int): Int = bitmap.getPixel(x, y)
}

/** Samples a 3x3 grid from the centre of a bitmap. */
object FaceSampler {
    /** Fixed-crop sampler used by the manual scan and by gallery photos. */
    fun sample(bitmap: Bitmap): Array<Lab> = sample(BitmapPixels(bitmap))

    internal fun sample(bitmap: PixelSource): Array<Lab> {
        val w = bitmap.width
        val h = bitmap.height
        val side = (minOf(w, h) * 0.62).toInt().coerceAtLeast(30)
        val left = (w - side) / 2.0
        val top = (h - side) / 2.0
        val cell = side / 3.0
        val xs = DoubleArray(3) { left + (it + 0.5) * cell }
        val ys = DoubleArray(3) { top + (it + 0.5) * cell }
        return sampleCells(bitmap, xs, ys, cell * 0.20, cell * 0.20, strict = false)
            ?: Array(9) { Lab(0.0, 0.0, 0.0) }
    }

    /**
     * Finds the face grid before sampling, which is what the video 360° mode
     * needs: the cube moves, tilts and changes distance between frames.
     *
     * The detector requires the full face: both internal grooves plus both outer
     * borders. That is what makes it reject a wall, a table or a mid-turn frame
     * instead of inventing a face out of background noise. If no complete grid is
     * visible the frame is discarded; there is deliberately no centred-crop
     * fallback, because that fallback was what made the 360° mode capture things
     * that were not the cube.
     */
    fun sampleAdaptive(bitmap: Bitmap): Array<Lab>? = sampleAdaptive(BitmapPixels(bitmap))

    internal fun sampleAdaptive(bitmap: PixelSource): Array<Lab>? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 24 || h < 24) return null
        val window = (minOf(w, h) * 0.90).toInt().coerceAtLeast(24)
        val left = (w - window) / 2
        val top = (h - window) / 2
        val ySteps = 48
        val step = window.toDouble() / ySteps

        // Luminance of every column/row of the window. Grooves are dark bands
        // that span the whole face, so they survive the averaging.
        val column = DoubleArray(window)
        val row = DoubleArray(window)
        for (i in 0 until window) {
            var sx = 0.0
            var sy = 0.0
            for (j in 0 until ySteps) {
                val offset = (j + 0.5) * step
                sx += luminance(bitmap, left + i.toDouble(), top + offset)
                sy += luminance(bitmap, left + offset, top + i.toDouble())
            }
            column[i] = sx / ySteps
            row[i] = sy / ySteps
        }

        // The guide square is 62% of the short side; inside the 90% window one
        // cell is about 0.2296 of the window. The prior rejects line pairs that
        // would mean a cube much closer/farther than the guide.
        val expectedCell = window * (0.62 / 0.90) / 3.0
        val xLines = FaceGrid.internalLines(column, expectedCell, requireOuter = true) ?: return null
        val yLines = FaceGrid.internalLines(row, expectedCell, requireOuter = true) ?: return null
        val xc = xLines.centres()
        val yc = yLines.centres()
        val xs = DoubleArray(3) { left + xc[it] }
        val ys = DoubleArray(3) { top + yc[it] }
        return sampleCells(
            bitmap,
            xs,
            ys,
            xLines.cell * 0.24,
            yLines.cell * 0.24,
            strict = true,
        )
    }

    /**
     * Averages a patch at every cell centre. With [strict] the patch must be
     * dominated by one sticker colour; that rejects cells straddling the edge
     * between two faces.
     */
    private fun sampleCells(
        bitmap: PixelSource,
        xs: DoubleArray,
        ys: DoubleArray,
        radiusX: Double,
        radiusY: Double,
        strict: Boolean,
    ): Array<Lab>? {
        val w = bitmap.width
        val h = bitmap.height
        val rx = radiusX.toInt().coerceIn(2, maxOf(2, w / 4))
        val ry = radiusY.toInt().coerceIn(2, maxOf(2, h / 4))
        val stepX = (rx / 5).coerceAtLeast(1)
        val stepY = (ry / 5).coerceAtLeast(1)
        val out = Array(9) { Lab(0.0, 0.0, 0.0) }
        for (r in 0..2) {
            for (c in 0..2) {
                val cx = xs[c]
                val cy = ys[r]
                val points = ArrayList<Lab>(64)
                val shadows = ArrayList<Lab>()
                val highlights = ArrayList<Lab>()
                var dy = -ry
                while (dy <= ry) {
                    var dx = -rx
                    while (dx <= rx) {
                        val x = (cx + dx).toInt().coerceIn(0, w - 1)
                        val y = (cy + dy).toInt().coerceIn(0, h - 1)
                        val p = bitmap.pixel(x, y)
                        val rr = (p shr 16) and 0xFF
                        val gg = (p shr 8) and 0xFF
                        val bb = p and 0xFF
                        // Ignore near-black shadows/grooves and blown highlights.
                        val lab = ColorMath.rgbToLab(rr, gg, bb)
                        when {
                            rr + gg + bb < 45 -> shadows.add(lab)
                            rr + gg + bb > 735 -> highlights.add(lab)
                            else -> points.add(lab)
                        }
                        dx += stepX
                    }
                    dy += stepY
                }
                // A well-lit white sticker is above the highlight limit in every
                // pixel; it is a white cell, not a glare spot to skip.
                if (points.size < 8) points.addAll(highlights)
                if (points.size < 8) {
                    if (strict) return null
                    // The fixed crop keeps the other eight cells and reports
                    // this one as dark, instead of losing the whole face.
                    points.addAll(shadows)
                }
                val colour = ColorMath.robustAverage(points)
                if (strict) {
                    // 16 is below half the red/orange distance, so a patch that
                    // straddles the boundary between two similar stickers is
                    // rejected instead of producing a colour in between.
                    val inliers = points.count { it.distance(colour) <= 16.0 }
                    if (inliers.toDouble() / points.size < 0.55) return null
                }
                out[r * 3 + c] = colour
            }
        }
        return out
    }

    private fun luminance(bitmap: PixelSource, x: Double, y: Double): Double {
        val px = x.toInt().coerceIn(0, bitmap.width - 1)
        val py = y.toInt().coerceIn(0, bitmap.height - 1)
        val p = bitmap.pixel(px, py)
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        return 0.299 * r + 0.587 * g + 0.114 * b
    }
}
