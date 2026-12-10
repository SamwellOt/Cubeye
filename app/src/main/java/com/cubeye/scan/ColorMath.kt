package com.cubeye.scan

import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

data class Lab(val l: Double, val a: Double, val b: Double) {
    fun distance(o: Lab): Double {
        val dl = l - o.l
        val da = a - o.a
        val db = b - o.b
        return sqrt(dl * dl + da * da + db * db)
    }

    /** Distance in the a,b (chromaticity) plane, ignoring exposure. */
    fun hueDistance(o: Lab): Double = hypot(a - o.a, b - o.b)

    fun mix(o: Lab, w: Double = 0.5): Lab = Lab(
        l * (1 - w) + o.l * w,
        a * (1 - w) + o.a * w,
        b * (1 - w) + o.b * w,
    )
}

object ColorMath {
    fun rgbToLab(r: Int, g: Int, b: Int): Lab {
        var rr = r / 255.0
        var gg = g / 255.0
        var bb = b / 255.0
        rr = if (rr > 0.04045) ((rr + 0.055) / 1.055).pow(2.4) else rr / 12.92
        gg = if (gg > 0.04045) ((gg + 0.055) / 1.055).pow(2.4) else gg / 12.92
        bb = if (bb > 0.04045) ((bb + 0.055) / 1.055).pow(2.4) else bb / 12.92

        val x = (rr * 0.4124 + gg * 0.3576 + bb * 0.1805) / 0.95047
        val y = (rr * 0.2126 + gg * 0.7152 + bb * 0.0722) / 1.00000
        val z = (rr * 0.0193 + gg * 0.1192 + bb * 0.9505) / 1.08883

        fun f(t: Double): Double =
            if (t > 0.008856) cbrt(t) else (7.787 * t + 16.0 / 116.0)

        val fx = f(x)
        val fy = f(y)
        val fz = f(z)
        return Lab(
            l = 116.0 * fy - 16.0,
            a = 500.0 * (fx - fy),
            b = 200.0 * (fy - fz),
        )
    }

    /** A very small, dependency-free Hungarian algorithm (min-cost assignment). */
    fun hungarian(cost: Array<DoubleArray>): IntArray {
        val n = cost.size
        val u = DoubleArray(n + 1)
        val v = DoubleArray(n + 1)
        val p = IntArray(n + 1)
        val way = IntArray(n + 1)
        for (i in 1..n) {
            p[0] = i
            var j0 = 0
            val minv = DoubleArray(n + 1) { Double.MAX_VALUE }
            val used = BooleanArray(n + 1)
            do {
                used[j0] = true
                val i0 = p[j0]
                var delta = Double.MAX_VALUE
                var j1 = 0
                for (j in 1..n) {
                    if (!used[j]) {
                        val cur = cost[i0 - 1][j - 1] - u[i0] - v[j]
                        if (cur < minv[j]) {
                            minv[j] = cur
                            way[j] = j0
                        }
                        if (minv[j] < delta) {
                            delta = minv[j]
                            j1 = j
                        }
                    }
                }
                for (j in 0..n) {
                    if (used[j]) {
                        u[p[j]] += delta
                        v[j] -= delta
                    } else {
                        minv[j] -= delta
                    }
                }
                j0 = j1
            } while (p[j0] != 0)
            do {
                val j1 = way[j0]
                p[j0] = p[j1]
                j0 = j1
            } while (j0 != 0)
        }
        val ans = IntArray(n)
        for (j in 1..n) if (p[j] != 0) ans[p[j] - 1] = j - 1
        return ans
    }

    fun labToRgb(lab: Lab): Triple<Int, Int, Int> {
        val fy = (lab.l + 16.0) / 116.0
        val fx = fy + lab.a / 500.0
        val fz = fy - lab.b / 200.0

        fun inv(t: Double): Double {
            val t3 = t * t * t
            return if (t3 > 0.008856) t3 else (t - 16.0 / 116.0) / 7.787
        }

        val x = inv(fx) * 0.95047
        val y = inv(fy) * 1.00000
        val z = inv(fz) * 1.08883

        var r = x * 3.2406 + y * -1.5372 + z * -0.4986
        var g = x * -0.9689 + y * 1.8758 + z * 0.0415
        var b = x * 0.0557 + y * -0.2040 + z * 1.0570

        fun gamma(v: Double): Int {
            val c = if (v > 0.0031308) 1.055 * v.pow(1.0 / 2.4) - 0.055 else 12.92 * v
            return (c * 255.0).toInt().coerceIn(0, 255)
        }
        return Triple(gamma(r), gamma(g), gamma(b))
    }

    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val s = values.sorted()
        return s[s.size / 2]
    }

    fun robustAverage(points: List<Lab>): Lab {
        if (points.isEmpty()) return Lab(0.0, 0.0, 0.0)
        val l = median(points.map { it.l })
        val a = median(points.map { it.a })
        val b = median(points.map { it.b })
        val filtered = points.filter { abs(it.l - l) < 25 && abs(it.a - a) < 35 && abs(it.b - b) < 35 }
        val use = if (filtered.isEmpty()) points else filtered
        return Lab(use.map { it.l }.average(), use.map { it.a }.average(), use.map { it.b }.average())
    }
}
