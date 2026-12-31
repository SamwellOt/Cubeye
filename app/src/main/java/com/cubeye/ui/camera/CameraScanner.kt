package com.cubeye.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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

/** Aspect ratio of the on-screen preview, shared with the analysis thread. */
private class PreviewGeometry {
    @Volatile var aspect: Float = 0f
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
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
        denied = !it
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
    }

    // The user may grant the permission in the system settings and come back;
    // no permission result is delivered in that case.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                if (denied) {
                    // After a second refusal Android stops showing the dialog,
                    // and the button below would look broken.
                    Text(
                        "Se o pedido não aparecer, libere a câmera nas configurações do Android para " +
                            "este app e volte.",
                        color = com.cubeye.ui.CubeMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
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
    val geometry = remember { PreviewGeometry() }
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
        // Preview and analysis must share a field of view, otherwise the square
        // guide the user aligns to is not the region that gets sampled.
        val resolution = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .build()
        val preview = Preview.Builder()
            .setResolutionSelector(resolution)
            .build()
            .also { it.setSurfaceProvider(view.surfaceProvider) }
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(resolution)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        // Monotonic clock: a wall-clock correction must not pause the sampling.
        var lastFrameAt = 0L
        analysis.setAnalyzer(executor) { image ->
            try {
                if (controller.requested) {
                    controller.requested = false
                    val framed = prepareFrame(image, geometry.aspect)
                    ContextCompat.getMainExecutor(context).execute { currentOnCaptured(framed) }
                }
                val frame = currentOnFrame
                if (frame != null) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastFrameAt >= frameIntervalMs) {
                        lastFrameAt = now
                        val framed = prepareFrame(image, geometry.aspect)
                        val samples = currentFrameSampler(framed)
                        framed.recycle()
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
        // A tap made before the camera was live must not fire on its first frame.
        controller.requested = false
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
            modifier = modifier.onSizeChanged { size ->
                if (size.width > 0 && size.height > 0) {
                    geometry.aspect = size.width.toFloat() / size.height
                }
            },
        )
    }
}

private fun prepareFrame(image: ImageProxy, aspect: Float): Bitmap {
    val raw = image.toBitmap()
    val upright = rotateBitmap(raw, image.imageInfo.rotationDegrees)
    if (upright !== raw) raw.recycle()
    val framed = cropToAspect(upright, aspect)
    if (framed !== upright) upright.recycle()
    return framed
}

private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/**
 * Center-crops to the on-screen aspect ratio.
 *
 * [PreviewView] uses FILL_CENTER, so it shows the middle slice of the sensor
 * image. Sampling the full sensor image (or a fixed fraction of it) therefore
 * reads a different region than the square guide the user sees. Cropping the
 * analysis frame the same way makes the guide and the sampled cells coincide.
 */
private fun cropToAspect(bitmap: Bitmap, aspect: Float): Bitmap {
    if (aspect <= 0f || bitmap.width <= 0 || bitmap.height <= 0) return bitmap
    val current = bitmap.width.toFloat() / bitmap.height
    if (kotlin.math.abs(current - aspect) < 0.01f) return bitmap
    val cropW: Int
    val cropH: Int
    if (current > aspect) {
        cropH = bitmap.height
        cropW = (cropH * aspect).toInt().coerceIn(1, bitmap.width)
    } else {
        cropW = bitmap.width
        cropH = (cropW / aspect).toInt().coerceIn(1, bitmap.height)
    }
    val x = (bitmap.width - cropW) / 2
    val y = (bitmap.height - cropH) / 2
    return Bitmap.createBitmap(bitmap, x, y, cropW, cropH)
}
