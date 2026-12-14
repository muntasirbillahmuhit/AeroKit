package com.example.aerokit.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

data class QrScanEntry(
    val text: String,
    val format: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

private val SUPPORTED_SCAN_FORMATS = listOf(
    BarcodeFormat.QR_CODE,
    BarcodeFormat.DATA_MATRIX,
    BarcodeFormat.AZTEC,
    BarcodeFormat.PDF_417,
    BarcodeFormat.EAN_13,
    BarcodeFormat.EAN_8,
    BarcodeFormat.UPC_A,
    BarcodeFormat.CODE_128,
    BarcodeFormat.CODE_39
)

fun generateQrCodeBitmap(text: String, sizePx: Int = 512, margin: Int = 2): Bitmap? {
    if (text.isBlank() || sizePx <= 0) return null
    return try {
        val hints = mapOf(
            EncodeHintType.MARGIN to margin,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(
                    x,
                    y,
                    if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                )
            }
        }
        bmp
    } catch (_: Exception) {
        null
    }
}

fun decodeQrFromBitmap(bitmap: Bitmap): Pair<String, String>? {
    return try {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.TRY_HARDER to true,
                    DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_SCAN_FORMATS
                )
            )
        }
        val result = reader.decode(binary)
        result.text to result.barcodeFormat.name
    } catch (_: Exception) {
        null
    }
}

private fun decodeQrFromYuvImage(imageProxy: ImageProxy, reader: MultiFormatReader): Pair<String, String>? {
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

    return try {
        val source = PlanarYUVLuminanceSource(yBytes, width, height, 0, 0, width, height, false)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val result = reader.decodeWithState(binary)
        result.text to result.barcodeFormat.name
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxDim / sampleSize > 1280) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun QrScannerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var activeMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Scan, 1 = Generate
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var isScanningActive by remember { mutableStateOf(true) }
    var latestScan by remember { mutableStateOf<QrScanEntry?>(null) }
    var recentScans by remember { mutableStateOf<List<QrScanEntry>>(emptyList()) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Generator state
    var generatorText by rememberSaveable { mutableStateOf("https://aerokit.app") }
    var exportNotice by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusNotice = "Camera permission denied. You can still scan QR codes from gallery photos."
        } else {
            cameraError = null
            statusNotice = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.Default) {
                    val bmp = decodeBitmapFromUri(context, uri) ?: return@withContext null
                    try {
                        decodeQrFromBitmap(bmp)
                    } finally {
                        bmp.recycle()
                    }
                }
                if (decoded != null) {
                    val entry = QrScanEntry(text = decoded.first, format = decoded.second)
                    latestScan = entry
                    recentScans = (listOf(entry) + recentScans.filterNot { it.text == entry.text }).take(10)
                    isScanningActive = false
                    statusNotice = null
                } else {
                    statusNotice = "No QR code or barcode detected in the selected image."
                }
            }
        }
    }

    val exportQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        if (destUri != null) {
            val bmp = generateQrCodeBitmap(generatorText, 512) ?: return@rememberLauncherForActivityResult
            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    withContext(Dispatchers.Main) {
                        exportNotice = "QR code saved as PNG."
                    }
                } finally {
                    bmp.recycle()
                }
            }
        }
    }

    fun recordScanResult(text: String, format: String) {
        val entry = QrScanEntry(text = text, format = format)
        latestScan = entry
        recentScans = (listOf(entry) + recentScans.filterNot { it.text == text }).take(10)
        isScanningActive = false
        torchEnabled = false
        statusNotice = null
    }

    fun shareText(payload: String) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, payload)
            }
            context.startActivity(Intent.createChooser(intent, "Share QR Content"))
        } catch (_: Exception) {}
    }

    fun openUrlIfPossible(payload: String) {
        try {
            val trimmed = payload.trim()
            if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)))
            }
        } catch (_: Exception) {}
    }

    ToolScreenScaffold(
        title = "QR Scanner & Studio",
        subtitle = "ZXing live camera, photo scan & generator",
        tool = AeroTool.QR_SCANNER,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassChip(
                    label = "Scan QR",
                    selected = activeMode == 0,
                    onClick = { activeMode = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("qr_tab_scan")
                )
                LiquidGlassChip(
                    label = "Generate QR",
                    selected = activeMode == 1,
                    onClick = { activeMode = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("qr_tab_generate")
                )
            }
        }

        if (activeMode == 0) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    elevated = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!hasCameraPermission) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Camera Access Required for Live Scanning",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Grant camera permission to scan QR codes and barcodes in real time, or pick an image from your gallery.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("grant_camera_permission_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Enable Camera Scanner")
                                }
                            }
                        } else if (cameraError != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = cameraError ?: "Camera unavailable",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Use 'Scan from Photo' below to decode QR images without a camera.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (isScanningActive) {
                            CameraQrPreviewBox(
                                torchEnabled = torchEnabled,
                                onFlashAvailabilityChanged = { hasFlash = it },
                                onCameraError = { cameraError = it },
                                onCodeScanned = { text, format ->
                                    recordScanResult(text, format)
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Scan paused — code captured",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FilledTonalButton(
                                    onClick = { isScanningActive = true },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Scan Again")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (hasCameraPermission && isScanningActive && hasFlash) {
                                OutlinedButton(
                                    onClick = { torchEnabled = !torchEnabled },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(if (torchEnabled) "Flash On" else "Flash Off")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("qr_scan_from_photo_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Scan from Photo")
                            }
                        }

                        statusNotice?.let { notice ->
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            latestScan?.let { scan ->
                item {
                    val isWebUrl = scan.text.trim().startsWith("http://", ignoreCase = true) ||
                        scan.text.trim().startsWith("https://", ignoreCase = true)

                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        elevated = true,
                        tintColor = MaterialTheme.colorScheme.primary,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DECODED ${scan.format}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isWebUrl) "URL" else "Text",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = scan.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { clipboard.setText(AnnotatedString(scan.text)) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Copy")
                                }
                                if (isWebUrl) {
                                    FilledTonalButton(
                                        onClick = { openUrlIfPossible(scan.text) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Open URL")
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = {
                                            generatorText = scan.text
                                            activeMode = 1
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("To QR")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { shareText(scan.text) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Share")
                                }
                            }
                        }
                    }
                }
            }

            if (recentScans.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Scans (${recentScans.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(recentScans, key = { "${it.timestampMillis}-${it.text}" }) { entry ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        onClick = {
                            latestScan = entry
                            clipboard.setText(AnnotatedString(entry.text))
                        },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.format,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Copy",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        } else {
            // Generate Mode (ZXing QRCodeWriter)
            item {
                OutlinedTextField(
                    value = generatorText,
                    onValueChange = {
                        generatorText = it
                        exportNotice = null
                    },
                    label = { Text("Text, URL, Wi-Fi, or payload") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_studio_input"),
                    shape = RoundedCornerShape(16.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassChip(
                        label = "URL",
                        selected = generatorText.startsWith("https://"),
                        onClick = { generatorText = "https://aerokit.app" }
                    )
                    LiquidGlassChip(
                        label = "Wi-Fi",
                        selected = generatorText.startsWith("WIFI:"),
                        onClick = { generatorText = "WIFI:T:WPA;S:MyNetwork;P:MyPassword;;" }
                    )
                    LiquidGlassChip(
                        label = "Email",
                        selected = generatorText.startsWith("mailto:"),
                        onClick = { generatorText = "mailto:hello@example.com" }
                    )
                }
            }

            item {
                val qrBmp = remember(generatorText) {
                    generateQrCodeBitmap(generatorText, 512)
                }
                qrBmp?.let { bmp ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 26.dp,
                        elevated = true,
                        contentPadding = PaddingValues(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(220.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White)
                                    .padding(12.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Generated QR code",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { exportQrLauncher.launch("aerokit_qr_${System.currentTimeMillis()}.png") },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Export PNG")
                                }
                                OutlinedButton(
                                    onClick = { shareText(generatorText) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Share Text")
                                }
                            }
                            exportNotice?.let { msg ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraQrPreviewBox(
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
            setHints(
                mapOf(
                    DecodeHintType.TRY_HARDER to true,
                    DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_SCAN_FORMATS
                )
            )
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
                                    val decoded = decodeQrFromYuvImage(imageProxy, reader)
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

        // Viewfinder brackets & subtle scan beam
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
            // Top-left
            drawLine(frameColor, Offset(left, top + corner), Offset(left, top), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(left, top), Offset(left + corner, top), strokeW, StrokeCap.Round)
            // Top-right
            drawLine(frameColor, Offset(right - corner, top), Offset(right, top), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(right, top), Offset(right, top + corner), strokeW, StrokeCap.Round)
            // Bottom-left
            drawLine(frameColor, Offset(left, bottom - corner), Offset(left, bottom), strokeW, StrokeCap.Round)
            drawLine(frameColor, Offset(left, bottom), Offset(left + corner, bottom), strokeW, StrokeCap.Round)
            // Bottom-right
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
