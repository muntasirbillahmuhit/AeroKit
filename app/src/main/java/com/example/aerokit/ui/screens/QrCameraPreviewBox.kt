package com.example.aerokit.ui.screens

import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.aerokit.data.QrBarcodeEngine
import com.google.zxing.MultiFormatReader
import java.util.concurrent.Executors

private fun decodeCodeFromYuvImage(
    imageProxy: ImageProxy,
    reader: MultiFormatReader
): Pair<String, String>? {
    val plane = imageProxy.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val width = imageProxy.width
    val height = imageProxy.height
    val rowStride = plane.rowStride
    if (width <= 0 || height <= 0) return null

    val yBytes = ByteArray(width * height)
    if (rowStride == width && buffer.remaining() >= yBytes.size) {
        buffer.get(yBytes, 0, yBytes.size)
    } else {
        val rowBuffer = ByteArray(rowStride)
        for (row in 0 until height) {
            val remaining = buffer.remaining()
            if (remaining <= 0) break
            val toRead = minOf(rowStride, remaining)
            buffer.get(rowBuffer, 0, toRead)
            val copyLen = minOf(width, toRead)
            System.arraycopy(rowBuffer, 0, yBytes, row * width, copyLen)
        }
    }

    return QrBarcodeEngine.decodeYuvBytes(yBytes, width, height, reader)
}

@Composable
internal fun CameraQrPreviewBox(
    torchEnabled: Boolean,
    onFlashAvailabilityChanged: (Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    onCodeScanned: (String, String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val reader = remember {
        MultiFormatReader().apply {
            setHints(QrBarcodeEngine.createDecodeHints())
        }
    }

    LaunchedEffect(camera, torchEnabled) {
        try {
            if (camera?.cameraInfo?.hasFlashUnit() == true) {
                camera?.cameraControl?.enableTorch(torchEnabled)
            }
        } catch (_: Exception) {}
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProvider?.unbindAll()
            } catch (_: Exception) {}
            analysisExecutor.shutdownNow()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "scan_line")
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_beam_y"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    try {
                        val provider = future.get()
                        cameraProvider = provider

                        val selector = when {
                            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            else -> null
                        }
                        if (selector == null) {
                            onCameraError("No camera hardware available on this device.")
                            return@addListener
                        }

                        val preview = Preview.Builder().build().apply {
                            setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        var emitted = false
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            try {
                                if (!emitted) {
                                    val decoded = decodeCodeFromYuvImage(imageProxy, reader)
                                    if (decoded != null) {
                                        emitted = true
                                        mainExecutor.execute {
                                            onCodeScanned(decoded.first, decoded.second)
                                        }
                                    }
                                }
                            } finally {
                                imageProxy.close()
                            }
                        }

                        provider.unbindAll()
                        val boundCamera = provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            analysis
                        )
                        camera = boundCamera
                        onFlashAvailabilityChanged(boundCamera.cameraInfo.hasFlashUnit())
                    } catch (e: Exception) {
                        onCameraError("Unable to start camera: ${e.message ?: "Unavailable"}")
                    }
                }, mainExecutor)

                previewView
            }
        )

        val beamColor = MaterialTheme.colorScheme.primary
        Canvas(modifier = Modifier.fillMaxSize()) {
            val boxSize = minOf(size.width, size.height) * 0.64f
            val left = (size.width - boxSize) / 2f
            val top = (size.height - boxSize) / 2f
            val right = left + boxSize
            val bottom = top + boxSize
            val corner = 28f
            val strokeW = 5f

            val frameColor = Color.White.copy(alpha = 0.92f)
            drawLine(frameColor, Offset(left, top + corner), Offset(left, top), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(left, top), Offset(left + corner, top), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(right - corner, top), Offset(right, top), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(right, top), Offset(right, top + corner), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(left, bottom - corner), Offset(left, bottom), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(left, bottom), Offset(left + corner, bottom), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(right - corner, bottom), Offset(right, bottom), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(right, bottom - corner), Offset(right, bottom), strokeW, StrokeCap.Round)

            val beamY = top + boxSize * ((scanLineProgress - 0.2f) / 0.6f).coerceIn(0f, 1f)
            drawLine(
                color = beamColor.copy(alpha = 0.85f),
                start = Offset(left + 12f, beamY),
                end = Offset(right - 12f, beamY),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
        }
    }
}
