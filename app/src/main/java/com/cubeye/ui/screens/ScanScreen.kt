package com.cubeye.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubeye.cube.Face
import com.cubeye.scan.ColorMath
import com.cubeye.scan.FaceSampler
import com.cubeye.scan.Lab
import com.cubeye.ui.camera.CaptureController
import com.cubeye.ui.CubeBlue
import com.cubeye.ui.CubeEyeViewModel
import com.cubeye.ui.CubeGreen
import com.cubeye.ui.CubeMuted
import com.cubeye.ui.CubePink
import com.cubeye.ui.CubeText
import com.cubeye.ui.FaceColorNames
import com.cubeye.ui.FaceColors
import com.cubeye.ui.GlassCard
import com.cubeye.ui.PHOTO_ERROR
import com.cubeye.ui.Pill
import com.cubeye.ui.PrimaryButton
import com.cubeye.ui.TopBar
import com.cubeye.ui.camera.CameraScanner
import com.cubeye.ui.loadPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

private data class FaceGuide(
    val face: Face,
    val title: String,
    val hint: String,
)

private val guides = listOf(
    FaceGuide(Face.U, "Face de cima (U)", "Branco de frente para a câmera e verde para baixo."),
    FaceGuide(Face.R, "Face direita (R)", "Vermelho de frente e branco para cima."),
    FaceGuide(Face.F, "Face da frente (F)", "Verde de frente e branco para cima."),
    FaceGuide(Face.D, "Face de baixo (D)", "Amarelo de frente e verde para cima."),
    FaceGuide(Face.L, "Face esquerda (L)", "Laranja de frente e branco para cima."),
    FaceGuide(Face.B, "Face de trás (B)", "Azul de frente e branco para cima."),
)

@Composable
fun ScanScreen(vm: CubeEyeViewModel) {
    val controller = remember { CaptureController() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = loadPhoto(context, uri)
                if (bmp == null) {
                    vm.scanError = PHOTO_ERROR
                } else {
                    vm.addScanFace(withContext(Dispatchers.Default) {
                        FaceSampler.sampleAdaptive(bmp) ?: FaceSampler.sample(bmp)
                    })
                    bmp.recycle()
                }
            }
        }
    }
    val index = vm.scanFaces.size
    val guide = guides.getOrNull(index) ?: guides.last()
    val done = vm.scanFaces.size >= 6
    var cameraReady by remember { mutableStateOf(true) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Escanear", onBack = { vm.goHome() }, actions = {
            Pill("${vm.scanFaces.size}/6", if (done) CubeGreen else CubeBlue)
        })

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF05070D), RoundedCornerShape(24.dp))
            ) {
                CameraScanner(
                    controller = controller,
                    onCaptured = { bmp: Bitmap ->
                        val samples = FaceSampler.sampleAdaptive(bmp) ?: FaceSampler.sample(bmp)
                        vm.addScanFace(samples)
                        bmp.recycle()
                    },
                    modifier = Modifier.fillMaxSize(),
                    onCameraState = { cameraReady = it },
                )
                if (cameraReady) {
                    GuideOverlay(guide.face)
                    Column(
                        Modifier.align(Alignment.TopCenter).padding(top = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Pill(guide.title, FaceColors[guide.face.index], modifier = Modifier)
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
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
                        Pill("6/6 · pronto para revisar", CubeGreen)
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Capturadas", color = CubeMuted, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.weight(1f))
                vm.scanError?.let { Text(it, color = CubePink, style = MaterialTheme.typography.labelSmall) }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 6) {
                    val face = guides[i].face
                    val samples = vm.scanFaces.getOrNull(i)
                    MiniFace(face, samples)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (!done) {
                PrimaryButton(
                    if (!cameraReady) "Câmera indisponível — use a galeria" else "Capturar face ${index + 1}/6",
                    Modifier.fillMaxWidth(),
                    enabled = cameraReady,
                ) {
                    controller.capture()
                }
            } else {
                PrimaryButton("Revisar e resolver", Modifier.fillMaxWidth()) { vm.finishScan() }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.removeLastScanFace() },
                    enabled = vm.scanFaces.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Repetir")
                }
                OutlinedButton(
                    onClick = { vm.openManual() },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { gallery.launch("image/*") },
                enabled = !done,
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Text("Usar uma foto da galeria")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.openLastLayer() },
                    modifier = Modifier.weight(1f).height(46.dp),
                ) { Text("Última camada") }
                OutlinedButton(
                    onClick = { vm.openMultiScan() },
                    modifier = Modifier.weight(1f).height(46.dp),
                ) { Text("Vídeo 360°") }
            }
            Text(
                "Alinhe o cubo dentro do quadrado, sem sombras fortes. Cada face é capturada separadamente.",
                color = CubeMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun GuideOverlay(face: Face) {
    val color = FaceColors[face.index]
    Canvas(Modifier.fillMaxSize()) {
        val side = min(size.width, size.height) * 0.62f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        drawRect(
            Color.Black.copy(alpha = 0.18f),
            Offset(left, top),
            Size(side, side),
        )
        drawRect(color.copy(alpha = 0.75f), Offset(left, top), Size(side, side), style = Stroke(3f))
        val cell = side / 3f
        for (i in 1..2) {
            drawLine(
                color.copy(alpha = 0.35f),
                Offset(left + i * cell, top),
                Offset(left + i * cell, top + side),
                strokeWidth = 1.5f,
            )
            drawLine(
                color.copy(alpha = 0.35f),
                Offset(left, top + i * cell),
                Offset(left + side, top + i * cell),
                strokeWidth = 1.5f,
            )
        }
        // Corner brackets.
        val b = side * 0.12f
        val w = 5f
        drawLine(color, Offset(left, top), Offset(left + b, top), w)
        drawLine(color, Offset(left, top), Offset(left, top + b), w)
        drawLine(color, Offset(left + side, top), Offset(left + side - b, top), w)
        drawLine(color, Offset(left + side, top), Offset(left + side, top + b), w)
        drawLine(color, Offset(left, top + side), Offset(left + b, top + side), w)
        drawLine(color, Offset(left, top + side), Offset(left, top + side - b), w)
        drawLine(color, Offset(left + side, top + side), Offset(left + side - b, top + side), w)
        drawLine(color, Offset(left + side, top + side), Offset(left + side, top + side - b), w)
    }
}

@Composable
private fun MiniFace(face: Face, samples: Array<Lab>?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(44.dp)
                .background(Color(0xFF0A1020), RoundedCornerShape(8.dp))
                .padding(3.dp)
        ) {
            if (samples == null) {
                Text(
                    face.letter.toString(),
                    color = FaceColors[face.index].copy(alpha = 0.6f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    for (r in 0..2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                            for (c in 0..2) {
                                val (rr, gg, bb) = ColorMath.labToRgb(samples[r * 3 + c])
                                Box(Modifier.size(11.dp).background(Color(rr, gg, bb), RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                }
            }
        }
        Text(face.letter.toString(), color = CubeMuted, fontSize = 9.sp)
    }
}
