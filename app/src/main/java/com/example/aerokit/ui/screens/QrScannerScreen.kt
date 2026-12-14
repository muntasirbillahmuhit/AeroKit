package com.example.aerokit.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.aerokit.data.CodeSymbology
import com.example.aerokit.data.QrBarcodeEngine
import com.example.aerokit.data.ScannedPayloadType
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class QrScanEntry(
    val text: String,
    val format: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun generateQrCodeBitmap(text: String, sizePx: Int = 512, margin: Int = 2): Bitmap? =
    QrBarcodeEngine.encodeCodeBitmap(
        rawPayload = text,
        symbology = CodeSymbology.QR_CODE,
        widthPx = sizePx,
        heightPx = sizePx,
        margin = margin
    ).getOrNull()

fun decodeQrFromBitmap(bitmap: Bitmap): Pair<String, String>? =
    QrBarcodeEngine.decodeBitmap(bitmap)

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

    // Generator state (QR + 1D/2D Barcodes)
    var generatorText by rememberSaveable { mutableStateOf("https://aerokit.app") }
    var selectedSymbologyName by rememberSaveable { mutableStateOf(CodeSymbology.QR_CODE.name) }
    var selectedErrorCorrectionName by rememberSaveable { mutableStateOf(ErrorCorrectionLevel.M.name) }
    var exportNotice by remember { mutableStateOf<String?>(null) }

    val selectedSymbology = remember(selectedSymbologyName) {
        CodeSymbology.entries.firstOrNull { it.name == selectedSymbologyName } ?: CodeSymbology.QR_CODE
    }
    val selectedErrorCorrection = remember(selectedErrorCorrectionName) {
        ErrorCorrectionLevel.entries.firstOrNull { it.name == selectedErrorCorrectionName } ?: ErrorCorrectionLevel.M
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusNotice = "Camera permission denied. You can still scan QR codes and barcodes from gallery photos."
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

    val exportCodeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        if (destUri != null) {
            val bmp = QrBarcodeEngine.encodeCodeBitmap(
                rawPayload = generatorText,
                symbology = selectedSymbology,
                errorCorrection = selectedErrorCorrection
            ).getOrNull() ?: return@rememberLauncherForActivityResult
            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    withContext(Dispatchers.Main) {
                        exportNotice = "${selectedSymbology.label} saved as PNG."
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
            context.startActivity(Intent.createChooser(intent, "Share Code Content"))
        } catch (_: Exception) {}
    }

    fun openActionUri(uriString: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriString.trim())))
        } catch (_: Exception) {}
    }

    fun sendToGenerator(entry: QrScanEntry) {
        val matched = CodeSymbology.entries.firstOrNull { it.format.name == entry.format }
            ?: CodeSymbology.QR_CODE
        selectedSymbologyName = matched.name
        generatorText = entry.text
        exportNotice = null
        activeMode = 1
    }

    ToolScreenScaffold(
        title = "QR & Barcode Studio",
        subtitle = "ZXing live scanner, photo decode & generator",
        tool = AeroTool.QR_SCANNER,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassChip(
                    label = "Scan Code",
                    selected = activeMode == 0,
                    onClick = { activeMode = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("qr_tab_scan")
                )
                LiquidGlassChip(
                    label = "Generate Code",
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
                                    text = "Grant camera permission to scan QR codes and 1D/2D barcodes in real time, or pick an image from your gallery.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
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
                                    text = "Use 'Scan from Photo' below to decode QR or barcode images without a camera.",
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
                                    modifier = Modifier.heightIn(min = 48.dp),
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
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
                                    .heightIn(min = 48.dp)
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
                    val summary = remember(scan) {
                        QrBarcodeEngine.classifyPayload(scan.text, scan.format)
                    }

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
                                    text = summary.detailHint ?: summary.type.label,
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
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("qr_decoded_result_text")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { clipboard.setText(AnnotatedString(scan.text)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Copy")
                                }
                                when (summary.type) {
                                    ScannedPayloadType.URL -> {
                                        FilledTonalButton(
                                            onClick = { openActionUri(scan.text) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Open URL")
                                        }
                                    }
                                    ScannedPayloadType.EMAIL,
                                    ScannedPayloadType.PHONE -> {
                                        FilledTonalButton(
                                            onClick = { openActionUri(scan.text) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(if (summary.type == ScannedPayloadType.EMAIL) "Email" else "Dial")
                                        }
                                    }
                                    else -> {
                                        FilledTonalButton(
                                            onClick = { sendToGenerator(scan) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Re-Encode")
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { shareText(scan.text) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Scans (${recentScans.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { recentScans = emptyList() }) {
                            Text("Clear")
                        }
                    }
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
            qrBarcodeGeneratorItems(
                payload = generatorText,
                onPayloadChange = {
                    generatorText = it
                    exportNotice = null
                },
                symbology = selectedSymbology,
                onSymbologyChange = { nextFormat ->
                    selectedSymbologyName = nextFormat.name
                    exportNotice = null
                    if (nextFormat.validateInput(generatorText) != null || generatorText.isBlank()) {
                        generatorText = nextFormat.samplePayload
                    }
                },
                errorCorrection = selectedErrorCorrection,
                onErrorCorrectionChange = {
                    selectedErrorCorrectionName = it.name
                    exportNotice = null
                },
                exportNotice = exportNotice,
                onExportPngClick = {
                    val prefix = selectedSymbology.name.lowercase()
                    exportCodeLauncher.launch("aerokit_${prefix}_${System.currentTimeMillis()}.png")
                },
                onShareTextClick = { shareText(generatorText) }
            )
        }
    }
}
