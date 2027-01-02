package com.example.ui.tools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.DeveloperLogic
import com.example.data.logic.QrSafetyLogic
import com.example.data.logic.SecureRngLogic
import com.example.data.logic.TextIntegrityLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigInteger
import java.util.concurrent.Executors

@Composable
fun QrSafetyCheckerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("qr_safety_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var hasCamPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var cameraActive by remember { mutableStateOf(false) }
    var manualPayload by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<QrSafetyLogic.SafetyReport?>(null) }
    var showConfirmOpen by remember { mutableStateOf(false) }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamPerm = granted
        if (granted) cameraActive = true else vm.showToast("Camera permission denied", ToastTone.ERROR)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                        ?: return@runCatching null
                    try {
                        DeveloperLogic.decodeBarcodeFromBitmap(bmp)
                    } finally {
                        bmp.recycle()
                    }
                }.getOrNull()
            }
            if (decoded != null) {
                manualPayload = decoded.first
                report = QrSafetyLogic.analyzePayload(decoded.first)
                vm.haptic(14L)
            } else {
                vm.showToast("No QR code found in image", ToastTone.ERROR)
            }
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "Decoded QR payloads are inspected locally and are never opened automatically. Review the full destination and risk warnings before choosing to open anything externally.",
            icon = Icons.Outlined.GppMaybe,
        )

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton(
                    text = if (cameraActive) "Stop Camera" else "Scan QR",
                    icon = if (cameraActive) Icons.Outlined.Close else Icons.Outlined.QrCodeScanner,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = {
                        if (cameraActive) cameraActive = false
                        else if (hasCamPerm) cameraActive = true
                        else camPermLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f),
                )
                AeroButton(
                    text = "Import Image",
                    icon = Icons.Outlined.Upload,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f),
                )
            }

            if (cameraActive && hasCamPerm) {
                val executor = remember { Executors.newSingleThreadExecutor() }
                var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                DisposableEffect(executor) {
                    onDispose {
                        runCatching { providerRef?.unbindAll() }
                        executor.shutdown()
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, c.divider, RoundedCornerShape(14.dp)),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val pv = PreviewView(ctx)
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                if (executor.isShutdown) return@addListener
                                runCatching {
                                    val provider = future.get()
                                    providerRef = provider
                                    val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                                    val reader = MultiFormatReader()
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { ia ->
                                            ia.setAnalyzer(executor) { proxy ->
                                                try {
                                                    val plane = proxy.planes[0]
                                                    val bytes = ByteArray(plane.buffer.remaining())
                                                    plane.buffer.get(bytes)
                                                    val src = PlanarYUVLuminanceSource(bytes, proxy.width, proxy.height, 0, 0, proxy.width, proxy.height, false)
                                                    val res = reader.decode(BinaryBitmap(HybridBinarizer(src)))
                                                    pv.post {
                                                        manualPayload = res.text
                                                        report = QrSafetyLogic.analyzePayload(res.text)
                                                        cameraActive = false
                                                        vm.haptic(18L)
                                                    }
                                                } catch (_: Exception) {
                                                } finally {
                                                    reader.reset()
                                                    proxy.close()
                                                }
                                            }
                                        }
                                    provider.unbindAll()
                                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            pv
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = manualPayload,
                onValueChange = { manualPayload = it },
                label = "Or paste QR payload",
                placeholder = "https://example.com or javascript:...",
                mono = true,
                singleLine = false,
                minLines = 2,
                modifier = Modifier.testTag("qr_safety_input"),
            )
            Spacer(Modifier.height(8.dp))
            AeroButton(
                text = "Analyze Safety",
                variant = AeroButtonVariant.PRIMARY,
                compact = true,
                enabled = manualPayload.isNotBlank(),
                onClick = { report = QrSafetyLogic.analyzePayload(manualPayload) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val current = report
        if (current != null) {
            val isHigh = current.riskLevel == QrSafetyLogic.RiskLevel.HIGH
            val isCaution = current.riskLevel == QrSafetyLogic.RiskLevel.CAUTION
            val badgeTint = if (isHigh || isCaution) c.accent else c.ink
            AeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = current.riskLevel.label,
                        color = badgeTint,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.9.sp,
                    )
                    Text(current.payloadType, color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = current.rawPayload,
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontSize = 11.5.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface2)
                        .padding(10.dp),
                )
                Spacer(Modifier.height(10.dp))
                current.findings.forEach { finding ->
                    Text("• $finding", color = c.muted, fontFamily = AeroSans, fontSize = 12.5.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CopyButton(text = current.rawPayload, label = "Copy", onCopy = { vm.copyText(it, "Payload copied") }, modifier = Modifier.weight(1f))
                    if (current.canOpenExternally) {
                        AeroButton(
                            text = "Open Link…",
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = { showConfirmOpen = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showConfirmOpen && report != null) {
        AlertDialog(
            onDismissRequest = { showConfirmOpen = false },
            containerColor = c.surface,
            title = { Text("Open External Destination?", color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = "Only proceed if you trust this destination:\n\n${report!!.rawPayload}",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.5.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmOpen = false
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(report!!.rawPayload)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure { vm.showToast("No app can handle this link", ToastTone.ERROR) }
                    },
                ) {
                    Text("Open Anyway", color = c.accent, fontFamily = AeroMono)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmOpen = false }) {
                    Text("Cancel", color = c.ink, fontFamily = AeroMono)
                }
            },
        )
    }
}

@Composable
fun SecureDeletionGuideTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("secure_deletion_guide")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    val sections = remember {
        listOf(
            "Why Overwriting Fails on Flash Storage" to
                "Modern Android devices use UFS/eMMC flash memory with wear-leveling and copy-on-write controllers. When an app overwrites a file with zeros, the flash controller typically writes the new blocks to different physical cells, leaving old data untouched until TRIM/garbage collection runs.",
            "Android File Deletion Reality" to
                "Deleting a file through Android's Storage Access Framework or file managers removes its directory entry and marks its blocks reusable. Normal deletion does not physically destroy previous data blocks, and apps must never claim guaranteed shredding.",
            "What Actually Protects Deleted Data" to
                "1. File-Based Encryption (FBE): Enabled by default on modern Android devices. Each device uses hardware-backed keys in the keystore/TEE.\n2. Factory Reset (Crypto-Erase): Destroys the device's encryption keys, rendering all encrypted user data unreadable.\n3. Cloud Trash & Backups: Always empty Google Drive, Photos Trash, and local backups separately.",
            "Recommended Safe Deletion Steps" to
                "• Delete unwanted files normally using Android Files or the originating app.\n• Check Trash / Recently Deleted folders in Gallery and Files apps.\n• Before selling or recycling a device, perform a full Factory Reset from Settings.",
        )
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 12.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "Educational privacy guide. AeroKit does not perform fake 'file shredding' because user-space overwriting cannot guarantee erasure on flash storage.",
            icon = Icons.Outlined.DeleteForever,
        )

        sections.forEach { (title, body) ->
            AeroCard {
                Text(
                    text = title,
                    color = c.ink,
                    fontFamily = AeroSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = body,
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
fun RandomNumberGeneratorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("random_number_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var modeIndex by remember { mutableIntStateOf(0) } // 0=Integer, 1=Hex
    var minText by remember { mutableStateOf("1") }
    var maxText by remember { mutableStateOf("100") }
    var hexBytesText by remember { mutableStateOf("16") }
    var uppercaseHex by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun generate() {
        errorMsg = null
        if (modeIndex == 0) {
            val minVal = minText.trim().toBigIntegerOrNull()
            val maxVal = maxText.trim().toBigIntegerOrNull()
            if (minVal == null || maxVal == null) {
                errorMsg = "Enter valid integer bounds."
                return
            }
            SecureRngLogic.randomIntegerInRange(minVal, maxVal)
                .onSuccess {
                    output = it.toString()
                    vm.haptic(10L)
                }
                .onFailure { errorMsg = it.message }
        } else {
            val count = hexBytesText.trim().toIntOrNull()
            if (count == null) {
                errorMsg = "Enter a byte count between 1 and 512."
                return
            }
            SecureRngLogic.randomHexBytes(count, uppercaseHex)
                .onSuccess {
                    output = it
                    vm.haptic(10L)
                }
                .onFailure { errorMsg = it.message }
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            SegmentedOptionBar(
                options = listOf("Integer", "Hex Bytes"),
                selectedIndex = modeIndex,
                onSelect = {
                    modeIndex = it
                    errorMsg = null
                },
            )
            Spacer(Modifier.height(12.dp))
            if (modeIndex == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AeroTextField(minText, { minText = it }, label = "Min", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(maxText, { maxText = it }, label = "Max", mono = true, modifier = Modifier.weight(1f))
                }
            } else {
                AeroTextField(hexBytesText, { hexBytesText = it }, label = "Byte Length (1–512)", mono = true)
                Spacer(Modifier.height(6.dp))
                ToggleSwitchRow("Uppercase Hex", uppercaseHex, { uppercaseHex = it })
            }
            Spacer(Modifier.height(12.dp))
            AeroButton(
                text = "Generate Secure Value",
                icon = Icons.Outlined.Casino,
                variant = AeroButtonVariant.ACCENT,
                onClick = { generate() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rng_generate_button"),
            )
        }

        if (errorMsg != null) {
            AeroCard { Text(errorMsg!!, color = c.accent, fontFamily = AeroSans, fontSize = 13.sp) }
        }

        if (output.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader(
                    title = "CSPRNG Output",
                    trailing = { CopyButton(text = output, label = "Copy", onCopy = { vm.copyText(it, "Random value copied") }) },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = output,
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (output.length > 24) 13.sp else 24.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface2)
                        .padding(14.dp),
                )
            }
        }
    }
}

@Composable
fun TextIntegrityCheckerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("text_integrity_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var textA by remember { mutableStateOf("") }
    var textB by remember { mutableStateOf("") }
    val report = remember(textA, textB) {
        if (textA.isEmpty() && textB.isEmpty()) null else TextIntegrityLogic.compareTexts(textA, textB)
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            AeroTextField(
                value = textA,
                onValueChange = { textA = it },
                label = "Text A",
                placeholder = "Paste original text…",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.testTag("text_integrity_a"),
            )
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = textB,
                onValueChange = { textB = it },
                label = "Text B",
                placeholder = "Paste text to verify…",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.testTag("text_integrity_b"),
            )
        }

        if (report != null) {
            val tint = if (report.isMatch) c.ink else c.accent
            AeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (report.isMatch) "EXACT MATCH" else "MISMATCH",
                        color = tint,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                    )
                    CopyButton(text = report.toReportText(), label = "Copy Report", onCopy = { vm.copyText(it, "Integrity report copied") })
                }
                Spacer(Modifier.height(10.dp))
                ImageMetricTile("Text A SHA-256 (${report.charsA} chars)", report.hashA, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Text B SHA-256 (${report.charsB} chars)", report.hashB, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
