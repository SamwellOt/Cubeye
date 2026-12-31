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
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cubeye.cube.Face
import com.cubeye.scan.FaceSampler
import com.cubeye.scan.Lab
import com.cubeye.scan.MultiFrameAssembler
import com.cubeye.ui.CubeAmber
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.FaceColors
import com.cubeye.ui.GlassCard
import com.cubeye.ui.LoadingBlock
import com.cubeye.ui.MultiPhase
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

@Composable
fun MultiScanScreen(vm: CubeEyeViewModel) {
    val controller = remember { CaptureController() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cameraReady by remember { mutableStateOf(true) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = loadPhoto(context, uri)
                if (bmp == null) {
                    vm.multiError = PHOTO_ERROR
                } else {
                    vm.forceMultiCapture(withContext(Dispatchers.Default) { FaceSampler.sampleAdaptive(bmp) })
                    bmp.recycle()
                }
            }
        }
    }

    val frameListener = remember(vm) { { samples: Array<Lab> -> vm.offerMultiFrame(samples) } }
    val captureListener = remember(vm) {
        { bmp: android.graphics.Bitmap ->
            vm.forceMultiCapture(FaceSampler.sampleAdaptive(bmp))
            bmp.recycle()
        }
    }
    val frameSampler = remember { { bmp: android.graphics.Bitmap -> FaceSampler.sampleAdaptive(bmp) } }

    val phase = vm.multiPhase
    val accent = when (phase) {
        MultiPhase.SIDES -> CubeBlue
        MultiPhase.UP -> CubeGreen
        MultiPhase.DOWN -> CubeAmber
        MultiPhase.READY -> CubeGreen
    }
    val title = when (phase) {
        MultiPhase.SIDES -> "Girando as faces laterais"
        MultiPhase.UP -> "Face de cima"
        MultiPhase.DOWN -> "Face de baixo"
        MultiPhase.READY -> "Tudo capturado"
    }
    val hint = when (phase) {
        MultiPhase.SIDES ->
            "Mantenha a face de cima para cima, o cubo dentro do quadrado e gire " +
                "devagar para a " + (if (vm.multiRotateLeft) "esquerda" else "direita") +
                ". Comece com a face da frente (F) para a câmera."
        MultiPhase.UP ->
            "Vire o cubo para mostrar a face de cima (U), com a face da frente para " +
                "baixo, e preencha o quadrado."
        MultiPhase.DOWN ->
            "Agora mostre a face de baixo (D), com a face da frente para cima, e " +
                "preencha o quadrado."
        MultiPhase.READY ->
            "As 6 faces foram acumuladas. Confira o sentido do giro e monte o cubo."
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Vídeo 360°", onBack = { vm.goHome() }, actions = {
            val total = vm.multiSideFaces.size + (if (vm.multiUp != null) 1 else 0) +
                (if (vm.multiDown != null) 1 else 0)
            Pill("$total/6", if (phase == MultiPhase.READY) CubeGreen else CubeBlue)
        })

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                "O app acumula as faces enquanto você gira o cubo. Cada face é aceita só " +
                    "quando as quatro linhas da grade 3×3 (as duas internas e as duas bordas) " +
                    "aparecem e ficam estáveis por três quadros seguidos. Quadros sem grade " +
                    "completa são descartados, então parede, mesa ou fundo não viram face.",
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
                    onCaptured = captureListener,
                    modifier = Modifier.fillMaxSize(),
                    onCameraState = { cameraReady = it },
                    onFrame = if (phase == MultiPhase.READY) null else frameListener,
                    frameSampler = frameSampler,
                )
                if (cameraReady) {
                    ScanGuideOverlay(accent)
                    Column(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Pill(title, accent)
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text(
                            hint,
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                if (phase == MultiPhase.READY) {
                    Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                        Pill("6/6 · pronto para revisar", CubeGreen)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            CapturedRow(vm)
            Spacer(Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = CubeMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Girar para a esquerda",
                    color = CubeText,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = vm.multiRotateLeft,
                    onCheckedChange = { vm.setMultiDirection(it) },
                )
            }
            Text(
                if (vm.multiRotateLeft)
                    "Ordem: F → R → B → L (a face da direita vem para a frente)."
                else
                    "Ordem: F → L → B → R (a face da esquerda vem para a frente).",
                color = CubeMuted,
                style = MaterialTheme.typography.labelSmall,
            )

            Spacer(Modifier.height(12.dp))
            when (phase) {
                MultiPhase.SIDES -> {
                    Text(
                        "Faces laterais: ${vm.multiSideFaces.size}/4",
                        color = CubeMuted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(
                        if (!cameraReady) "Câmera indisponível — use a galeria" else "Capturar face agora",
                        Modifier.fillMaxWidth(),
                        enabled = cameraReady,
                    ) { controller.capture() }
                }
                MultiPhase.UP, MultiPhase.DOWN -> {
                    PrimaryButton(
                        if (!cameraReady) "Câmera indisponível — use a galeria" else "Capturar esta face",
                        Modifier.fillMaxWidth(),
                        enabled = cameraReady,
                    ) { controller.capture() }
                }
                MultiPhase.READY -> {
                    PrimaryButton(
                        if (vm.multiAssembling) "Montando o cubo…" else "Montar cubo e revisar",
                        Modifier.fillMaxWidth(),
                        enabled = !vm.multiAssembling,
                    ) { vm.finishMultiScan() }
                    if (vm.multiAssembling) {
                        Spacer(Modifier.height(8.dp))
                        LoadingBlock("Organizando as 6 faces…")
                    }
                }
            }

            vm.multiError?.let {
                Spacer(Modifier.height(8.dp))
                GlassCard(borderColor = CubePink.copy(alpha = 0.45f)) {
                    Text(it, color = CubePink, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { vm.undoMultiFace() },
                enabled = vm.multiCanUndo,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Voltar uma face")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.resetMultiScan() },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Recomeçar do zero") }
                OutlinedButton(
                    onClick = { gallery.launch("image/*") },
                    enabled = vm.multiPhase != MultiPhase.READY,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Galeria") }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "Dica: gire o cubo no eixo vertical, mantendo a última camada sempre para cima, " +
                    "com o cubo inteiro dentro do quadrado. Se uma face sair errada, use " +
                    "\"Voltar uma face\" para refazer só ela; \"Recomeçar do zero\" apaga o escaneamento.",
                color = CubeMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CapturedRow(vm: CubeEyeViewModel) {
    val sides = vm.multiSideFaces
    val letters = MultiFrameAssembler.sideLetters(vm.multiRotateLeft)
    val up = vm.multiUp
    val down = vm.multiDown
    if (vm.multiPhase == MultiPhase.READY && sides.size == 4 && up != null && down != null) {
        val ordered = vm.multiPreview?.ordered
            ?: MultiFrameAssembler.orderFaces(sides, up, down, vm.multiRotateLeft)
        val order = listOf(Face.U, Face.R, Face.F, Face.D, Face.L, Face.B)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            order.forEachIndexed { i, f ->
                SampledFaceThumb(
                    samples = ordered[i],
                    accent = FaceColors[f.index],
                    label = f.letter.toString(),
                    size = 40.dp,
                )
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Laterais", color = CubeMuted, style = MaterialTheme.typography.labelSmall)
            for (i in 0 until 4) {
                val lab = sides.getOrNull(i)
                val face = letters[i]
                SampledFaceThumb(
                    samples = lab,
                    accent = FaceColors[face.index],
                    label = face.letter.toString(),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Polos", color = CubeMuted, style = MaterialTheme.typography.labelSmall)
            SampledFaceThumb(up, FaceColors[Face.U.index], "U")
            SampledFaceThumb(down, FaceColors[Face.D.index], "D")
        }
    }
}
