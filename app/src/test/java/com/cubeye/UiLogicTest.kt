package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.method.Predicates
import com.cubeye.ui.components.yawedCube
import com.cubeye.ui.components.yawedFace
import com.cubeye.ui.isSolvedInAnyOrientation
import com.cubeye.ui.photoSampleSize
import com.cubeye.ui.playbackStart
import com.cubeye.ui.screens.formatCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Pure pieces of the UI layer that can be checked without a device. */
class UiLogicTest {

    private val repo: AlgRepository by lazy {
        val texts = File("src/main/assets/algs").listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() }
        AlgRepository.fromJsonTexts(texts)
    }

    /** Pressing play on any variation of any case has to end on a solved cube. */
    @Test
    fun everyVariationPlaybackEndsSolved() {
        val recognizer = CaseRecognizer(repo)
        var checked = 0
        for (set in repo.all().filter { it.json.puzzle == "cube3" }) {
            val kind = recognizer.kindFor(set.id)
            for (case in set.cases) {
                val state = if (kind != null) recognizer.stateFor(case, kind)
                else Notation.applyWithRotationUndo(FaceletCube.solved(), case.setup)
                for (alg in case.algs) {
                    val start = playbackStart(state, alg)
                    assertTrue("${set.id}/${case.id}: $alg", isSolvedInAnyOrientation(start.apply(alg)))
                    checked++
                }
            }
        }
        assertTrue(checked > 2000)
    }

    /** Variations of a last-layer case start with the last layer still on top. */
    @Test
    fun zbllVariationsStartWithF2lSolvedAndStandardCentres() {
        val set = repo.set("zbll")!!
        val recognizer = CaseRecognizer(repo)
        for (case in set.cases) {
            val state = recognizer.stateFor(case, recognizer.kindFor("zbll")!!)
            for (alg in case.algs) {
                val start = playbackStart(state, alg)
                for (f in 0..5) assertEquals("${case.id}: $alg", f, start.stickers[f * 9 + 4])
                assertTrue("${case.id}: $alg", Predicates.f2lSolved(start.toCubie()))
            }
        }
    }

    @Test
    fun yawedViewShowsEachFaceAndItsHighlightTogether() {
        for (yaw in 0..3) {
            val view = yawedCube(FaceletCube.solved(), yaw)
            for (face in Face.entries) {
                assertEquals("yaw=$yaw $face", face.index, view.faceColor(yawedFace(face, yaw)))
            }
        }
        // One tap brings the right face to the front, like a y rotation.
        assertEquals(Face.F, yawedFace(Face.R, 1))
        assertEquals(Face.U, yawedFace(Face.U, 1))
    }

    @Test
    fun countsUsePortugueseShortScale() {
        assertEquals("43.239", formatCount(43239.0))
        assertEquals("8 mi", formatCount(7618438.0))
        assertEquals("18 bi", formatCount(17596479795.0))
        assertEquals("3,1×10¹²", formatCount(3063288809012.0))
    }

    @Test
    fun photosAreReducedButNeverBelowTheSamplerNeeds() {
        assertEquals(1, photoSampleSize(640, 480))
        assertEquals(4, photoSampleSize(4000, 3000))
        assertEquals(16, photoSampleSize(12000, 9000))
        assertEquals(1, photoSampleSize(200, 100))
    }
}
