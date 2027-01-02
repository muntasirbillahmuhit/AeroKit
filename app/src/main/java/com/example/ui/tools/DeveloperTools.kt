package com.example.ui.tools

import com.example.data.AeroMimeTypes

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.data.logic.DeveloperLogic
import com.example.data.logic.PasswordConfig
import com.example.data.logic.QrSafetyLogic
import com.example.data.logic.WifiQrLogic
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
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun JsonFormatterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("json_formatter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var indent by remember { mutableIntStateOf(2) }
    var minified by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AeroSession.consumeHandoff("json_formatter")?.let { input = it.text }
    }

    val (output, error) = remember(input, indent, minified) { DeveloperLogic.formatJson(input, indent, minified) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AeroChip("2 Spaces", !minified && indent == 2, { minified = false; indent = 2 })
            AeroChip("4 Spaces", !minified && indent == 4, { minified = false; indent = 4 })
            AeroChip("Minify", minified, { minified = true })
        }

        AeroCard {
            AeroTextField(value = input, onValueChange = { input = it }, label = "Input JSON", singleLine = false, minLines = 6, mono = true)
            Spacer(Modifier.height(8.dp))
            AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = { input = "" })
        }

        AeroCard {
            AeroSectionHeader(
                title = "Output",
                count = when {
                    input.isBlank() -> "Idle"
                    error != null -> "Invalid"
                    else -> "Valid JSON"
                },
                highlightCount = error != null,
            )
            Spacer(Modifier.height(8.dp))
            if (error != null) {
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.accent.copy(alpha = 0.1f)).border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(12.dp)) {
                    Text(error, color = c.accent, fontFamily = AeroMono, fontSize = 12.sp)
                }
            } else {
                Text(output.ifEmpty { "—" }, color = c.ink, fontFamily = AeroMono, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyButton(text = output, onCopy = { vm.copyText(it) })
                AeroButton("Replace Input", variant = AeroButtonVariant.SECONDARY, compact = true, enabled = output.isNotEmpty(), onClick = { input = output })
            }
        }
    }
}

@Composable
fun QrGeneratorTool(vm: AeroViewModel, initialTab: String? = null) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("qr_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "wifi") 1 else 0) }
    var payload by remember { mutableStateOf("") }
    var ssid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var wifiSecurity by remember { mutableStateOf(WifiQrLogic.SecurityType.WPA) }
    var wifiHidden by remember { mutableStateOf(false) }

    val spec = remember { DeveloperLogic.BARCODE_SYMBOLOGIES.first() }
    val wifiPayloadRes = remember(ssid, wifiPassword, wifiSecurity, wifiHidden) {
        if (ssid.isBlank()) null else WifiQrLogic.buildPayload(ssid, wifiPassword, wifiSecurity, wifiHidden)
    }
    val effectivePayload = if (activeTab == 0) payload else wifiPayloadRes?.getOrNull().orEmpty()
    var rendered by remember { mutableStateOf<Result<Bitmap>?>(null) }

    LaunchedEffect(Unit) {
        AeroSession.consumeHandoff("qr_generator")?.let {
            payload = it.text
            activeTab = 0
        }
    }

    LaunchedEffect(spec, effectivePayload) {
        rendered = if (effectivePayload.isBlank()) null
        else withContext(Dispatchers.Default) { DeveloperLogic.renderBarcodeBitmap(spec, effectivePayload) }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PNG)) { uri ->
        val bmp = rendered?.getOrNull() ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        ?: error("Unable to open output stream")
                }
                vm.showToast(if (activeTab == 1) "Saved Wi-Fi QR PNG" else "Saved ${spec.label} PNG", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save PNG", ToastTone.ERROR) }
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        SegmentedOptionBar(
            options = listOf("Text / URL", "Wi-Fi"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.testTag("qr_generator_mode_tabs"),
        )

        if (activeTab == 0) {
            AeroCard {
                AeroTextField(value = payload, onValueChange = { payload = it }, label = "QR Code Content", placeholder = spec.hint, singleLine = false, minLines = 3, mono = true)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroButton("Export PNG", icon = Icons.Outlined.Download, variant = AeroButtonVariant.ACCENT, compact = true, enabled = rendered?.isSuccess == true, onClick = {
                        saveLauncher.launch("aerokit_qrcode.png")
                    })
                    if (payload.isNotEmpty()) {
                        AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = { payload = "" })
                    }
                }
            }
        } else {
            ToolInfoBanner(
                text = "Wi-Fi credentials stay strictly local on your device and are never logged or transmitted.",
                icon = Icons.Outlined.WifiPassword,
            )
            AeroCard {
                AeroTextField(ssid, { ssid = it }, label = "Network Name (SSID)", placeholder = "MyHomeWiFi", modifier = Modifier.testTag("wifi_qr_ssid"))
                Spacer(Modifier.height(10.dp))
                val types = WifiQrLogic.SecurityType.entries
                SegmentedOptionBar(
                    options = listOf("WPA/WPA2/3", "WEP", "Open"),
                    selectedIndex = types.indexOf(wifiSecurity),
                    onSelect = { wifiSecurity = types[it] },
                )
                if (wifiSecurity != WifiQrLogic.SecurityType.NONE) {
                    Spacer(Modifier.height(10.dp))
                    AeroTextField(wifiPassword, { wifiPassword = it }, label = "Password", placeholder = "Network password…", mono = true)
                }
                Spacer(Modifier.height(6.dp))
                ToggleSwitchRow("Hidden Network", wifiHidden, { wifiHidden = it })
                Spacer(Modifier.height(10.dp))
                AeroButton(
                    text = "Export PNG",
                    icon = Icons.Outlined.Download,
                    variant = AeroButtonVariant.ACCENT,
                    compact = true,
                    enabled = rendered?.isSuccess == true,
                    onClick = { saveLauncher.launch("aerokit_wifi_qr.png") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            wifiPayloadRes?.onFailure { err ->
                AeroCard { Text(err.message ?: "Invalid Wi-Fi configuration", color = c.accent, fontFamily = AeroSans, fontSize = 13.sp) }
            }
        }

        rendered?.let { cur ->
            AeroCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    if (cur.isFailure) {
                        Text(cur.exceptionOrNull()?.message ?: "Unable to generate QR code", color = c.accent, fontFamily = AeroMono, fontSize = 12.sp)
                    } else {
                        val bmp = cur.getOrThrow()
                        Box(modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, c.divider, RoundedCornerShape(12.dp)).padding(12.dp)) {
                            Image(bmp.asImageBitmap(), contentDescription = if (activeTab == 1) "Wi-Fi QR code" else "QR code", contentScale = ContentScale.Fit, modifier = Modifier.heightIn(max = 260.dp).fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QrScannerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val tool = remember { ToolRegistry.toolById("qr_scanner")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var hasCamPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var cameraActive by remember { mutableStateOf(false) }
    var manualPayload by remember { mutableStateOf("") }
    var scanned by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showConfirmOpen by remember { mutableStateOf(false) }

    val safetyReport = remember(scanned) {
        scanned?.first?.let { QrSafetyLogic.analyzePayload(it) }
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamPerm = granted
        if (granted) cameraActive = true else vm.showToast("Camera permission denied", ToastTone.ERROR)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                    var sample = 1
                    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                        ?: return@withContext null
                    try {
                        DeveloperLogic.decodeBarcodeFromBitmap(bmp)
                    } finally {
                        bmp.recycle()
                    }
                }
            }.onSuccess { result ->
                if (result != null) {
                    manualPayload = result.first
                    scanned = result
                    vm.haptic(14L)
                    vm.showToast("Decoded ${result.second}", ToastTone.OK)
                } else {
                    vm.showToast("No QR or barcode found in image", ToastTone.ERROR)
                }
            }.onFailure { vm.showToast("Unable to scan image", ToastTone.ERROR) }
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        ToolInfoBanner(
            text = "Decoded QR payloads are inspected locally for risky schemes and never opened automatically. Always confirm before opening any external link.",
            icon = Icons.Outlined.GppMaybe,
        )

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton(
                    text = if (cameraActive) "Stop Camera" else "Live Camera Scan",
                    icon = if (cameraActive) Icons.Outlined.Close else Icons.Outlined.QrCodeScanner,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = {
                        if (cameraActive) cameraActive = false
                        else if (hasCamPerm) cameraActive = true
                        else camPermLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f),
                )
                AeroButton("Scan Photo", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, modifier = Modifier.weight(1f))
            }

            if (cameraActive && hasCamPerm) {
                val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                val disposedRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
                DisposableEffect(cameraExecutor) {
                    onDispose {
                        disposedRef.set(true)
                        runCatching { cameraProviderRef?.unbindAll() }
                        cameraExecutor.shutdown()
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, c.divider, RoundedCornerShape(14.dp))) {
                    AndroidView(
                        factory = { context ->
                            val previewView = PreviewView(context)
                            val future = ProcessCameraProvider.getInstance(context)
                            future.addListener({
                                if (disposedRef.get() || cameraExecutor.isShutdown) return@addListener
                                runCatching {
                                    val provider = future.get()
                                    cameraProviderRef = provider
                                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                                    val reader = MultiFormatReader()
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { ia ->
                                            ia.setAnalyzer(cameraExecutor) { proxy ->
                                                try {
                                                    if (disposedRef.get()) return@setAnalyzer
                                                    val plane = proxy.planes[0]
                                                    val bytes = ByteArray(plane.buffer.remaining())
                                                    plane.buffer.get(bytes)
                                                    val source = PlanarYUVLuminanceSource(bytes, proxy.width, proxy.height, 0, 0, proxy.width, proxy.height, false)
                                                    val res = reader.decode(BinaryBitmap(HybridBinarizer(source)))
                                                    previewView.post {
                                                        if (disposedRef.get()) return@post
                                                        manualPayload = res.text
                                                        scanned = res.text to res.barcodeFormat.name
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
                            }, ContextCompat.getMainExecutor(context))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            AeroTextField(
                value = manualPayload,
                onValueChange = { manualPayload = it },
                label = "Or paste QR payload to inspect",
                placeholder = "https://example.com or javascript:…",
                mono = true,
                singleLine = false,
                minLines = 2,
                modifier = Modifier.testTag("qr_safety_input"),
            )
            Spacer(Modifier.height(8.dp))
            AeroButton(
                text = "Inspect Safety",
                variant = AeroButtonVariant.PRIMARY,
                compact = true,
                enabled = manualPayload.isNotBlank(),
                onClick = {
                    scanned = manualPayload to "MANUAL"
                    vm.haptic(10L)
                },
                modifier = Modifier.fillMaxWidth().testTag("qr_safety_inspect_button"),
            )
        }

        scanned?.let { (text, fmt) ->
            val cls = DeveloperLogic.classifyScannedPayload(text, fmt)
            val report = safetyReport
            val isRisky = report != null && (report.riskLevel == QrSafetyLogic.RiskLevel.HIGH || report.riskLevel == QrSafetyLogic.RiskLevel.CAUTION)
            AeroCard {
                AeroSectionHeader(cls.type, count = fmt)
                if (report != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isRisky) c.accent.copy(alpha = 0.1f) else c.surface2)
                            .border(1.dp, if (isRisky) c.accent.copy(alpha = 0.4f) else c.divider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("qr_safety_badge"),
                    ) {
                        Text(
                            text = report.riskLevel.label,
                            color = if (isRisky) c.accent else c.ink,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.8.sp,
                        )
                        Text(report.payloadType, color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    report.findings.forEach { finding ->
                        Text("• $finding", color = c.muted, fontFamily = AeroSans, fontSize = 12.5.sp)
                    }
                }
                cls.detailHint?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = c.muted, fontFamily = AeroMono, fontSize = 11.5.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = text,
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface2)
                        .padding(10.dp),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    CopyButton(text = text, onCopy = { vm.copyText(it) })
                    if (report?.canOpenExternally == true) {
                        AeroButton(
                            text = "Open Link…",
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = { showConfirmOpen = true },
                            modifier = Modifier.testTag("qr_open_link_confirm_trigger"),
                        )
                    }
                    if (AeroSession.looksLikeJson(text)) {
                        AeroButton("Open in JSON", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = {
                            AeroSession.publishHandoff(ToolHandoffPayload("json_formatter", text))
                            vm.openTool("json_formatter")
                        })
                    }
                    AeroButton("Save as Note", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = {
                        AeroSession.publishHandoff(ToolHandoffPayload("quick_notes", text, "Scanned ${cls.type}"))
                        vm.openTool("quick_notes")
                    })
                }
            }
        }
    }

    if (showConfirmOpen && safetyReport != null) {
        AlertDialog(
            onDismissRequest = { showConfirmOpen = false },
            containerColor = c.surface,
            title = { Text("Open External Destination?", color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = "Only proceed if you trust this destination:\n\n${safetyReport.rawPayload}",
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
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safetyReport.rawPayload)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
fun PasswordGeneratorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("password_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var config by remember { mutableStateOf(PasswordConfig()) }
    var result by remember { mutableStateOf(DeveloperLogic.generatePassword(PasswordConfig())) }
    val (password, strength) = result

    fun regen(next: PasswordConfig = config) {
        config = next
        result = DeveloperLogic.generatePassword(next)
        vm.haptic(8L)
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        AeroCard {
            Text(password, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(c.surface2)) {
                val barColor = if (strength.entropyBits < 56) c.accent else if (strength.entropyBits < 76) c.warn else c.ok
                Box(modifier = Modifier.fillMaxWidth(strength.progress).fillMaxHeight().background(barColor))
            }
            Spacer(Modifier.height(6.dp))
            Text("${strength.level} · ${strength.entropyBits.roundToInt()} bits entropy", color = c.muted, fontFamily = AeroMono, fontSize = 11.5.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton("Regenerate", icon = Icons.Outlined.Refresh, variant = AeroButtonVariant.ACCENT, onClick = { regen() }, modifier = Modifier.weight(1f))
                CopyButton(text = password, onCopy = { vm.copyText(it) }, label = "Copy")
            }
        }

        AeroCard {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("LENGTH", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                Text("${config.length}", color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Slider(
                value = config.length.toFloat(),
                onValueChange = { regen(config.copy(length = it.roundToInt())) },
                valueRange = 4f..64f,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent),
            )
            ToggleSwitchRow("Uppercase (A–Z)", config.includeUppercase, { regen(config.copy(includeUppercase = it)) })
            HorizontalDivider(color = c.divider)
            ToggleSwitchRow("Lowercase (a–z)", config.includeLowercase, { regen(config.copy(includeLowercase = it)) })
            HorizontalDivider(color = c.divider)
            ToggleSwitchRow("Digits (0–9)", config.includeDigits, { regen(config.copy(includeDigits = it)) })
            HorizontalDivider(color = c.divider)
            ToggleSwitchRow("Symbols", config.includeSymbols, { regen(config.copy(includeSymbols = it)) })
            HorizontalDivider(color = c.divider)
            ToggleSwitchRow("Exclude ambiguous (0, O, 1, l, I)", config.excludeAmbiguous, { regen(config.copy(excludeAmbiguous = it)) })
        }
    }
}

@Composable
fun UuidGeneratorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("uuid_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var count by remember { mutableIntStateOf(5) }
    var upper by remember { mutableStateOf(false) }
    var noHyphen by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf(DeveloperLogic.generateUuids(5, false, false)) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)
        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 25).forEach { n -> AeroChip("$n", count == n, { count = n; output = DeveloperLogic.generateUuids(n, upper, noHyphen) }) }
            }
            Spacer(Modifier.height(8.dp))
            ToggleSwitchRow("Uppercase", upper, { upper = it; output = DeveloperLogic.generateUuids(count, it, noHyphen) })
            HorizontalDivider(color = c.divider)
            ToggleSwitchRow("Remove hyphens", noHyphen, { noHyphen = it; output = DeveloperLogic.generateUuids(count, upper, it) })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton("Generate", icon = Icons.Outlined.Refresh, variant = AeroButtonVariant.ACCENT, onClick = { output = DeveloperLogic.generateUuids(count, upper, noHyphen) })
                CopyButton(text = output, onCopy = { vm.copyText(it) })
            }
        }
        AeroCard {
            Text(output, color = c.ink, fontFamily = AeroMono, fontSize = 12.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
fun TimestampConverterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("timestamp_converter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf((System.currentTimeMillis() / 1000L).toString()) }
    val out = remember(input) { DeveloperLogic.parseEpochTimestamp(input) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)
        AeroCard {
            AeroTextField(value = input, onValueChange = { input = it }, label = "Unix Epoch (sec or ms)", mono = true)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton("Now (sec)", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { input = (System.currentTimeMillis() / 1000L).toString() })
                AeroButton("Now (ms)", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { input = System.currentTimeMillis().toString() })
            }
        }
        AeroCard {
            if (out.error != null) Text(out.error, color = c.accent, fontFamily = AeroMono, fontSize = 12.sp)
            else {
                Text("DETECTED: ${out.unitDetected.uppercase()}", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Spacer(Modifier.height(8.dp))
                Text("UTC (ISO 8601)", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Text(out.utc, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text("LOCAL TIME", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Text(out.local, color = c.ink, fontFamily = AeroMono, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CopyButton(text = out.utc, onCopy = { vm.copyText(it) }, label = "Copy ISO")
                    CopyButton(text = out.millis.toString(), onCopy = { vm.copyText(it) }, label = "Copy ms")
                }
            }
        }
    }
}

@Composable
fun Base64EncoderTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("base64_encoder")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var decodeMode by remember { mutableStateOf(false) }
    var urlSafe by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    val (output, error) = remember(input, decodeMode, urlSafe) { DeveloperLogic.transformBase64(input, decodeMode, urlSafe) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AeroChip("Encode", !decodeMode, { decodeMode = false })
            AeroChip("Decode", decodeMode, { decodeMode = true })
            AeroChip("URL-Safe", urlSafe, { urlSafe = !urlSafe })
        }
        AeroCard {
            AeroTextField(value = input, onValueChange = { input = it }, label = if (decodeMode) "Base64 Input" else "Plain Text Input", singleLine = false, minLines = 4, mono = true)
        }
        AeroCard {
            AeroSectionHeader("Output")
            Spacer(Modifier.height(8.dp))
            if (error != null) Text(error, color = c.accent, fontFamily = AeroMono, fontSize = 12.sp)
            else Text(output.ifEmpty { "—" }, color = c.ink, fontFamily = AeroMono, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            CopyButton(text = output, onCopy = { vm.copyText(it) })
        }
    }
}
