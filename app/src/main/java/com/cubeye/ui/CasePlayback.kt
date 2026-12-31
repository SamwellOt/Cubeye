package com.cubeye.ui

import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation

/** True when every face has a single colour, whatever way the cube is held. */
internal fun isSolvedInAnyOrientation(cube: FaceletCube): Boolean =
    (0..5).all { f -> (0..8).all { cube.stickers[f * 9 + it] == cube.stickers[f * 9] } }

/**
 * Cube to show before [alg] is played. [state] is the representative of the
 * case, derived from one published algorithm; the other variations often start
 * from another angle or AUF, so playing them on [state] would not solve it. In
 * that case the start is derived from [alg] itself, with the colours renamed so
 * that the centres are the standard ones (wide moves leave them rotated).
 */
internal fun playbackStart(state: FaceletCube?, alg: String): FaceletCube {
    if (state != null && isSolvedInAnyOrientation(state.apply(alg))) return state
    val own = Notation.inverseState(FaceletCube.solved(), alg).stickers
    val rename = IntArray(6)
    for (f in 0..5) rename[own[f * 9 + 4]] = f
    return FaceletCube.fromFaces(IntArray(54) { rename[own[it]] })
}
