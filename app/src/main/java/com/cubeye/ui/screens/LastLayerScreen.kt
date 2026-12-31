package com.cubeye.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.cube.Face
import com.cubeye.scan.FaceSampler
import com.cubeye.scan.LastLayerResult
import com.cubeye.scan.LastLayerStage
import com.cubeye.ui.CubeAmber
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.FaceColors
import com.cubeye.ui.FormulaCard
import com.cubeye.ui.GlassCard
import com.cubeye.ui.LoadingBlock
import com.cubeye.ui.PHOTO_ERROR
import com.cubeye.ui.Pill
import com.cubeye.ui.PrimaryButton
import com.cubeye.ui.TopBar
import com.cubeye.ui.camera.CameraScanner
import com.cubeye.ui.camera.CaptureController
import com.cubeye.ui.components.SampledFaceThumb
import com.cubeye.ui.components.ScanGuideOverlay
import com.cubeye.ui.loadPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LlStep(
    val face: Face,
    val title: String,
    val hint: String,
)

private val llSteps = listOf(
    LlStep(
        Face.U,
        "Face de cima (U)",
        "Vire o cubo para a câmera ver a última camada. A face da frente deve ficar para baixo na imagem.",
    ),
    LlStep(
        Face.F,
        "Face da frente (F)",
        "Mantenha a última camada para cima e mostre a face da frente.",
    ),
    LlStep(
        Face.R,
        "Face da direita (R)",
        "Mantenha a última camada para cima e mostre a face da direita.",
    ),
)

@Composable
fun LastLayerScreen(vm: CubeEyeViewModel) {
    val controller = remember { CaptureController() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var cameraReady by remember { mutableStateOf(true) }
    // Recognition requires the confirmation, so it still holds when coming back
    // from "Estudar este caso" with a result on screen.
    var f2lConfirmed by remember { mutableStateOf(vm.llResult != null) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && vm.llFaces.size < 3) {
            scope.launch {
                val bmp = loadPhoto(context, uri)
                if (bmp == null) {
                    vm.llError = PHOTO_ERROR
                } else {
                    vm.addLastLayerFace(withContext(Dispatchers.Default) {
                        FaceSampler.sampleAdaptive(bmp) ?: FaceSampler.sample(bmp)
                    })
                    bmp.recycle()
                }
            }
        }
    }

    val index = vm.llFaces.size.coerceAtMost(2)
    val guide = llSteps[index]
    val done = vm.llFaces.size >= 3
    val scroll = rememberScrollState()

    LaunchedEffect(vm.llResult) {
        if (vm.llResult != null) {
            // maxValue only includes the result card after the next layout pass.
            withFrameNanos { }
            scroll.animateScrollTo(scroll.maxValue)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Última camada", onBack = { vm.goHome() }, actions = {
            Pill("${vm.llFaces.size}/3", if (done) CubeGreen else CubeBlue)
        })

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                "OLL e PLL com 3 faces. Confirme que o F2L está resolvido: o app lê a última " +
                    "camada por U + F + R e usa os pares opostos padrão para nomear as cores.",
                color = CubeMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .background(Color(0xFF05070D), RoundedCornerShape(22.dp))
            ) {
                CameraScanner(
                    controller = controller,
                    onCaptured = { bmp ->
                        vm.addLastLayerFace(FaceSampler.sampleAdaptive(bmp) ?: FaceSampler.sample(bmp))
                        bmp.recycle()
                    },
                    modifier = Modifier.fillMaxSize(),
                    onCameraState = { cameraReady = it },
                )
                if (cameraReady) {
                    ScanGuideOverlay(FaceColors[guide.face.index])
                    Column(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Pill(guide.title, FaceColors[guide.face.index])
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text(
                            guide.hint,
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                if (done) {
                    Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                        Pill("3/3 · pronto para reconhecer", CubeGreen)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                llSteps.forEachIndexed { i, step ->
                    SampledFaceThumb(
                        samples = vm.llFaces.getOrNull(i),
                        accent = FaceColors[step.face.index],
                        label = step.face.letter.toString(),
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    "U + F + R",
                    color = CubeMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = f2lConfirmed, onCheckedChange = { f2lConfirmed = it })
                Column {
                    Text("F2L resolvido", color = CubeText, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "As duas primeiras camadas estão prontas e a última está para cima.",
                        color = CubeMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (!done) {
                PrimaryButton(
                    if (!cameraReady) "Câmera indisponível — use a galeria" else "Capturar face ${index + 1}/3",
                    Modifier.fillMaxWidth(),
                    enabled = cameraReady,
                ) { controller.capture() }
            } else {
                PrimaryButton(
                    if (vm.llAnalyzing) "Reconhecendo…" else "Reconhecer OLL / PLL",
                    Modifier.fillMaxWidth(),
                    enabled = f2lConfirmed && !vm.llAnalyzing,
                ) { vm.analyzeLastLayer() }
            }

            if (!f2lConfirmed && done) {
                Text(
                    "Marque a confirmação do F2L para liberar o reconhecimento.",
                    color = CubeAmber,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.removeLastLastLayerFace() },
                    enabled = vm.llFaces.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Repetir")
                }
                OutlinedButton(
                    onClick = { vm.resetLastLayer() },
                    enabled = vm.llFaces.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Recomeçar") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { gallery.launch("image/*") },
                enabled = !done,
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) { Text("Usar uma foto da galeria para esta face") }

            if (vm.llAnalyzing) {
                Spacer(Modifier.height(10.dp))
                LoadingBlock("Reconhecendo OLL e PLL…")
            }
            vm.llError?.let {
                Spacer(Modifier.height(10.dp))
                GlassCard(borderColor = CubePink.copy(alpha = 0.45f)) {
                    Text(it, color = CubePink, style = MaterialTheme.typography.bodyMedium)
                }
            }
            vm.llResult?.let { result ->
                Spacer(Modifier.height(12.dp))
                LlResultCard(
                    result = result,
                    onCopy = { clipboard.setText(AnnotatedString(it)) },
                    onLearn = { setId, caseId -> vm.openCase(setId, caseId) },
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "A câmera lê 3 faces porque o F2L já resolveu o resto. A face U dá a orientação " +
                    "(OLL) e as duas laterais dão a permutação (PLL por 2-sided recognition).",
                color = CubeMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LlResultCard(
    result: LastLayerResult,
    onCopy: (String) -> Unit,
    onLearn: (String, String) -> Unit,
) {
    val accent = when (result.stage) {
        LastLayerStage.OLL -> CubeBlue
        LastLayerStage.PLL -> CubeAmber
        LastLayerStage.SOLVED -> CubeGreen
        LastLayerStage.UNKNOWN -> CubePink
    }
    GlassCard(borderColor = accent.copy(alpha = 0.45f)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(
                    when (result.stage) {
                        LastLayerStage.OLL -> "OLL"
                        LastLayerStage.PLL -> "PLL"
                        LastLayerStage.SOLVED -> "RESOLVIDO"
                        LastLayerStage.UNKNOWN -> "NÃO RECONHECIDO"
                    },
                    accent,
                )
                Spacer(Modifier.width(8.dp))
                result.caseTitle?.let {
                    Text(it, style = MaterialTheme.typography.titleMedium, color = CubeText)
                }
            }

            result.errors.forEach { error ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = CubePink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(error, color = CubePink, style = MaterialTheme.typography.bodySmall)
                }
            }

            result.formula?.let { formula ->
                FormulaCard(formula, onCopy = { onCopy(formula) }, accent = accent)
                Text(
                    "Execute com a última camada para cima, mantendo a frente como na captura.",
                    color = CubeMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                if (result.alternatives.size > 1) {
                    Text("Alternativas", color = CubeMuted, style = MaterialTheme.typography.labelMedium)
                    result.alternatives.drop(1).take(2).forEach { alt ->
                        Text(alt, color = CubeText, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    }
                }
            }

            if (result.predicted.isNotEmpty()) {
                Text(
                    "PLL previsto depois deste OLL",
                    color = CubeMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    result.predicted.take(4).joinToString(" · ") { it.title },
                    color = CubePink,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            result.note?.let {
                Text(it, color = CubeMuted, style = MaterialTheme.typography.labelSmall)
            }

            if (result.caseId != null && result.learnSetId != null) {
                OutlinedButton(onClick = { onLearn(result.learnSetId, result.caseId) }) {
                    Text("Estudar este caso")
                }
            }

            if (result.stage == LastLayerStage.OLL && result.formula != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CubeGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Aplique o OLL e escaneie de novo para confirmar o PLL.",
                        color = CubeMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
