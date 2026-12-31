package com.cubeye.cube

import java.util.concurrent.ConcurrentHashMap

/**
 * Face order and sticker layout follow the standard Singmaster net:
 *
 *        U
 *      L F R B
 *        D
 *
 * Every face is stored row-major as seen when looking directly at that face.
 * The 54-sticker array is U(0..8), R(9..17), F(18..26), D(27..35), L(36..44), B(45..53).
 */
enum class Face(val index: Int, val letter: Char, val defaultColorName: String) {
    U(0, 'U', "branco"),
    R(1, 'R', "vermelho"),
    F(2, 'F', "verde"),
    D(3, 'D', "amarelo"),
    L(4, 'L', "laranja"),
    B(5, 'B', "azul");

    val opposite: Face
        get() = when (this) {
            U -> D; D -> U
            R -> L; L -> R
            F -> B; B -> F
        }

    companion object {
        fun fromLetter(c: Char): Face? = entries.firstOrNull { it.letter == c.uppercaseChar() }
        fun fromIndex(i: Int): Face = entries.first { it.index == i }
    }
}

/** Integer 3D vector used by the sticker model. */
data class Vec3(val x: Int, val y: Int, val z: Int) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun times(k: Int) = Vec3(x * k, y * k, z * k)

    /** Rotate by [quarterTurns] * 90 degrees around the given axis (0=x, 1=y, 2=z). */
    fun rotate(axis: Int, quarterTurns: Int): Vec3 {
        var v = this
        repeat(((quarterTurns % 4) + 4) % 4) {
            v = when (axis) {
                0 -> Vec3(v.x, -v.z, v.y)   // +90 about +x: y->z, z->-y? see note below
                1 -> Vec3(v.z, v.y, -v.x)   // +90 about +y: z->x, x->-z
                else -> Vec3(-v.y, v.x, v.z) // +90 about +z: x->y, y->-x
            }
        }
        return v
    }
}

/**
 * A single sticker on the surface of the cube. [position] has one coordinate at +-1
 * (the face plane) and the other two in -1..1. [normal] points outwards.
 */
data class Sticker(
    val face: Face,
    val row: Int,
    val col: Int,
    val position: Vec3,
    val normal: Vec3,
)

/** A turn of one or more layers around an axis. */
data class LayerTurn(
    val axis: Int,
    val layers: Set<Int>,
    /** Quarter turns; positive means mathematically positive around the axis. */
    val quarterTurns: Int,
    val label: String,
    /** Notation power: 1 = clockwise, 2 = double, 3 = counter-clockwise. */
    val amount: Int = 1,
) {
    fun inverse(): LayerTurn = copy(
        quarterTurns = ((4 - quarterTurns % 4) % 4),
        label = label + "'",
        amount = if (amount == 2) 2 else 4 - amount,
    )
}

object CubeGeometry {
    private val centers = mapOf(
        Face.U.index to Vec3(0, 1, 0),
        Face.D.index to Vec3(0, -1, 0),
        Face.F.index to Vec3(0, 0, 1),
        Face.B.index to Vec3(0, 0, -1),
        Face.R.index to Vec3(1, 0, 0),
        Face.L.index to Vec3(-1, 0, 0),
    )

    // Local "right" and "down" directions for each face, chosen so that the net
    // matches the standard facelet ordering used by Kociemba's solver.
    private val bases = mapOf(
        Face.U.index to (Vec3(1, 0, 0) to Vec3(0, 0, 1)),
        Face.D.index to (Vec3(1, 0, 0) to Vec3(0, 0, -1)),
        Face.F.index to (Vec3(1, 0, 0) to Vec3(0, -1, 0)),
        Face.B.index to (Vec3(-1, 0, 0) to Vec3(0, -1, 0)),
        Face.R.index to (Vec3(0, 0, -1) to Vec3(0, -1, 0)),
        Face.L.index to (Vec3(0, 0, 1) to Vec3(0, -1, 0)),
    )

    val stickers: List<Sticker> = buildList {
        for (face in Face.entries) {
            val (right, down) = bases.getValue(face.index)
            val normal = centers.getValue(face.index)
            for (row in 0..2) {
                for (col in 0..2) {
                    val pos = normal + right * (col - 1) + down * (row - 1)
                    add(Sticker(face, row, col, pos, normal))
                }
            }
        }
    }

    /** Key -> sticker index lookup for the solved geometry. */
    val bySurface: Map<Pair<Vec3, Vec3>, Int> =
        stickers.withIndex().associate { (i, s) -> (s.position to s.normal) to i }

    // Shared by every background coroutine (solver, coach, thumbnails).
    private val permutationCache = ConcurrentHashMap<String, IntArray>()

    /** Sticker index for a face/row/col. */
    fun index(face: Face, row: Int, col: Int): Int = face.index * 9 + row * 3 + col

    /**
     * Permutation for [turn]: `perm[from] = to`. Applied to a sticker array as
     * `new[perm[i]] = old[i]`.
     */
    fun permutation(turn: LayerTurn): IntArray {
        val q = ((turn.quarterTurns % 4) + 4) % 4
        val key = "${turn.axis}|${turn.layers.sorted()}|$q"
        permutationCache[key]?.let { return it }
        val perm = IntArray(54) { it }
        for (i in 0 until 54) {
            val s = stickers[i]
            if (s.position.component(turn.axis) !in turn.layers) continue
            val newPos = s.position.rotate(turn.axis, q)
            val newNormal = s.normal.rotate(turn.axis, q)
            val target = bySurface[newPos to newNormal]
                ?: error("Bad sticker geometry for turn ${turn.label}")
            perm[i] = target
        }
        permutationCache[key] = perm
        return perm
    }

    private fun Vec3.component(axis: Int): Int = when (axis) {
        0 -> x
        1 -> y
        else -> z
    }

    fun solvedStickers(): IntArray = IntArray(54) { it / 9 }
}

/**
 * A cube represented by the colour (face index) of each of the 54 stickers.
 * This is the canonical representation used by the UI, scanner and Kociemba bridge.
 */
class FaceletCube private constructor(val stickers: IntArray) {

    init {
        require(stickers.size == 54) { "A cube has 54 stickers" }
    }

    fun copy(): FaceletCube = FaceletCube(stickers.copyOf())

    fun isSolved(): Boolean = (0 until 54).all { stickers[it] == it / 9 }

    fun faceColor(face: Face): Int = stickers[face.index * 9 + 4]

    fun sticker(face: Face, row: Int, col: Int): Int =
        stickers[CubeGeometry.index(face, row, col)]

    fun apply(turn: LayerTurn): FaceletCube {
        val perm = CubeGeometry.permutation(turn)
        val out = IntArray(54)
        for (i in 0 until 54) out[perm[i]] = stickers[i]
        return FaceletCube(out)
    }

    fun apply(moves: List<LayerTurn>): FaceletCube {
        var c = this
        for (m in moves) c = c.apply(m)
        return c
    }

    fun apply(alg: String): FaceletCube = apply(Notation.parse(alg))

    /** Standard Kociemba facelet string in U R F D L B order. */
    fun toFaceletString(): String {
        val sb = StringBuilder(54)
        for (s in stickers) sb.append(Face.fromIndex(s).letter)
        return sb.toString()
    }

    /**
     * Piece-level view. Pieces are always read relative to the centres, so a cube
     * left turned over by a slice, wide or x/y/z move is brought home first.
     */
    fun toCubie(): CubieCube = CubieCube.fromFacelets(Notation.homeCentres(this).stickers)

    fun centresHome(): Boolean = (0..5).all { stickers[it * 9 + 4] == it }

    /**
     * Robust validation used by the scanner: checks colours and centres first, then
     * converts to cubies. Impossible piece combinations are reported as errors
     * instead of throwing.
     */
    fun validate(): CubeValidation {
        val errors = mutableListOf<String>()
        val counts = IntArray(6)
        for (x in stickers) {
            if (x !in 0..5) {
                errors += "Cor inválida: $x"
            } else counts[x]++
        }
        if (counts.any { it != 9 }) {
            errors += "Cada cor precisa aparecer 9 vezes (encontrado: ${counts.joinToString()})"
        }
        for (face in 0..5) {
            if (stickers[face * 9 + 4] != face) {
                errors += "Centro da face ${Face.fromIndex(face).letter} inválido"
            }
        }
        if (errors.isNotEmpty()) return CubeValidation(false, errors)
        val cubie = try {
            toCubie()
        } catch (e: Exception) {
            return CubeValidation(false, listOf("Peças impossíveis: ${e.message}"))
        }
        val v = cubie.validate()
        return if (v.ok) v else CubeValidation(false, v.errors)
    }

    override fun equals(other: Any?): Boolean =
        other is FaceletCube && stickers.contentEquals(other.stickers)

    override fun hashCode(): Int = stickers.contentHashCode()

    override fun toString(): String = toFaceletString()

    companion object {
        fun solved(): FaceletCube = FaceletCube(CubeGeometry.solvedStickers())

        fun fromFaceletString(s: String): FaceletCube {
            require(s.length == 54) { "Facelet string must have 54 characters, got ${s.length}" }
            val arr = IntArray(54)
            for (i in 0 until 54) {
                val f = Face.fromLetter(s[i]) ?: error("Invalid facelet letter '${s[i]}'")
                arr[i] = f.index
            }
            return FaceletCube(arr)
        }

        fun fromCubie(c: CubieCube): FaceletCube = FaceletCube(c.toFacelets())

        /** For the scanner: build directly from 6 faces of 9 colours. */
        fun fromFaces(faces: IntArray): FaceletCube {
            require(faces.size == 54)
            return FaceletCube(faces.copyOf())
        }
    }
}
