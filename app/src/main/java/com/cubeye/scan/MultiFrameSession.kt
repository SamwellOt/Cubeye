package com.cubeye.scan

import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Mat3
import com.cubeye.cube.Notation

/**
 * Accumulates faces seen in a video stream.
 *
 * Faces are keyed by their centre colour, which is unique on a real cube. When
 * the same face is seen again (the user keeps the cube steady or passes it
 * twice) the observations are merged cell by cell, which reduces noise. This
 * is deliberately scheme-free: the session only groups observations, while the
 * identity of each face (U/R/F/D/L/B) is decided later from the guided pole
 * captures plus physical validation of the side order.
 */
class MultiFrameSession(
    /** Chromaticity distance below which two centres are the same face. */
    private val centreThreshold: Double = 20.0,
    /** Median chromaticity distance below which two patterns are the same face. */
    private val patternThreshold: Double = 26.0,
    private val maxObservations: Int = 8,
    private val maxFaces: Int = 6,
) {
    data class Face(
        val centre: Lab,
        val observations: List<Array<Lab>>,
    ) {
        /** Median of every cell across all accepted observations. */
        fun merged(): Array<Lab> = Array(9) { i ->
            ColorMath.robustAverage(observations.map { it[i] })
        }
    }

    private val faces = ArrayList<Face>()

    val count: Int get() = faces.size
    val snapshots: List<Face> get() = faces.toList()

    /**
     * Offers a sampled face. Returns the index of the face it belongs to, or
     * null when the observation was rejected because the session is full.
     */
    fun observe(samples: Array<Lab>): Int? {
        require(samples.size == 9)
        val centre = samples[4]

        // Find the closest existing face by centre hue only: exposure between
        // frames changes lightness but not the colour identity.
        var nearest = -1
        var nearestHue = Double.MAX_VALUE
        for (i in faces.indices) {
            val d = faces[i].merged()[4].hueDistance(centre)
            if (d < nearestHue) {
                nearestHue = d
                nearest = i
            }
        }

        if (nearest >= 0 && nearestHue <= centreThreshold) {
            val old = faces[nearest]
            val merged = old.merged()
            // Same face and same upright pattern: merge the observation.
            // Same face but a tilted/rotated pattern: ignore it instead of
            // starting a duplicate with the same centre.
            if (medianHueDistance(merged, samples) <= patternThreshold &&
                old.observations.size < maxObservations
            ) {
                val observations = old.observations + listOf(samples.copyOf())
                val mergedCentre = ColorMath.robustAverage(observations.map { it[4] })
                faces[nearest] = Face(mergedCentre, observations)
            }
            return nearest
        }

        if (faces.size >= maxFaces) return null
        faces += Face(centre, listOf(samples.copyOf()))
        return faces.size - 1
    }

    fun reset() = faces.clear()

    /** Drops the most recently observed face, so the user can retake just that one. */
    fun removeLast(): Boolean {
        if (faces.isEmpty()) return false
        faces.removeAt(faces.size - 1)
        return true
    }

    /** Median per-cell chromaticity distance; one glare spot cannot block a face. */
    private fun medianHueDistance(a: Array<Lab>, b: Array<Lab>): Double {
        val d = DoubleArray(9) { a[it].hueDistance(b[it]) }
        d.sort()
        return d[4]
    }
}

/** Stability gate: only accept a face after a few similar frames. */
class FaceStabilizer(
    private val needed: Int = 3,
    private val threshold: Double = 12.0,
) {
    private var previous: Array<Lab>? = null
    private var stable = 0

    fun offer(samples: Array<Lab>): Boolean {
        val before = previous
        previous = samples.copyOf()
        if (before == null) {
            stable = 0
            return false
        }
        // Compare hue, not full LAB: auto-exposure can shift lightness between
        // frames while the sticker colour stays the same.
        val d = DoubleArray(9) { before[it].hueDistance(samples[it]) }
        d.sort()
        stable = if (d[4] <= threshold) stable + 1 else 0
        return stable >= needed
    }

    fun reset() {
        previous = null
        stable = 0
    }
}

/**
 * Turns the four side faces captured during a sweep plus the two guided pole
 * captures into the canonical U,R,F,D,L,B order used by [ScanSession].
 *
 * The sweep is instructed to start on F and to rotate left (so R comes next).
 * If the user rotated the other way, [rotateLeft] = false swaps R and L.
 */
object MultiFrameAssembler {

    data class Assembly(
        val ordered: List<Array<Lab>>,
        /** Face letters in the capture order that was actually used. */
        val sideLetters: List<Face>,
        val result: ScanBuildResult,
        val adjusted: Boolean,
    )

    fun orderFaces(
        sideFaces: List<Array<Lab>>,
        up: Array<Lab>,
        down: Array<Lab>,
        rotateLeft: Boolean,
    ): List<Array<Lab>> {
        require(sideFaces.size == 4) { "Four side faces are required, got ${sideFaces.size}" }
        val f = sideFaces[0]
        val r = if (rotateLeft) sideFaces[1] else sideFaces[3]
        val b = sideFaces[2]
        val l = if (rotateLeft) sideFaces[3] else sideFaces[1]
        // Canonical order used by ScanSession and FaceletCube.
        return listOf(up, r, f, down, l, b)
    }

    fun build(
        sideFaces: List<Array<Lab>>,
        up: Array<Lab>,
        down: Array<Lab>,
        rotateLeft: Boolean,
    ): ScanBuildResult {
        val ordered = orderFaces(sideFaces, up, down, rotateLeft)
        val session = ScanSession()
        ordered.forEach { session.addFace(it) }
        return session.build()
    }

    /**
     * Tries the instructed side order first, then all 24 assignments of the four
     * captured sides to F/R/B/L. This makes the video mode tolerant to a user
     * who reverses the rotation or starts on another face: the correct cycle is
     * found by physical validation instead of being taken on faith.
     */
    fun assemble(
        sideFaces: List<Array<Lab>>,
        up: Array<Lab>,
        down: Array<Lab>,
        preferLeft: Boolean,
    ): Assembly {
        require(sideFaces.size == 4)
        val preferred = if (preferLeft) listOf(0, 1, 2, 3) else listOf(0, 3, 2, 1)
        val orders = listOf(preferred) + permutations4().filter { it != preferred }

        fun attempt(p: List<Int>, upTurns: Int, downTurns: Int): Assembly {
            // p[0]=F source, p[1]=R source, p[2]=B source, p[3]=L source.
            val ordered = listOf(
                rotateFace(up, upTurns),
                sideFaces[p[1]],
                sideFaces[p[0]],
                rotateFace(down, downTurns),
                sideFaces[p[3]],
                sideFaces[p[2]],
            )
            val session = ScanSession()
            ordered.forEach { session.addFace(it) }
            return Assembly(
                ordered,
                captureLetters(p),
                session.build(),
                adjusted = p != preferred || upTurns != 0 || downTurns != 0,
            )
        }

        // The instructed frame is trusted as soon as it is a legal cube.
        val instructed = attempt(preferred, 0, 0)
        if (instructed.isClean()) return instructed

        val poleTurns = (0..3).flatMap { up -> (0..3).map { down -> up to down } }
            .filter { it != (0 to 0) }
        val otherOrders = orders.filter { it != preferred }

        // The instructed sweep is by far the most likely, so exhaust it with all
        // in-plane rotations of the two pole photos before trying exotic side
        // orders. This also guarantees that a valid answer found this way is the
        // one the user actually captured, not an accidental mirror arrangement.
        return firstClean(poleTurns.asSequence().map { (u, d) -> attempt(preferred, u, d) })
            // The user may have started on another face or rotated the other way.
            ?: firstClean(otherOrders.asSequence().map { attempt(it, 0, 0) })
            // Last resort: combine the remaining side orders with pole rotations.
            ?: firstClean(
                poleTurns.asSequence().flatMap { (u, d) ->
                    otherOrders.asSequence().map { attempt(it, u, d) }
                },
            )
            // No assignment produced a clean cube. Preserve the instructed frame;
            // the review screen can fix the remaining cells.
            ?: instructed
    }

    private fun Assembly.isClean(): Boolean = result.cube != null && result.errors.isEmpty()

    /**
     * First legal cube of [attempts]. A cube with few moves can be legal in more
     * than one arrangement; the guess is then still returned for review, but
     * with an error instead of being presented as a certain reading.
     */
    private fun firstClean(attempts: Sequence<Assembly>): Assembly? {
        var found: Assembly? = null
        for (a in attempts) {
            if (!a.isClean()) continue
            val before = found
            if (before == null) {
                found = a
            } else if (!sameCube(before.result.cube!!, a.result.cube!!)) {
                return before.copy(
                    result = before.result.copy(
                        errors = listOf(
                            "Mais de um cubo é possível com estas fotos. Confira as faces de cima e " +
                                "de baixo ou capture de novo na posição indicada.",
                        ),
                    ),
                )
            }
        }
        return found
    }

    /** True when both are one physical cube, seen with a different side as F. */
    private fun sameCube(a: FaceletCube, b: FaceletCube): Boolean = (0..3).any { quarters ->
        val turned = Notation.rotate(b, Mat3.rotation(1, quarters)).stickers
        val faceOfColour = IntArray(6)
        for (face in 0..5) faceOfColour[turned[face * 9 + 4]] = face
        (0 until 54).all { a.stickers[it] == faceOfColour[turned[it]] }
    }

    /** Rotates a 3x3 face sample by [quarters] x 90 degrees clockwise. */
    fun rotateFace(samples: Array<Lab>, quarters: Int): Array<Lab> {
        var current = samples
        repeat(((quarters % 4) + 4) % 4) {
            val next = Array(9) { Lab(0.0, 0.0, 0.0) }
            for (r in 0..2) {
                for (c in 0..2) {
                    next[r * 3 + c] = current[(2 - c) * 3 + r]
                }
            }
            current = next
        }
        return current
    }

    /** Face letters in the capture order, for the UI. */
    fun sideLetters(rotateLeft: Boolean): List<Face> =
        if (rotateLeft) listOf(Face.F, Face.R, Face.B, Face.L)
        else listOf(Face.F, Face.L, Face.B, Face.R)

    private fun captureLetters(p: List<Int>): List<Face> {
        // p[k] is the capture index assigned to face k = F,R,B,L.
        val faceByCapture = arrayOfNulls<Face>(4)
        val faces = listOf(Face.F, Face.R, Face.B, Face.L)
        for (k in 0..3) faceByCapture[p[k]] = faces[k]
        return faceByCapture.map { it ?: Face.F }
    }

    private fun permutations4(): List<List<Int>> {
        val out = ArrayList<List<Int>>(24)
        val work = MutableList(4) { it }
        fun swap(i: Int, j: Int) {
            val t = work[i]; work[i] = work[j]; work[j] = t
        }
        fun generate(k: Int) {
            if (k == 4) {
                out += work.toList()
                return
            }
            for (i in k until 4) {
                swap(k, i)
                generate(k + 1)
                swap(k, i)
            }
        }
        generate(0)
        return out
    }
}
