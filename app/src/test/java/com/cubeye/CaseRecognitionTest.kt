package com.cubeye

import com.cubeye.alg.AlgRepository
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.FaceletCube
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CaseRecognitionTest {

    private fun repo(): AlgRepository {
        val dir = File("src/main/assets/algs")
        val texts = dir.listFiles { f -> f.extension == "json" }!!
            .associate { it.name to it.readText() }
        return AlgRepository.fromJsonTexts(texts)
    }

    @Test
    fun everyCaseIsRecognised() {
        val repo = repo()
        val rec = CaseRecognizer(repo)
        val sets = listOf("oll", "pll", "coll", "cmll", "zbll", "lse")
        var checked = 0
        var failed = 0
        for (setId in sets) {
            val kind = rec.kindFor(setId) ?: continue
            val set = repo.set(setId) ?: continue
            val index = rec.indexFor(setId)
            assertNotNull("index for $setId", index)
            for (case in set.cases) {
                val state = rec.stateFor(case, kind) ?: continue
                val cube = runCatching { state.toCubie() }.getOrNull() ?: continue
                val found = rec.recognize(cube, setId)
                checked++
                if (found == null || found.case.id != case.id) {
                    failed++
                    println("MISS $setId/${case.id} -> ${found?.case?.id} (setup='${case.setup}', algs=${case.algs.size})")
                }
            }
        }
        println("checked=$checked failed=$failed collisions=${rec.collisions} indexed=${rec.indexedCases}")
        assertEquals("recognition failures", 0, failed)
    }

    @Test
    fun noSignatureCollisionsInCoreSets() {
        val rec = CaseRecognizer(repo())
        for (s in listOf("oll", "pll", "cmll", "coll", "lse")) rec.indexFor(s)
        println("collisions=${rec.collisions}")
        assertEquals(0, rec.collisions)
    }
}
