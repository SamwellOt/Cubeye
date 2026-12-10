package com.cubeye.method

import com.cubeye.alg.AlgRepository
import com.cubeye.cube.CubieCube
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation

data class F2lSolution(
    val slot: Int,
    val formula: String,
    val moveCount: Int,
)

/**
 * Human-style F2L: try the published F2L algorithms (all of them, for every
 * slot and AUF) on the actual cube and keep the shortest one that solves the
 * target pair without disturbing the cross or already-solved pairs.
 *
 * Brute force here is a feature: it cannot "mis-recognise" a case, and it uses
 * the same algorithms a cuber would use.
 */
class F2lSolver(repo: AlgRepository) {

    private val pool: List<String> = run {
        val seen = LinkedHashSet<String>()
        for (c in repo.casesFor("f2l")) for (a in c.algs) if (a.isNotBlank()) seen += a
        seen.toList()
    }

    private val yAlgs = listOf("", "y", "y2", "y'")

    fun solve(cube: CubieCube, requireEo: Boolean = false): F2lSolution? {
        var best: F2lSolution? = null
        for (slot in 0..3) {
            if (slotSolved(cube, slot)) continue
            val s = solveSlot(cube, slot, requireEo) ?: continue
            if (best == null || s.moveCount < best!!.moveCount) best = s
        }
        return best
    }

    fun solveSlot(cube: CubieCube, slot: Int, requireEo: Boolean = false): F2lSolution? {
        val start = FaceletCube.fromCubie(cube)
        val preserved = (0..3).filter { it != slot && slotSolved(cube, it) }
        var best: F2lSolution? = null

        for (alg in pool) {
            for (pre in 0..3) {
                val preAlg = yAlgs[pre]
                val postAlg = yAlgs[(4 - pre) % 4]
                for (auf in listOf("", "U", "U2", "U'")) {
                    val seq = listOf(preAlg, auf, alg, postAlg)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    val result = runCatching {
                        Notation.applyWithRotationUndo(start, seq).toCubie()
                    }.getOrNull() ?: continue
                    if (!slotSolved(result, slot)) continue
                    if (!Predicates.crossSolved(result)) continue
                    if (preserved.any { !slotSolved(result, it) }) continue
                    if (requireEo && !Predicates.edgesOriented(result)) continue
                    val count = seq.trim().split(Regex("\\s+")).size
                    if (best == null || count < best!!.moveCount) {
                        best = F2lSolution(slot, seq, count)
                    }
                }
            }
        }
        if (best == null) {
            val fallback = PairSearchSolver.solve(cube, slot, requireEo) ?: return null
            best = F2lSolution(slot, fallback.joinToString(" "), fallback.size)
        }
        return best
    }

    companion object {
        fun slotCorner(slot: Int): Int = 4 + slot
        fun slotEdge(slot: Int): Int = 8 + slot

        fun slotSolved(c: CubieCube, slot: Int): Boolean =
            Predicates.cornerSolved(c, slotCorner(slot)) &&
                Predicates.edgeSolved(c, slotEdge(slot))

        fun slotName(slot: Int): String = when (slot) {
            0 -> "FR (frente-direita)"
            1 -> "FL (frente-esquerda)"
            2 -> "BL (trás-esquerda)"
            else -> "BR (trás-direita)"
        }
    }
}
