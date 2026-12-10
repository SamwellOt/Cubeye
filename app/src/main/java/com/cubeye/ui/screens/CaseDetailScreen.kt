package com.cubeye.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.alg.CaseRecognizer
import com.cubeye.cube.FaceletCube
import com.cubeye.cube.Notation
import com.cubeye.ui.CubeAmber
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubeText
import com.cubeye.ui.FormulaCard
import com.cubeye.ui.GlassCard
import com.cubeye.ui.Pill
import com.cubeye.ui.TopBar
import com.cubeye.ui.components.Cube3DView
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun CaseDetailScreen(vm: CubeEyeViewModel, setId: String, caseId: String) {
    val set = vm.repo.set(setId)
    val case = set?.cases?.firstOrNull { it.id == caseId }
    if (set == null || case == null) {
        Text("Caso não encontrado.", color = CubeMuted, modifier = Modifier.padding(18.dp))
        return
    }
    val clipboard = LocalClipboardManager.current
    val recognizer = remember(vm.repo) { CaseRecognizer(vm.repo) }
    val kind = recognizer.kindFor(setId)
    val state = remember(setId, caseId) {
        if (kind != null) {
            recognizer.stateFor(case, kind)
        } else runCatching {
            if (case.setup.isNotBlank()) {
                Notation.applyWithRotationUndo(FaceletCube.solved(), case.setup)
            } else case.primaryAlg?.let { Notation.inverseState(FaceletCube.solved(), it) }
        }.getOrNull()
    }

    var algIndex by remember { mutableIntStateOf(0) }
    var step by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    val alg = case.algs.getOrNull(algIndex)
    val moves = remember(alg) { alg?.let { runCatching { Notation.parse(it) }.getOrNull() } ?: emptyList() }

    LaunchedEffect(playing, moves) {
        while (playing && step < moves.size) {
            delay(700)
            step++
        }
        if (step >= moves.size) playing = false
    }

    val display = remember(state, moves, step) {
        var c = state ?: FaceletCube.solved()
        for (i in 0 until step.coerceAtMost(moves.size)) c = c.apply(moves[i])
        c
    }
    val learned = "${setId}/${case.id}" in vm.learned

    Column(Modifier.fillMaxSize()) {
        TopBar(case.title, onBack = { vm.backFromCase(setId) })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(set.title, CubeBlue)
                if (case.group.isNotBlank()) Pill(case.group, CubeMuted)
                if (learned) Pill("Aprendido", CubeGreen)
            }
            Spacer(Modifier.height(8.dp))
            Cube3DView(display, Modifier.fillMaxWidth().height(240.dp))
            Spacer(Modifier.height(8.dp))

            if (alg != null) {
                GlassCard(borderColor = CubeGreen.copy(alpha = 0.3f)) {
                    Column {
                        FormulaCard(alg, onCopy = { clipboard.setText(AnnotatedString(alg)) })
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = (step - 1).coerceAtLeast(0); playing = false }) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = CubeMuted)
                            }
                            IconButton(onClick = {
                                if (step >= moves.size) step = 0
                                playing = !playing
                            }) {
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = CubeGreen,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            IconButton(onClick = { step = (step + 1).coerceAtMost(moves.size); playing = false }) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = CubeMuted)
                            }
                            Slider(
                                value = step.toFloat(),
                                onValueChange = { step = it.roundToInt(); playing = false },
                                valueRange = 0f..moves.size.toFloat(),
                                steps = (moves.size - 1).coerceAtLeast(0),
                                modifier = Modifier.weight(1f),
                            )
                            Text("$step/${moves.size}", color = CubeMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (case.algs.size > 1) {
                Spacer(Modifier.height(14.dp))
                Text("Variações", style = MaterialTheme.typography.titleMedium, color = CubeText)
                Spacer(Modifier.height(6.dp))
                case.algs.forEachIndexed { i, a ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (i == algIndex) CubeBlue.copy(alpha = 0.12f) else Color(0xFF0A1020),
                        border = BorderStroke(1.dp, if (i == algIndex) CubeBlue.copy(alpha = 0.5f) else com.cubeye.ui.CubeOutline),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable {
                            algIndex = i; step = 0; playing = false
                        },
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                a,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                color = if (i == algIndex) CubeBlue else CubeText,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { clipboard.setText(AnnotatedString(a)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CubeMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            if (case.setup.isNotBlank()) {
                GlassCard {
                    Column {
                        Text("Setup (embaralhe assim para treinar)", color = CubeMuted, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(case.setup, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = CubeText)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            GlassCard {
                Column {
                    Text("Como treinar", style = MaterialTheme.typography.titleMedium, color = CubeText)
                    Text(
                        "1. Aplique o setup no cubo físico. 2. Reconheça o caso. 3. Execute o algoritmo. " +
                            "4. Use o scanner do CubeEye para conferir o resultado.",
                        color = CubeMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (learned) CubeGreen.copy(alpha = 0.14f) else Color(0xFF0A1020),
                border = BorderStroke(1.dp, if (learned) CubeGreen else com.cubeye.ui.CubeOutline),
                modifier = Modifier.fillMaxWidth().clickable { vm.markLearned("${setId}/${case.id}") },
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = if (learned) CubeGreen else CubeMuted)
                    Spacer(Modifier.width(10.dp))
                    Text(if (learned) "Marcado como aprendido" else "Marcar como aprendido", color = CubeText)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
