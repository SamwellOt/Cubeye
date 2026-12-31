package com.cubeye.method

import com.cubeye.alg.AlgRepository
import com.cubeye.cube.CubieCube
import com.cubeye.cube.CubieMove
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.cube.asMove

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

    private class Candidate(val formula: String, val moveCount: Int, val effect: CubieMove)

    /**
     * Every algorithm from the 4 sides of the cube with the 4 AUFs. Each formula
     * ends with the rotation that brings the cube back to the initial grip, so
     * the next step can be executed right after it.
     */
    private val candidates: List<Candidate> by lazy {
        val out = LinkedHashMap<String, Candidate>()
        for (alg in pool) for (y in listOf("", "y", "y2", "y'")) for (auf in listOf("", "U", "U2", "U'")) {
            val open = listOf(y, auf, alg).filter { it.isNotBlank() }.joinToString(" ")
            runCatching {
                val formula = (open + " " + Notation.closingRotation(open)).trim()
                val end = Notation.applyWithRotationUndo(FaceletCube.solved(), formula)
                // Wide turns that leave the centres displaced change the frame of
                // the steps that follow.
                if (end.centresHome()) {
                    out[formula] = Candidate(formula, Notation.parse(formula).size, end.toCubie().asMove())
                }
            }
        }
        out.values.toList()
    }

    /**
     * Next pair. The timed search only runs when no open slot has a published
     * algorithm; otherwise a pair the pool solves at once would still wait for
     * the search on every other slot.
     */
    fun solve(cube: CubieCube, requireEo: Boolean = false): F2lSolution? {
        val open = (0..3).filter { !slotSolved(cube, it) }
        return open.mapNotNull { fromPool(cube, it, requireEo) }.minByOrNull { it.moveCount }
            ?: open.mapNotNull { fromSearch(cube, it, requireEo) }.minByOrNull { it.moveCount }
    }

    fun solveSlot(cube: CubieCube, slot: Int, requireEo: Boolean = false): F2lSolution? =
        fromPool(cube, slot, requireEo) ?: fromSearch(cube, slot, requireEo)

    private fun fromSearch(cube: CubieCube, slot: Int, requireEo: Boolean): F2lSolution? =
        PairSearchSolver.solve(cube, slot, requireEo)
            ?.let { F2lSolution(slot, it.joinToString(" "), it.size) }

    private fun fromPool(cube: CubieCube, slot: Int, requireEo: Boolean): F2lSolution? {
        val preserved = (0..3).filter { it != slot && slotSolved(cube, it) }
        var best: F2lSolution? = null

        for (candidate in candidates) {
            if (best != null && candidate.moveCount >= best!!.moveCount) continue
            val result = cube.apply(candidate.effect)
            if (!slotSolved(result, slot)) continue
            if (!Predicates.crossSolved(result)) continue
            if (preserved.any { !slotSolved(result, it) }) continue
            if (requireEo && !Predicates.edgesOriented(result)) continue
            best = F2lSolution(slot, candidate.formula, candidate.moveCount)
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
