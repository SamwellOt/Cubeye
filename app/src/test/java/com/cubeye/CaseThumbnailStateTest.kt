package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

/**
 * The learn list shows a cube thumbnail for every case, so each case must
 * resolve to a representative state without opening the formula.
 */
class CaseThumbnailStateTest {

    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    @Test
    fun everyLearnCaseHasPreviewState() {
        val repo = repo()
        val rec = CaseRecognizer(repo)
        var checked = 0
        for (set in repo.all().filter { it.json.puzzle == "cube3" }) {
            val kind = rec.kindFor(set.id)
            for (case in set.cases) {
                val state = if (kind != null) {
                    rec.stateFor(case, kind)
                } else runCatching {
                    if (case.setup.isNotBlank()) {
                        Notation.applyWithRotationUndo(FaceletCube.solved(), case.setup)
                    } else {
                        case.primaryAlg?.let { Notation.inverseState(FaceletCube.solved(), it) }
                    }
                }.getOrNull()
                assertNotNull("preview state for ${set.id}/${case.id}", state)
                checked++
            }
        }
        println("preview states checked=$checked")
    }
}
