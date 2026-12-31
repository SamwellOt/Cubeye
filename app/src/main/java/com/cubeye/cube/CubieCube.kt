package com.cubeye.cube

/**
 * Cubie-level cube. The piece order is the one used by Herbert Kociemba's
 * two-phase algorithm, which makes the bridge to the solver trivial.
 *
 * Corners: URF UFL ULB UBR DFR DLF DBL DBR
 * Edges:   UR UF UL UB DR DF DL DB FR FL BL BR
 */
class CubieCube(
    val cp: IntArray,
    val co: IntArray,
    val ep: IntArray,
    val eo: IntArray,
) {
    init {
        require(cp.size == 8 && co.size == 8)
        require(ep.size == 12 && eo.size == 12)
    }

    fun copy(): CubieCube = CubieCube(cp.copyOf(), co.copyOf(), ep.copyOf(), eo.copyOf())

    fun apply(move: CubieMove): CubieCube {
        val ncp = IntArray(8)
        val nco = IntArray(8)
        val nep = IntArray(12)
        val neo = IntArray(12)
        for (i in 0..7) {
            ncp[i] = cp[move.cp[i]]
            nco[i] = (co[move.cp[i]] + move.co[i]) % 3
        }
        for (i in 0..11) {
            nep[i] = ep[move.ep[i]]
            neo[i] = (eo[move.ep[i]] + move.eo[i]) % 2
        }
        return CubieCube(ncp, nco, nep, neo)
    }

    fun apply(moves: List<CubieMove>): CubieCube {
        var c = this
        for (m in moves) c = c.apply(m)
        return c
    }

    fun isSolved(): Boolean =
        (0..7).all { cp[it] == it && co[it] == 0 } &&
            (0..11).all { ep[it] == it && eo[it] == 0 }

    /** True when every face is monochromatic (a solved cube up to a whole-cube rotation). */
    fun isSolvedUpToRotation(): Boolean {
        val f = toFacelets()
        for (face in 0..5) {
            val c = f[face * 9 + 4]
            for (k in 0..8) if (f[face * 9 + k] != c) return false
        }
        return true
    }

    fun toFacelets(): IntArray {
        val s = IntArray(54)
        for (face in 0..5) s[face * 9 + 4] = face
        for (i in 0..7) {
            val p = cp[i]
            val o = co[i]
            for (k in 0..2) {
                s[CORNER_FACELET[i][(k + o) % 3]] = CORNER_COLOR[p][k]
            }
        }
        for (i in 0..11) {
            val p = ep[i]
            val o = eo[i]
            for (k in 0..1) {
                s[EDGE_FACELET[i][(k + o) % 2]] = EDGE_COLOR[p][k]
            }
        }
        return s
    }

    /**
     * All the checks a physical cube must satisfy: every piece appears exactly once,
     * corner twists sum to 0 mod 3, edge flips sum to 0 mod 2, and permutation
     * parities match. Also verifies that each colour appears exactly nine times.
     */
    fun validate(): CubeValidation {
        val errors = mutableListOf<String>()

        if (!isPermutation(cp, 8)) errors += "Cantos repetidos ou inválidos"
        if (!isPermutation(ep, 12)) errors += "Meios repetidos ou inválidos"
        if (co.any { it !in 0..2 }) errors += "Orientação de canto inválida"
        if (eo.any { it !in 0..1 }) errors += "Orientação de meio inválida"
        if (co.sum() % 3 != 0) errors += "Soma de torções de cantos ≠ 0 (canto torcido)"
        if (eo.sum() % 2 != 0) errors += "Soma de flips de meios ≠ 1 par (meio invertido)"
        if (isPermutation(cp, 8) && isPermutation(ep, 12) && parity(cp) != parity(ep)) {
            errors += "Paridade ímpar (duas peças trocadas)"
        }

        val f = toFacelets()
        val counts = IntArray(6)
        for (x in f) counts[x]++
        if (counts.any { it != 9 }) {
            errors += "Cada cor precisa aparecer 9 vezes (encontrado: ${counts.joinToString()})"
        }
        for (face in 0..5) {
            if (f[face * 9 + 4] != face) errors += "Centro da face ${Face.fromIndex(face).letter} inválido"
        }
        return CubeValidation(errors.isEmpty(), errors)
    }

    override fun toString(): String =
        "cp=${cp.joinToString()} co=${co.joinToString()} ep=${ep.joinToString()} eo=${eo.joinToString()}"

    companion object {
        val SOLVED = CubieCube(
            cp = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7),
            co = IntArray(8),
            ep = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
            eo = IntArray(12),
        )

        // 0-based facelet indices for each corner position.
        val CORNER_FACELET: Array<IntArray> = arrayOf(
            intArrayOf(8, 9, 20),    // URF: U8 R0 F2
            intArrayOf(6, 18, 38),   // UFL: U6 F0 L2
            intArrayOf(0, 36, 47),   // ULB: U0 L0 B2
            intArrayOf(2, 45, 11),   // UBR: U2 B0 R2
            intArrayOf(29, 26, 15),  // DFR: D2 F8 R6
            intArrayOf(27, 44, 24),  // DLF: D0 L8 F6
            intArrayOf(33, 53, 42),  // DBL: D6 B8 L6
            intArrayOf(35, 17, 51),  // DBR: D8 R8 B6
        )

        val EDGE_FACELET: Array<IntArray> = arrayOf(
            intArrayOf(5, 10),   // UR
            intArrayOf(7, 19),   // UF
            intArrayOf(3, 37),   // UL
            intArrayOf(1, 46),   // UB
            intArrayOf(32, 16),  // DR
            intArrayOf(28, 25),  // DF
            intArrayOf(30, 43),  // DL
            intArrayOf(34, 52),  // DB
            intArrayOf(23, 12),  // FR
            intArrayOf(21, 41),  // FL
            intArrayOf(50, 39),  // BL
            intArrayOf(48, 14),  // BR
        )

        // Colour triples in the same order as the corner facelets above.
        val CORNER_COLOR: Array<IntArray> = arrayOf(
            intArrayOf(Face.U.index, Face.R.index, Face.F.index),
            intArrayOf(Face.U.index, Face.F.index, Face.L.index),
            intArrayOf(Face.U.index, Face.L.index, Face.B.index),
            intArrayOf(Face.U.index, Face.B.index, Face.R.index),
            intArrayOf(Face.D.index, Face.F.index, Face.R.index),
            intArrayOf(Face.D.index, Face.L.index, Face.F.index),
            intArrayOf(Face.D.index, Face.B.index, Face.L.index),
            intArrayOf(Face.D.index, Face.R.index, Face.B.index),
        )

        val EDGE_COLOR: Array<IntArray> = arrayOf(
            intArrayOf(Face.U.index, Face.R.index),
            intArrayOf(Face.U.index, Face.F.index),
            intArrayOf(Face.U.index, Face.L.index),
            intArrayOf(Face.U.index, Face.B.index),
            intArrayOf(Face.D.index, Face.R.index),
            intArrayOf(Face.D.index, Face.F.index),
            intArrayOf(Face.D.index, Face.L.index),
            intArrayOf(Face.D.index, Face.B.index),
            intArrayOf(Face.F.index, Face.R.index),
            intArrayOf(Face.F.index, Face.L.index),
            intArrayOf(Face.B.index, Face.L.index),
            intArrayOf(Face.B.index, Face.R.index),
        )

        private val cornerLookup: Map<String, Int> = CORNER_COLOR.mapIndexed { i, c ->
            c.sorted().joinToString(",") to i
        }.toMap()

        private val edgeLookup: Map<String, Int> = EDGE_COLOR.mapIndexed { i, c ->
            c.sorted().joinToString(",") to i
        }.toMap()

        fun fromFacelets(s: IntArray): CubieCube {
            require(s.size == 54)
            val cp = IntArray(8)
            val co = IntArray(8)
            val ep = IntArray(12)
            val eo = IntArray(12)

            for (i in 0..7) {
                val a = s[CORNER_FACELET[i][0]]
                val b = s[CORNER_FACELET[i][1]]
                val c = s[CORNER_FACELET[i][2]]
                val key = listOf(a, b, c).sorted().joinToString(",")
                val p = cornerLookup[key] ?: error("Canto impossível na posição $i: $key")
                cp[i] = p
                // Orientation is the index of the U/D colour in this position's triple.
                co[i] = when {
                    a == Face.U.index || a == Face.D.index -> 0
                    b == Face.U.index || b == Face.D.index -> 1
                    else -> 2
                }
                // Same three colours in the opposite cyclic order: a mirrored corner
                // that no real cube has (two stickers of one corner were misread).
                if (s[CORNER_FACELET[i][(1 + co[i]) % 3]] != CORNER_COLOR[p][1]) {
                    error("Canto espelhado na posição $i: $key")
                }
            }

            for (i in 0..11) {
                val a = s[EDGE_FACELET[i][0]]
                val b = s[EDGE_FACELET[i][1]]
                val key = listOf(a, b).sorted().joinToString(",")
                val p = edgeLookup[key] ?: error("Meio impossível na posição $i: $key")
                ep[i] = p
                eo[i] = if (a == EDGE_COLOR[p][0]) 0 else 1
            }       

            return CubieCube(cp, co, ep, eo)
        }
    }
}

data class CubeValidation(val ok: Boolean, val errors: List<String>)

data class CubieMove(
    val cp: IntArray,
    val co: IntArray,
    val ep: IntArray,
    val eo: IntArray,
)

/** The effect of the state itself, usable as a (compound) move. */
fun CubieCube.asMove(): CubieMove = CubieMove(cp, co, ep, eo)

/** 18 half-turn-metric face moves, derived from the geometric sticker model. */
object Moves {
    val baseAlgs: List<String> = buildList {
        for (f in listOf('U', 'R', 'F', 'D', 'L', 'B')) {
            add("$f"); add("${f}2"); add("$f'")
        }
    }

    val base: List<CubieMove> by lazy {
        baseAlgs.map { alg ->
            val cube = FaceletCube.solved().apply(alg)
            cube.toCubie().let { CubieMove(it.cp, it.co, it.ep, it.eo) }
        }
    }

    fun moveIndex(face: Char, amount: Int): Int {
        val fi = when (face.uppercaseChar()) {
            'U' -> 0; 'R' -> 1; 'F' -> 2; 'D' -> 3; 'L' -> 4; 'B' -> 5
            else -> error("Not a face: $face")
        }
        // amount 1, 2, 3 -> index fi*3 + (amount-1)
        return fi * 3 + (amount - 1)
    }

    fun inverseIndex(i: Int): Int {
        val face = i / 3
        val power = i % 3 + 1
        val inv = (4 - power) % 4
        return face * 3 + (inv - 1)
    }
}

internal fun isPermutation(a: IntArray, n: Int): Boolean {
    if (a.size != n) return false
    val seen = BooleanArray(n)
    for (x in a) {
        if (x !in 0 until n || seen[x]) return false
        seen[x] = true
    }
    return true
}

internal fun parity(a: IntArray): Int {
    var sum = 0
    for (i in a.size - 1 downTo 1) {
        for (j in i - 1 downTo 0) if (a[j] > a[i]) sum++
    }
    return sum and 1
}
