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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import com.example.aerokit.permissions.findActivity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.aerokit.data.CodeSymbology
import com.example.aerokit.data.QrBarcodeEngine
import com.example.aerokit.data.ScannedPayloadType
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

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
    val palette = AeroThemeTokens.palette

    var activeMode by rememberSaveable { mutableIntStateOf(0) }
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

    var generatorText by rememberSaveable { mutableStateOf("https://aerokit.app") }
    var selectedSymbologyName by rememberSaveable { mutableStateOf(CodeSymbology.QR_CODE.name) }
    var selectedErrorCorrectionName by rememberSaveable { mutableStateOf(ErrorCorrectionLevel.M.name) }
    var exportNotice by remember { mutableStateOf<String?>(null) }
    var exportNoticeIsError by remember { mutableStateOf(false) }

    val selectedSymbology = remember(selectedSymbologyName) {
        CodeSymbology.entries.firstOrNull { it.name == selectedSymbologyName } ?: CodeSymbology.QR_CODE
    }
    val selectedErrorCorrection = remember(selectedErrorCorrectionName) {
        ErrorCorrectionLevel.entries.firstOrNull { it.name == selectedErrorCorrectionName } ?: ErrorCorrectionLevel.M
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }
    val permissionNavigator = com.example.aerokit.ui.components.LocalPermissionNavigator.current
    val hasCameraHardware = remember(context) {
        com.example.aerokit.permissions.SmartPermissionManager.isHardwareAvailable(
            context,
            com.example.aerokit.permissions.SmartPermissionManager.qrScannerRequirement
        )
    }

    var cameraSnapshot by remember {
        mutableStateOf(
            com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                context = context,
                requirement = com.example.aerokit.permissions.SmartPermissionManager.qrScannerRequirement,
                activity = activity
            )
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val updated = com.example.aerokit.permissions.SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = com.example.aerokit.permissions.SmartPermissionManager.qrScannerRequirement,
            results = mapOf(Manifest.permission.CAMERA to granted),
            activity = activity
        )
        cameraSnapshot = updated
        hasCameraPermission = updated.isGrantedOrNotRequired
        if (!granted) {
            statusNotice = if (updated.isPermanentlyDenied) {
                "Camera permission is disabled in Android Settings. Enable it there or scan from gallery photos below."
            } else {
                "Camera permission denied. You can still scan QR codes and barcodes from gallery photos."
            }
        } else {
            cameraError = null
            statusNotice = null
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val updated = com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = com.example.aerokit.permissions.SmartPermissionManager.qrScannerRequirement,
                    activity = activity
                )
                cameraSnapshot = updated
                hasCameraPermission = updated.isGrantedOrNotRequired
                if (!updated.isGrantedOrNotRequired) {
                    torchEnabled = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
            scope.launch(Dispatchers.IO) {
                var bmp: Bitmap? = null
                val (msg, isError) = try {
                    val encoded = QrBarcodeEngine.encodeCodeBitmap(
                        rawPayload = generatorText,
                        symbology = selectedSymbology,
                        errorCorrection = selectedErrorCorrection
                    ).getOrThrow()
                    bmp = encoded
                    val out = context.contentResolver.openOutputStream(destUri)
                        ?: throw IOException("Unable to open destination file.")
                    out.use { stream ->
                        if (!encoded.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                            throw IOException("PNG encoding failed.")
                        }
                    }
                    "${selectedSymbology.label} saved as PNG." to false
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Export failed: ${e.message ?: "Unable to save PNG."}" to true
                } finally {
                    bmp?.recycle()
                }
                withContext(Dispatchers.Main) {
                    exportNoticeIsError = isError
                    exportNotice = msg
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
        val opened = com.example.aerokit.util.isSafeExternalUri(uriString)
        if (opened) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriString.trim())))
            } catch (_: Exception) {
                statusNotice = "No app found to open this link."
            }
        } else {
            statusNotice = "Blocked unsupported link scheme for safety."
        }
    }

    fun sendToGenerator(entry: QrScanEntry) {
        val matched = CodeSymbology.entries.firstOrNull { it.format.name == entry.format }
            ?: CodeSymbology.QR_CODE
        selectedSymbologyName = matched.name
        generatorText = entry.text
        exportNotice = null
        exportNoticeIsError = false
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroChip(
                    label = "Scan Code",
                    selected = activeMode == 0,
                    onClick = { activeMode = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("qr_tab_scan")
                )
                AeroChip(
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
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!hasCameraHardware) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Camera Hardware Unavailable",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "This device has no available camera. Use 'Scan from Photo' below to decode QR or barcode images.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        } else if (!hasCameraPermission) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Camera Access Required for Live Scanning",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Allow camera access to scan QR codes and 1D/2D barcodes in real time, or pick an image from your gallery.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                val openSettingsInstead = cameraSnapshot.isPermanentlyDenied
                                AeroPrimaryButton(
                                    onClick = {
                                        if (permissionNavigator != null) {
                                            permissionNavigator.requestRequirement(
                                                com.example.aerokit.permissions.SmartPermissionManager.qrScannerRequirement
                                            ) {
                                                cameraError = null
                                                statusNotice = null
                                                hasCameraPermission = true
                                            }
                                        } else if (openSettingsInstead) {
                                            com.example.aerokit.permissions.SmartPermissionManager.openAppSettings(context)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    useAccent = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("grant_camera_permission_button")
                                ) {
                                    Text(if (openSettingsInstead) "Open Camera Settings" else "Enable Camera Scanner")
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
                                    color = palette.accent
                                )
                                Text(
                                    text = "Use 'Scan from Photo' below to decode QR or barcode images without a camera.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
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
                                    text = "SCAN PAUSED · CODE CAPTURED",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.accent
                                )
                                AeroSecondaryButton(
                                    onClick = { isScanningActive = true }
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
                                AeroSecondaryButton(
                                    onClick = { torchEnabled = !torchEnabled },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (torchEnabled) "Flash On" else "Flash Off")
                                }
                            }
                            AeroSecondaryButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("qr_scan_from_photo_button")
                            ) {
                                Text("Scan from Photo")
                            }
                        }

                        statusNotice?.let { notice ->
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accent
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

                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        borderColor = palette.accent,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DECODED ${scan.format}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = palette.accent
                                )
                                Text(
                                    text = (summary.detailHint ?: summary.type.label).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
                            }
                            Text(
                                text = scan.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.textPrimary,
                                modifier = Modifier.testTag("qr_decoded_result_text")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AeroPrimaryButton(
                                    onClick = { clipboard.setText(AnnotatedString(scan.text)) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Copy")
                                }
                                when (summary.type) {
                                    ScannedPayloadType.URL -> {
                                        AeroSecondaryButton(
                                            onClick = { openActionUri(scan.text) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Open URL")
                                        }
                                    }
                                    ScannedPayloadType.EMAIL,
                                    ScannedPayloadType.PHONE -> {
                                        AeroSecondaryButton(
                                            onClick = { openActionUri(scan.text) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (summary.type == ScannedPayloadType.EMAIL) "Email" else "Dial")
                                        }
                                    }
                                    else -> {
                                        AeroSecondaryButton(
                                            onClick = { sendToGenerator(scan) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Re-Encode")
                                        }
                                    }
                                }
                                AeroSecondaryButton(
                                    onClick = { shareText(scan.text) },
                                    modifier = Modifier.weight(1f)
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
                    AeroSectionHeader(
                        title = "Recent Scans",
                        count = "${recentScans.size}",
                        trailing = {
                            TextButton(onClick = { recentScans = emptyList() }) {
                                Text("Clear", color = palette.accent)
                            }
                        }
                    )
                }
                items(recentScans, key = { "${it.timestampMillis}-${it.text}" }) { entry ->
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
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
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.accent
                                )
                                Text(
                                    text = entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "COPY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.textPrimary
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
                    exportNoticeIsError = false
                },
                symbology = selectedSymbology,
                onSymbologyChange = { nextFormat ->
                    selectedSymbologyName = nextFormat.name
                    exportNotice = null
                    exportNoticeIsError = false
                    if (nextFormat.validateInput(generatorText) != null || generatorText.isBlank()) {
                        generatorText = nextFormat.samplePayload
                    }
                },
                errorCorrection = selectedErrorCorrection,
                onErrorCorrectionChange = {
                    selectedErrorCorrectionName = it.name
                    exportNotice = null
                    exportNoticeIsError = false
                },
                exportNotice = exportNotice,
                exportNoticeIsError = exportNoticeIsError,
                onExportPngClick = {
                    val prefix = selectedSymbology.name.lowercase()
                    exportCodeLauncher.launch("aerokit_${prefix}_${System.currentTimeMillis()}.png")
                },
                onShareTextClick = { shareText(generatorText) }
            )
        }
    }
}
