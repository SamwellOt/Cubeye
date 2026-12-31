package com.cubeye.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.analysis.CubeMetrics
import com.cubeye.cube.Face
import com.cubeye.cube.FaceletCube
import com.cubeye.method.CoachReport
import com.cubeye.method.Method
import com.cubeye.ui.CubeAmber
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.FormulaCard
import com.cubeye.ui.GlassCard
import com.cubeye.ui.KvRow
import com.cubeye.ui.LoadingBlock
import com.cubeye.ui.MetricCard
import com.cubeye.ui.MoveChip
import com.cubeye.ui.Pill
import com.cubeye.ui.PrimaryButton
import com.cubeye.ui.SectionTitle
import com.cubeye.ui.TopBar
import com.cubeye.ui.components.Cube3DView
import com.cubeye.ui.components.CubeNet
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun AnalysisScreen(vm: CubeEyeViewModel) {
    val clipboard = LocalClipboardManager.current
    val moves = vm.solve?.moves ?: emptyList()
    var step by remember(vm.cube, vm.solve) { mutableIntStateOf(0) }
    var playing by remember(vm.solve) { mutableStateOf(false) }
    var yaw by remember { mutableIntStateOf(0) }

    LaunchedEffect(playing, moves) {
        while (playing && step < moves.size) {
            delay(650)
            step += 1
        }
        if (step >= moves.size) playing = false
    }

    val displayCube = remember(vm.cube, moves, step) {
        var c = vm.cube
        for (i in 0 until step.coerceAtMost(moves.size)) c = c.apply(moves[i])
        c
    }
    val highlight = moves.getOrNull(step - 1)?.firstOrNull()?.let { Face.fromLetter(it) }

    Column(Modifier.fillMaxSize()) {
        TopBar(
            "Análise",
            onBack = { vm.goHome() },
            actions = {
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(vm.solutionFormula())) },
                    enabled = moves.isNotEmpty(),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar solução", tint = CubeMuted)
                }
            }
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                Cube3DView(
                    displayCube,
                    modifier = Modifier.fillMaxWidth().height(252.dp),
                    yaw = yaw,
                    highlight = highlight,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xCC131A2E),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                ) {
                    IconButton(onClick = { yaw = (yaw + 1) % 4 }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Girar visão", tint = CubeMuted)
                    }
                }
                if (vm.solve != null) {
                    Pill(
                        "${moves.size} movimentos",
                        CubeGreen,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    )
                }
            }

            if (vm.analyzing) {
                Spacer(Modifier.height(8.dp))
                LoadingBlock()
            }
            vm.analysisError?.let {
                Spacer(Modifier.height(8.dp))
                GlassCard(borderColor = Color(0xFFFB7185).copy(alpha = 0.5f)) {
                    Text(it, color = Color(0xFFFB7185), style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (moves.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                SolutionCard(
                    moves = moves,
                    step = step,
                    playing = playing,
                    onStep = { step = it; playing = false },
                    onPlay = {
                        if (step >= moves.size) step = 0
                        playing = !playing
                    },
                    onCopy = { clipboard.setText(AnnotatedString(vm.solutionFormula())) },
                )
            }

            SectionTitle("Método e próximas etapas")
            MethodTabs(selected = vm.selectedMethod, onSelect = { vm.selectMethod(it) })
            Spacer(Modifier.height(10.dp))
            CoachCard(
                vm.report,
                onCopy = { clipboard.setText(AnnotatedString(it)) },
                onLearn = { setId, caseId -> vm.openCase(setId, caseId) },
            )
            Spacer(Modifier.height(10.dp))
            ResolutionPlanCard(
                plan = vm.plan,
                calculating = vm.planCalculating,
                onCopy = { clipboard.setText(AnnotatedString(it)) },
            )

            vm.metrics?.let { m ->
                SectionTitle("Complexidade e velocidade")
                ComplexityCards(m)
                Spacer(Modifier.height(10.dp))
                ComplexityBreakdown(m)
                Spacer(Modifier.height(10.dp))
                RarityCard(m)
                Spacer(Modifier.height(10.dp))
                SpeedCard(m, vm.tps.toDouble())
                Spacer(Modifier.height(10.dp))
                MethodCompareCard(m)
            }

            SectionTitle("Mapa do estado")
            GlassCard {
                CubeNet(vm.cube, Modifier.fillMaxWidth().height(230.dp))
            }

            Spacer(Modifier.height(16.dp))
            PrimaryButton("Escanear outro cubo", Modifier.fillMaxWidth()) { vm.openScan() }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { vm.randomCube() }, modifier = Modifier.weight(1f).height(50.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Aleatório")
                }
                OutlinedButton(onClick = { vm.openLearn() }, modifier = Modifier.weight(1f).height(50.dp)) {
                    Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Aprender")
                }
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun SolutionCard(
    moves: List<String>,
    step: Int,
    playing: Boolean,
    onStep: (Int) -> Unit,
    onPlay: () -> Unit,
    onCopy: () -> Unit,
) {
    GlassCard(borderColor = CubeGreen.copy(alpha = 0.3f)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Solução two-phase", style = MaterialTheme.typography.titleMedium, color = CubeText, modifier = Modifier.weight(1f))
                Pill("${moves.size} mov", CubeGreen)
            }
            Spacer(Modifier.height(10.dp))
            FormulaCard(moves.joinToString(" "), onCopy = onCopy)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onStep((step - 1).coerceAtLeast(0)) }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = CubeMuted)
                }
                IconButton(onClick = onPlay) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = CubeGreen,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(onClick = { onStep((step + 1).coerceAtMost(moves.size)) }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Próximo", tint = CubeMuted)
                }
                Slider(
                    value = step.toFloat(),
                    onValueChange = { onStep(it.roundToInt()) },
                    valueRange = 0f..moves.size.toFloat(),
                    steps = (moves.size - 1).coerceAtLeast(0),
                    modifier = Modifier.weight(1f),
                )
                Text("$step/${moves.size}", color = CubeMuted, style = MaterialTheme.typography.labelMedium)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(moves) { i, m ->
                    MoveChip(m, active = i == step - 1) { onStep(i + 1) }
                }
            }
        }
    }
}

@Composable
private fun MethodTabs(selected: Method, onSelect: (Method) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Method.entries) { m ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (m == selected) CubeGreen else Color(0xFF0A1020),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (m == selected) CubeGreen else com.cubeye.ui.CubeOutline,
                ),
                modifier = Modifier.clickable { onSelect(m) },
            ) {
                Text(
                    when (m) {
                        Method.LBL -> "LBL"
                        Method.EIGHT_FIVE_THREE_THREE -> "8533"
                        else -> m.displayName
                    },
                    color = if (m == selected) Color(0xFF052E16) else CubeText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CoachCard(
    report: CoachReport?,
    onCopy: (String) -> Unit,
    onLearn: (String, String) -> Unit,
) {
    if (report == null) return
    val method = report.method
    val catalogOnly = method.recognition == com.cubeye.method.RecognitionLevel.CATALOG
    GlassCard(borderColor = CubeBlue.copy(alpha = 0.3f)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(
                    when {
                        report.solved -> "CONCLUÍDO"
                        catalogOnly -> "ROTEIRO"
                        else -> "PRÓXIMO: ${method.stages[report.stageIndex].name.uppercase()}"
                    },
                    if (report.solved) CubeGreen else CubeBlue,
                )
                Spacer(Modifier.width(8.dp))
                Text(method.displayName, color = CubeMuted, style = MaterialTheme.typography.labelMedium)
            }
            Text(report.title, style = MaterialTheme.typography.titleLarge, color = CubeText)
            Text(report.description, color = CubeMuted, style = MaterialTheme.typography.bodyMedium)
            report.caseName?.let {
                Text("Caso: $it", color = CubeAmber, style = MaterialTheme.typography.labelLarge)
            }
            report.formula?.let {
                FormulaCard(it, onCopy = { onCopy(it) })
                if (report.alternatives.size > 1) {
                    Text("Alternativas", color = CubeMuted, style = MaterialTheme.typography.labelMedium)
                    report.alternatives.drop(1).take(3).forEach { a ->
                        Text(a, color = CubeText, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    }
                }
            }
            if (report.substeps.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.substeps.forEach { Pill(it, CubePink) }
                }
            }
            StageRoadmap(method, report.stageIndex, report.solved, catalogOnly)
            report.hint?.let {
                Text(it, color = CubeMuted, style = MaterialTheme.typography.bodySmall)
            }
            if (report.learnSetId != null && report.learnCaseId != null) {
                OutlinedButton(onClick = { onLearn(report.learnSetId, report.learnCaseId) }) {
                    Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Estudar este caso")
                }
            }
            if (catalogOnly) {
                Text(
                    "Este método está no catálogo como roteiro: o app ainda não reconhece a etapa " +
                        "automaticamente. Use a lista acima como ordem de estudo.",
                    color = CubeMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

/**
 * Every formula until the cube is solved, already simulated from the current
 * position. The first row is the step shown above; the following rows are the
 * formulas for the remaining stages, so the user does not have to scan the cube
 * again between steps.
 */
@Composable
private fun ResolutionPlanCard(
    plan: List<CoachReport>,
    calculating: Boolean,
    onCopy: (String) -> Unit,
) {
    if (!calculating && plan.size <= 1 && plan.none { it.fallback }) return
    val formulas = plan.mapNotNull { it.formula?.takeIf { f -> f.isNotBlank() } }
    GlassCard(borderColor = CubeGreen.copy(alpha = 0.28f)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Plano até resolver",
                    style = MaterialTheme.typography.titleMedium,
                    color = CubeText,
                    modifier = Modifier.weight(1f),
                )
                if (!calculating && formulas.isNotEmpty()) {
                    IconButton(onClick = { onCopy(formulas.joinToString(" ")) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar plano", tint = CubeMuted)
                    }
                }
            }
            Text(
                "As fórmulas seguintes já estão calculadas a partir deste estado. " +
                    "Faça a etapa atual e siga a lista sem escanear o cubo de novo.",
                color = CubeMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            if (calculating) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)),
                    color = CubeGreen,
                    trackColor = com.cubeye.ui.CubeSurfaceVariant,
                )
                Text(
                    "Calculando as próximas etapas…",
                    color = CubeMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            plan.forEachIndexed { index, step ->
                PlanStepRow(index, step, onCopy)
            }
        }
    }
}

@Composable
private fun PlanStepRow(index: Int, step: CoachReport, onCopy: (String) -> Unit) {
    val stageName = if (step.fallback) {
        "Two-phase · restante"
    } else {
        step.method.stages.getOrNull(step.stageIndex)?.name ?: "Etapa"
    }
    val current = index == 0
    val formula = step.formula?.takeIf { it.isNotBlank() }
    Row(Modifier.fillMaxWidth()) {
        Surface(
            shape = CircleShape,
            color = if (current) CubeBlue.copy(alpha = 0.18f) else Color(0xFF0A1020),
            border = BorderStroke(
                1.dp,
                if (current) CubeBlue.copy(alpha = 0.6f) else com.cubeye.ui.CubeOutline,
            ),
            modifier = Modifier.size(26.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "${index + 1}",
                    color = if (current) CubeBlue else CubeMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stageName.uppercase(),
                    color = CubeMuted,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (current) {
                    Spacer(Modifier.width(6.dp))
                    Pill("AGORA", CubeBlue)
                }
            }
            Text(
                step.title,
                color = CubeText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            step.caseName?.takeIf { it != step.title }?.let {
                Text("Caso: $it", color = CubeAmber, style = MaterialTheme.typography.labelMedium)
            }
            if (formula != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF070B16),
                    border = BorderStroke(1.dp, CubeGreen.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            formula,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = CubeGreen,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onCopy(formula) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copiar fórmula",
                                tint = CubeMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    step.hint ?: "Etapa intuitiva: resolva com os movimentos que preferir.",
                    color = CubeMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/**
 * Shows every stage of the selected method instead of a percentage: completed
 * stages get a check, the stage the user is on is marked "AGORA" and catalog
 * methods mark their first stage as the starting point.
 */
@Composable
private fun StageRoadmap(
    method: Method,
    stageIndex: Int,
    solved: Boolean,
    catalogOnly: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Etapas do ${method.displayName}",
            style = MaterialTheme.typography.titleSmall,
            color = CubeText,
        )
        method.stages.forEachIndexed { i, stage ->
            val done = solved || (!catalogOnly && i < stageIndex)
            val current = !solved && !catalogOnly && i == stageIndex
            val start = !solved && catalogOnly && i == 0
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        done -> CubeGreen.copy(alpha = 0.18f)
                        current || start -> CubeBlue.copy(alpha = 0.18f)
                        else -> Color(0xFF0A1020)
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        when {
                            done -> CubeGreen.copy(alpha = 0.6f)
                            current || start -> CubeBlue.copy(alpha = 0.6f)
                            else -> com.cubeye.ui.CubeOutline
                        },
                    ),
                    modifier = Modifier.size(26.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (done) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "concluída",
                                tint = CubeGreen,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(
                                "${i + 1}",
                                color = if (current || start) CubeBlue else CubeMuted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stage.name,
                        color = if (current || start) CubeText else CubeMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (current || start) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Text(
                        stage.description,
                        color = CubeMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                when {
                    current -> Pill("AGORA", CubeBlue)
                    start -> Pill("COMEÇAR", CubeBlue)
                    !done && stage.avgMoves > 0 ->
                        Text("~${stage.avgMoves} mov", color = CubeMuted, style = MaterialTheme.typography.labelSmall)
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun ComplexityCards(m: CubeMetrics) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        MetricCard("Complexidade", "${m.difficulty}/100", m.difficultyLabel, accent = when {
            m.difficulty <= 30 -> CubeGreen
            m.difficulty <= 55 -> CubeAmber
            else -> CubePink
        }, modifier = Modifier.weight(1f))
        MetricCard("Movimentos", "${m.solutionMoves}", "solução two-phase", accent = CubeBlue, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        MetricCard("Peças", "${m.piecesSolved}/20", "no lugar e orientadas", accent = CubeGreen, modifier = Modifier.weight(1f))
        MetricCard("Pares F2L", "${m.f2lPairs}/4", "resolvidos", accent = CubePink, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ComplexityBreakdown(m: CubeMetrics) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Como o ${m.difficulty}/100 é calculado", style = MaterialTheme.typography.titleMedium, color = CubeText)
            Text(
                "A nota é a soma de três parcelas:",
                color = CubeMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            KvRow(
                "Distância (60%)",
                "${m.solutionMoves} mov na escala 0–20 → ${m.distancePoints} pts",
                CubeBlue,
            )
            KvRow(
                "Peças pendentes (25%)",
                "${20 - m.piecesSolved}/20 → ${m.piecesPoints} pts",
                CubePink,
            )
            KvRow(
                "Orientação pendente (15%)",
                "${m.orientationPercent}% → ${m.orientationPoints} pts",
                CubeAmber,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "A distância vem da solução two-phase — a ótima pode ser 1–2 movimentos " +
                    "mais curta. Como quase todo embaralhamento aleatório exige 17–20 " +
                    "movimentos, cubos aleatórios ficam quase sempre entre 80 e 100; o que " +
                    "distingue um caso é a etapa do método, mostrada acima.",
                color = CubeMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun RarityCard(m: CubeMetrics) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Raridade do estado", style = MaterialTheme.typography.titleMedium, color = CubeText)
            Text(
                "${(m.probabilityAtMost * 100).format(3)}% dos estados aleatórios exigem até " +
                    "${m.solutionMoves} movimentos.",
                color = CubeMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            KvRow("Estados nessa distância", formatCount(m.statesAtDistance))
            KvRow("Fração exata", formatPercent(m.probabilityExactly))
            KvRow("Informação condicional", "${m.informationBits.roundToInt()} bits", CubeBlue)
            Text(m.note, color = CubeMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SpeedCard(m: CubeMetrics, tps: Double) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Velocidade possível", style = MaterialTheme.typography.titleMedium, color = CubeText)
            Text(
                "Com ${fmt(tps)} TPS, a solução de ${m.solutionMoves} movimentos levaria " +
                    "${fmt(m.solutionMoves / tps)} s. O CFOP médio (57 movimentos) levaria ${fmt(57 / tps)} s.",
                color = CubeMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(2.dp))
            m.speedEstimates.forEach { s ->
                val active = kotlin.math.abs(s.tps - tps) < 0.75
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        s.label,
                        color = if (active) CubeGreen else CubeMuted,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text("${fmt(s.tps)} TPS", color = CubeMuted, style = MaterialTheme.typography.labelSmall)
                    Text("${fmt(s.seconds)} s", color = if (active) CubeGreen else CubeText,
                        style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Tempos estimados para 57 movimentos de CFOP. A precisão depende da eficiência e do lookahead.",
                color = CubeMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun MethodCompareCard(m: CubeMetrics) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Comparação de métodos", style = MaterialTheme.typography.titleMedium, color = CubeText)
            m.methodEstimates.forEach { e ->
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(e.name, color = CubeText, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${e.moves} mov · ${fmt(e.seconds)} s" +
                                if (e.efficiency > 1.05) " · ${fmt(e.efficiency)}× mais" else "",
                            color = CubeMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { (e.moves / 110f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                        color = if (e.name == "Kociemba") CubeGreen else CubeBlue.copy(alpha = 0.75f),
                        trackColor = com.cubeye.ui.CubeSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val ptBr = Locale("pt", "BR")

private fun Double.format(decimals: Int): String = String.format(ptBr, "%.${decimals}f", this)

private fun fmt(v: Double): String = v.format(1)

/** Large counts in Portuguese short scale: mi = 10^6, bi = 10^9. */
internal fun formatCount(v: Double): String = when {
    v >= 1e18 -> String.format(ptBr, "%.1f×10¹⁸", v / 1e18)
    v >= 1e15 -> String.format(ptBr, "%.1f×10¹⁵", v / 1e15)
    v >= 1e12 -> String.format(ptBr, "%.1f×10¹²", v / 1e12)
    v >= 1e9 -> String.format(ptBr, "%.0f bi", v / 1e9)
    v >= 1e6 -> String.format(ptBr, "%.0f mi", v / 1e6)
    else -> String.format(ptBr, "%,.0f", v)
}

private fun formatPercent(p: Double): String = when {
    p >= 0.9999 -> "100%"
    p >= 0.01 -> "${(p * 100).format(2)}%"
    p > 0.0 -> {
        val oneIn = 1 / p
        if (oneIn >= 1e15) "1 em ${formatCount(oneIn)}"
        else "1 em " + NumberFormat.getIntegerInstance(ptBr).format(oneIn.roundToLong())
    }
    else -> "—"
}
