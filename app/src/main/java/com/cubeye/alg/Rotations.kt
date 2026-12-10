package com.cubeye.alg

import com.cubeye.cube.Mat3

/** The 24 whole-cube orientations, each with a short x/y/z representation. */
object Rotations {
    data class Rotation(val matrix: Mat3, val alg: String, val inverseAlg: String)

    private fun invertRotationAlg(alg: String): String {
        if (alg.isBlank()) return ""
        return alg.trim().split(" ").reversed().joinToString(" ") { t ->
            when {
                t.endsWith("2") -> t
                t.endsWith("'") -> t.dropLast(1)
                else -> "$t'"
            }
        }
    }

    val all: List<Rotation> by lazy {
        val out = ArrayList<Rotation>(24)
        val seen = HashSet<String>()
        val queue = ArrayDeque<Pair<Mat3, String>>()
        queue += Mat3.IDENTITY to ""
        seen += key(Mat3.IDENTITY)
        while (queue.isNotEmpty() && out.size < 24) {
            val (m, alg) = queue.removeFirst()
            out += Rotation(m, alg, invertRotationAlg(alg))
            for ((axis, token) in listOf(0 to "x", 1 to "y", 2 to "z")) {
                val nm = Mat3.rotation(axis, -1) * m
                if (seen.add(key(nm))) queue += nm to (if (alg.isBlank()) token else "$alg $token")
            }
        }
        out
    }

    private fun key(m: Mat3): String = m.m.joinToString(",")
}
