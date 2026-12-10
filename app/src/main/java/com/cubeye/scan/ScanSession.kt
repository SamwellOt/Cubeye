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
}

/** Samples a 3x3 grid from the centre of a bitmap. */
object FaceSampler {
    fun sample(bitmap: Bitmap): Array<Lab> {
        val w = bitmap.width
        val h = bitmap.height
        val side = (minOf(w, h) * 0.62).toInt().coerceAtLeast(30)
        val left = (w - side) / 2
        val top = (h - side) / 2
        val cell = side / 3.0
        val out = Array(9) { Lab(0.0, 0.0, 0.0) }
        for (r in 0..2) {
            for (c in 0..2) {
                val cx = left + (c + 0.5) * cell
                val cy = top + (r + 0.5) * cell
                val radius = (cell * 0.20).toInt().coerceAtLeast(2)
                val points = ArrayList<Lab>(radius * radius * 4)
                for (dy in -radius..radius) {
                    for (dx in -radius..radius) {
                        val x = (cx + dx).toInt().coerceIn(0, w - 1)
                        val y = (cy + dy).toInt().coerceIn(0, h - 1)
                        val p = bitmap.getPixel(x, y)
                        val rr = (p shr 16) and 0xFF
                        val gg = (p shr 8) and 0xFF
                        val bb = p and 0xFF
                        // Ignore near-black shadows and blown-out highlights.
                        if (rr + gg + bb < 45 || rr + gg + bb > 735) continue
                        points.add(ColorMath.rgbToLab(rr, gg, bb))
                    }
                }
                out[r * 3 + c] = ColorMath.robustAverage(points)
            }
        }
        return out
    }
}
