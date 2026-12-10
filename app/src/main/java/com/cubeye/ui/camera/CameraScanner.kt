package com.cubeye.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.cubeye.scan.FaceSampler
import com.cubeye.scan.Lab
import com.cubeye.ui.GlassCard
import com.cubeye.ui.PrimaryButton
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import kotlin.coroutines.resume

class CaptureController {
    @Volatile var requested: Boolean = false
    fun capture() { requested = true }
}

@Composable
fun CameraScanner(
    controller: CaptureController,
    onCaptured: (Bitmap) -> Unit,
    modifier: Modifier = Modifier,
    onCameraState: (Boolean) -> Unit = {},
    /** Continuous sampling for video mode. Called on the main thread, throttled. */
    onFrame: ((Array<Lab>) -> Unit)? = null,
    frameIntervalMs: Long = 220L,
    /** Samples a frame for [onFrame]; return null to discard the frame. */
    frameSampler: (Bitmap) -> Array<Lab>? = { FaceSampler.sample(it) },
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCaptured by rememberUpdatedState(onCaptured)
    val currentOnFrame by rememberUpdatedState(onFrame)
    val currentFrameSampler by rememberUpdatedState(frameSampler)
    val currentOnCameraState by rememberUpdatedState(onCameraState)
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) currentOnCameraState(false)
    }

    if (!hasPermission) {
        GlassCard(modifier = modifier) {
            Column {
                Text("Precisamos da câmera", style = MaterialTheme.typography.titleMedium, color = com.cubeye.ui.CubeText)
                Text(
                    "A câmera é usada só para ler os adesivos. Nada é enviado para a internet.",
                    color = com.cubeye.ui.CubeMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Box(Modifier.padding(top = 12.dp)) {
                    PrimaryButton("Permitir câmera", Modifier.fillMaxWidth()) {
                        launcher.launch(Manifest.permission.CAMERA)
                    }
                }
            }
        }
        return
    }

    val executor = remember { Executors.newSingleThreadExecutor() }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf(false) }

    LaunchedEffect(cameraError) {
        if (cameraError) currentOnCameraState(false)
    }

    LaunchedEffect(previewView) {
        val view = previewView ?: return@LaunchedEffect
        val cameraProvider = try {
            suspendCancellableCoroutine<ProcessCameraProvider?> { cont ->
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    val value = runCatching { future.get() }.getOrNull()
                    if (cont.isActive) cont.resume(value)
                }, ContextCompat.getMainExecutor(context))
            }
        } catch (_: Throwable) {
            null
        }
        if (cameraProvider == null) {
            cameraError = true
            return@LaunchedEffect
        }
        provider = cameraProvider
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        var lastFrameAt = 0L
        analysis.setAnalyzer(executor) { image ->
            try {
                if (controller.requested) {
                    controller.requested = false
                    val bmp = image.toBitmap()
                    val rotated = rotateBitmap(bmp, image.imageInfo.rotationDegrees)
                    if (rotated !== bmp) bmp.recycle()
                    ContextCompat.getMainExecutor(context).execute { currentOnCaptured(rotated) }
                }
                val frame = currentOnFrame
                if (frame != null) {
                    val now = System.currentTimeMillis()
                    if (now - lastFrameAt >= frameIntervalMs) {
                        lastFrameAt = now
                        val bmp = image.toBitmap()
                        val rotated = rotateBitmap(bmp, image.imageInfo.rotationDegrees)
                        if (rotated !== bmp) bmp.recycle()
                        val samples = currentFrameSampler(rotated)
                        rotated.recycle()
                        if (samples != null) {
                            ContextCompat.getMainExecutor(context).execute { frame(samples) }
                        }
                    }
                }
            } catch (_: Throwable) {
                controller.requested = false
            } finally {
                image.close()
            }
        }
        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            cameraError = false
            currentOnCameraState(true)
        } catch (_: Throwable) {
            cameraError = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { provider?.unbindAll() }
            executor.shutdown()
        }
    }

    if (cameraError) {
        GlassCard(modifier = modifier) {
            Column {
                Text(
                    "Câmera indisponível neste dispositivo",
                    style = MaterialTheme.typography.titleMedium,
                    color = com.cubeye.ui.CubeText,
                )
                Text(
                    "Use uma foto da galeria ou o modo manual para inserir o cubo. Em um celular real a câmera funciona normalmente.",
                    color = com.cubeye.ui.CubeMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    } else {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).also { v ->
                    v.scaleType = PreviewView.ScaleType.FILL_CENTER
                    previewView = v
                }
            },
            modifier = modifier,
        )
    }
}

private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
