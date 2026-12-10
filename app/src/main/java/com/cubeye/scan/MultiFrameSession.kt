package com.cubeye.scan

import com.cubeye.cube.Face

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
    private val centreThreshold: Double = 20.0,
    private val patternThreshold: Double = 34.0,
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
        val existing = faces.indexOfFirst { face ->
            val merged = face.merged()
            merged[4].distance(centre) <= centreThreshold &&
                maxCellDistance(merged, samples) <= patternThreshold
        }
        if (existing >= 0) {
            val old = faces[existing]
            if (old.observations.size < maxObservations) {
                val observations = old.observations + listOf(samples.copyOf())
                val mergedCentre = ColorMath.robustAverage(observations.map { it[4] })
                faces[existing] = Face(mergedCentre, observations)
            }
            return existing
        }
        if (faces.size >= maxFaces) return null
        faces += Face(centre, listOf(samples.copyOf()))
        return faces.size - 1
    }

    fun reset() = faces.clear()

    private fun maxCellDistance(a: Array<Lab>, b: Array<Lab>): Double {
        var max = 0.0
        for (i in 0..8) {
            val d = a[i].distance(b[i])
            if (d > max) max = d
        }
        return max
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
        var max = 0.0
        for (i in 0..8) {
            val d = before[i].distance(samples[i])
            if (d > max) max = d
        }
        stable = if (max <= threshold) stable + 1 else 0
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

        fun attempt(p: List<Int>): Assembly {
            // p[0]=F source, p[1]=R source, p[2]=B source, p[3]=L source.
            val ordered = listOf(
                up,
                sideFaces[p[1]],
                sideFaces[p[0]],
                down,
                sideFaces[p[3]],
                sideFaces[p[2]],
            )
            val session = ScanSession()
            ordered.forEach { session.addFace(it) }
            return Assembly(ordered, captureLetters(p), session.build(), adjusted = p != preferred)
        }

        val first = attempt(preferred)
        if (first.result.cube != null && first.result.errors.isEmpty()) return first

        for (p in permutations4()) {
            if (p == preferred) continue
            val candidate = attempt(p)
            if (candidate.result.cube != null && candidate.result.errors.isEmpty()) return candidate
        }
        // No assignment produced a clean cube. Preserve the instructed frame;
        // the review screen can fix the remaining cells.
        return first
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
