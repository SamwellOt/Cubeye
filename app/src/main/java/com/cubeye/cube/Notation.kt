package com.cubeye.cube

/** Signed 3x3 integer matrix used to normalise whole-cube rotations. */
data class Mat3(
    val m: IntArray,
) {
    init { require(m.size == 9) }

    operator fun times(o: Mat3): Mat3 {
        val r = IntArray(9)
        for (i in 0..2) for (j in 0..2) {
            var s = 0
            for (k in 0..2) s += m[i * 3 + k] * o.m[k * 3 + j]
            r[i * 3 + j] = s
        }
        return Mat3(r)
    }

    fun apply(v: Vec3): Vec3 = Vec3(
        m[0] * v.x + m[1] * v.y + m[2] * v.z,
        m[3] * v.x + m[4] * v.y + m[5] * v.z,
        m[6] * v.x + m[7] * v.y + m[8] * v.z,
    )

    fun transpose(): Mat3 = Mat3(intArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]))

    companion object {
        val IDENTITY = Mat3(intArrayOf(1, 0, 0, 0, 1, 0, 0, 0, 1))

        fun rotation(axis: Int, quarterTurns: Int): Mat3 {
            var r = IDENTITY
            val step = when (axis) {
                0 -> Mat3(intArrayOf(1, 0, 0, 0, 0, -1, 0, 1, 0))
                1 -> Mat3(intArrayOf(0, 0, 1, 0, 1, 0, -1, 0, 0))
                else -> Mat3(intArrayOf(0, -1, 0, 1, 0, 0, 0, 0, 1))
            }
            repeat(((quarterTurns % 4) + 4) % 4) { r = step * r }
            return r
        }
    }
}

object Notation {
    private val token = Regex("([URFDLBurfdlbMESxyz])(w)?(2['’′]?|['’′])?")

    fun parse(alg: String): List<LayerTurn> {
        val out = ArrayList<LayerTurn>(alg.length / 2 + 1)
        var i = 0
        while (i < alg.length) {
            val c = alg[i]
            if (c.isWhitespace() || c == ',' || c == '(' || c == ')' || c == '[' || c == ']') {
                i++
                continue
            }
            val rest = alg.substring(i)
            val m = token.matchAt(rest, 0) ?: error("Movimento inválido em '${alg.substring(i)}'")
            val letter = m.groupValues[1][0]
            val wide = m.groupValues[2] == "w" || letter.isLowerCase()
            val suffix = m.groupValues[3]
            val amount = when (suffix) {
                "" -> 1
                "'", "’", "′" -> -1
                else -> 2
            }
            out += turnFor(letter, amount, wide)
            i += m.value.length
        }
        return out
    }

    fun turnFor(letter: Char, amount: Int, wide: Boolean = false): LayerTurn {
        val upper = letter.uppercaseChar()
        val notationAmount = when {
            amount < 0 -> 3
            amount == 2 -> 2
            else -> 1
        }
        // Clockwise as seen from outside = -90 around the outward normal for U/R/F,
        // and +90 for D/L/B (whose outward normals point along the negative axis).
        val faceSpec: Triple<Int, Int, Int>? = when (upper) {
            'U' -> Triple(1, 1, -1)
            'D' -> Triple(1, -1, 1)
            'R' -> Triple(0, 1, -1)
            'L' -> Triple(0, -1, 1)
            'F' -> Triple(2, 1, -1)
            'B' -> Triple(2, -1, 1)
            else -> null
        }
        if (faceSpec != null) {
            val (axis, layer, sign) = faceSpec
            val layers = if (wide) setOf(0, layer) else setOf(layer)
            val label = if (wide) letter.lowercaseChar().toString() else upper.toString()
            return LayerTurn(axis, layers, amount * sign, label, notationAmount)
        }
        return when (upper) {
            'M' -> LayerTurn(0, setOf(0), amount * 1, "M", notationAmount)   // follows L (+90 about +x)
            'E' -> LayerTurn(1, setOf(0), amount * 1, "E", notationAmount)   // follows D (+90 about +y)
            'S' -> LayerTurn(2, setOf(0), amount * -1, "S", notationAmount)  // follows F (-90 about +z)
            'X' -> LayerTurn(0, setOf(-1, 0, 1), amount * -1, "x", notationAmount)
            'Y' -> LayerTurn(1, setOf(-1, 0, 1), amount * -1, "y", notationAmount)
            'Z' -> LayerTurn(2, setOf(-1, 0, 1), amount * -1, "z", notationAmount)
            else -> error("Movimento não suportado: $letter")
        }
    }

    /** Applies a whole-cube rotation matrix to the sticker state. */
    fun rotate(cube: FaceletCube, matrix: Mat3): FaceletCube {
        val bySurface = HashMap<Pair<Vec3, Vec3>, Int>(54)
        CubeGeometry.stickers.forEachIndexed { i, s -> bySurface[s.position to s.normal] = i }
        val out = IntArray(54)
        for (i in 0 until 54) {
            val s = CubeGeometry.stickers[i]
            val np = matrix.apply(s.position)
            val nn = matrix.apply(s.normal)
            val j = bySurface[np to nn] ?: error("Rotação inválida")
            out[j] = cube.stickers[i]
        }
        return FaceletCube.fromFaces(out)
    }

    /**
     * Turns the whole cube until its centres are back in place. Returns [cube]
     * unchanged when they already are, or when they are not a rotation of the
     * standard scheme.
     */
    fun homeCentres(cube: FaceletCube): FaceletCube {
        if (cube.centresHome()) return cube
        val (_, matrix) = homingRotation(cube) ?: return cube
        return rotate(cube, matrix)
    }

    /**
     * Rotation that has to follow [alg] so the cube ends up held as it started:
     * undoes its x/y/z tokens and the centres carried by wide and slice moves.
     */
    fun closingRotation(alg: String): String =
        homingRotation(FaceletCube.solved().apply(alg))?.first.orEmpty()

    /** Rotation (tokens and matrix) that takes every centre to its own face. */
    private fun homingRotation(cube: FaceletCube): Pair<String, Mat3>? =
        ROTATIONS.firstOrNull { (_, matrix) ->
            (0..5).all { face ->
                val colour = cube.stickers[face * 9 + 4]
                colour in 0..5 && matrix.apply(centre(face)) == centre(colour)
            }
        }

    private fun centre(face: Int): Vec3 = CubeGeometry.stickers[face * 9 + 4].position

    private val ROTATIONS: List<Pair<String, Mat3>> by lazy {
        val tokens = listOf("", "x", "x2", "x'", "y", "y2", "y'", "z", "z2", "z'")
        val seen = HashSet<List<Int>>()
        val single = tokens.map { listOf(it) }
        val double = tokens.flatMap { a -> tokens.map { b -> listOf(a, b) } }
        (single + double).mapNotNull { seq ->
            val alg = seq.filter { it.isNotEmpty() }.joinToString(" ")
            var m = Mat3.IDENTITY
            for (t in parse(alg)) m = Mat3.rotation(t.axis, t.quarterTurns) * m
            if (seen.add(m.m.toList())) alg to m else null
        }
    }

    /**
     * Applies an algorithm that may contain x/y/z rotations. The net whole-cube
     * rotation is undone at the end, so the returned state is expressed in the
     * original frame — exactly the physical effect of the algorithm.
     */
    fun applyWithRotationUndo(cube: FaceletCube, alg: String): FaceletCube {
        val moves = parse(alg)
        var net = Mat3.IDENTITY
        var c = cube
        for (m in moves) {
            c = c.apply(m)
            if (m.layers.size == 3) {
                // A whole-cube rotation token.
                val axis = m.axis
                val q = m.quarterTurns
                net = Mat3.rotation(axis, q) * net
            }
        }
        return rotate(c, net.transpose())
    }

    /** Formats a list of turns back into standard-ish notation. */
    fun format(moves: List<LayerTurn>): String = moves.joinToString(" ") { m ->
        val suffix = when (m.amount) {
            1 -> ""
            2 -> "2"
            3 -> "'"
            else -> ""
        }
        m.label.trimEnd('\'') + suffix
    }.replace(Regex(" +"), " ").trim()

    /** Inverse of an algorithm, preserving rotations, slices and wide turns. */
    fun invertAlg(alg: String): String = format(parse(alg).reversed().map { it.inverse() })

    /**
     * Returns the state S such that applying [alg] to S solves the cube.
     *
     * This is *not* the same as applying the reverse token sequence when the
     * algorithm contains x/y/z rotations, because a rotation is a change of
     * frame, not a physical move. We therefore derive the physical sticker
     * permutation and invert it directly.
     */
    fun inverseState(solved: FaceletCube, alg: String): FaceletCube {
        val labeled = FaceletCube.fromFaces(IntArray(54) { it })
        val inverse = applyWithRotationUndo(labeled, alg).stickers // inverse[j] = P^-1(j)
        val s = IntArray(54)
        for (j in 0..53) s[inverse[j]] = solved.stickers[j]
        return FaceletCube.fromFaces(s)
    }
}
