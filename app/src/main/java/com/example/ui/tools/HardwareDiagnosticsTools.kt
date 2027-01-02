package com.example.ui.tools

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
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
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private data class CameraHardwareInfo(
    val id: String,
    val facingLabel: String,
    val isFront: Boolean,
    val hasFlash: Boolean,
    val maxPhotoSize: String,
    val megapixels: String,
    val topResolutions: List<String>,
    val supportsAf: Boolean,
)

@Composable
fun CameraTesterTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("camera_tester")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = AeroTheme.colors

    var hasCamPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var cameras by remember { mutableStateOf<List<CameraHardwareInfo>>(emptyList()) }
    var selectedCameraIndex by remember { mutableIntStateOf(0) }
    var previewActive by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var activeCameraRef by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(Unit) {
        cameras = enumerateCameras(context)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamPerm = granted
        if (granted) previewActive = true
        else vm.showToast("Camera permission is required for live preview", ToastTone.ERROR)
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        if (cameras.isEmpty()) {
            AeroEmptyState(
                icon = Icons.Outlined.CameraAlt,
                title = "No cameras reported",
                message = "This device does not expose any Camera2 hardware devices.",
            )
        } else {
            val active = cameras[selectedCameraIndex.coerceIn(0, cameras.lastIndex)]
            AeroCard {
                AeroSectionHeader(title = "Detected Cameras", count = "${cameras.size}")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    cameras.forEachIndexed { idx, cam ->
                        AeroChip(
                            label = "${cam.facingLabel} #${cam.id}",
                            selected = idx == selectedCameraIndex,
                            onClick = {
                                selectedCameraIndex = idx
                                torchEnabled = false
                            },
                            modifier = Modifier.testTag("camera_chip_${cam.id}"),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Max Output", active.maxPhotoSize, modifier = Modifier.weight(1f))
                    ImageMetricTile("Resolution", active.megapixels, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Flash / Torch", if (active.hasFlash) "Supported" else "None", modifier = Modifier.weight(1f))
                    ImageMetricTile("Autofocus", if (active.supportsAf) "Supported" else "Fixed", modifier = Modifier.weight(1f))
                }
            }

            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AeroButton(
                        text = if (previewActive) "Stop Preview" else "Start Preview",
                        icon = if (previewActive) Icons.Outlined.Close else Icons.Outlined.CameraAlt,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = {
                            if (previewActive) {
                                previewActive = false
                                torchEnabled = false
                            } else if (hasCamPerm) {
                                previewActive = true
                            } else {
                                permLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("camera_preview_toggle"),
                    )
                    if (previewActive && active.hasFlash) {
                        AeroButton(
                            text = if (torchEnabled) "Flash Off" else "Flash On",
                            icon = if (torchEnabled) Icons.Outlined.FlashlightOff else Icons.Outlined.FlashlightOn,
                            variant = AeroButtonVariant.SECONDARY,
                            onClick = {
                                val next = !torchEnabled
                                runCatching { activeCameraRef?.cameraControl?.enableTorch(next) }
                                torchEnabled = next
                            },
                            modifier = Modifier.testTag("camera_torch_toggle"),
                        )
                    }
                }

                if (previewActive && hasCamPerm) {
                    var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                    DisposableEffect(active.id, lifecycleOwner) {
                        onDispose {
                            runCatching {
                                activeCameraRef?.cameraControl?.enableTorch(false)
                                providerRef?.unbindAll()
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, c.divider, RoundedCornerShape(14.dp)),
                    ) {
                        key(active.id) {
                            AndroidView(
                                factory = { ctx ->
                                    val pv = PreviewView(ctx)
                                    previewViewRef = pv
                                    val future = ProcessCameraProvider.getInstance(ctx)
                                    future.addListener({
                                        runCatching {
                                            val provider = future.get()
                                            providerRef = provider
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = pv.surfaceProvider
                                            }
                                            val selector = if (active.isFront) {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            }
                                            provider.unbindAll()
                                            activeCameraRef = provider.bindToLifecycle(lifecycleOwner, selector, preview)
                                        }.onFailure {
                                            vm.showToast("Unable to start camera preview", ToastTone.ERROR)
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                    pv
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    if (active.supportsAf) {
                        Spacer(Modifier.height(10.dp))
                        AeroButton(
                            text = "Trigger Center Autofocus",
                            icon = Icons.Outlined.CenterFocusStrong,
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = {
                                val pv = previewViewRef ?: return@AeroButton
                                val point = pv.meteringPointFactory.createPoint(0.5f, 0.5f)
                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                runCatching { activeCameraRef?.cameraControl?.startFocusAndMetering(action) }
                                vm.haptic(10L)
                                vm.showToast("Autofocus triggered", ToastTone.DEFAULT)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("camera_af_button"),
                        )
                    }
                }
            }

            AeroCard {
                AeroSectionHeader(title = "Top Supported JPEG Resolutions", count = "${active.topResolutions.size}")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    active.topResolutions.forEach { res ->
                        Text(
                            text = res,
                            color = c.ink,
                            fontFamily = AeroMono,
                            fontSize = 11.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surface2)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun enumerateCameras(context: Context): List<CameraHardwareInfo> {
    val cm = context.getSystemService(CameraManager::class.java) ?: return emptyList()
    return runCatching {
        cm.cameraIdList.mapNotNull { id ->
            runCatching {
                val chars = cm.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val facingLabel = when (facing) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                    CameraCharacteristics.LENS_FACING_BACK -> "Rear"
                    else -> "External"
                }
                val flash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val sizes = map?.getOutputSizes(ImageFormat.JPEG).orEmpty()
                    .sortedByDescending { it.width.toLong() * it.height.toLong() }
                val max = sizes.firstOrNull()
                val mp = if (max != null) {
                    "%.1f MP".format((max.width.toLong() * max.height.toLong()) / 1_000_000.0)
                } else "Unknown"
                val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
                val supportsAf = afModes.any { it != CameraCharacteristics.CONTROL_AF_MODE_OFF }

                CameraHardwareInfo(
                    id = id,
                    facingLabel = facingLabel,
                    isFront = facing == CameraCharacteristics.LENS_FACING_FRONT,
                    hasFlash = flash,
                    maxPhotoSize = max?.let { "${it.width}×${it.height}" } ?: "Unknown",
                    megapixels = mp,
                    topResolutions = sizes.take(8).map { "${it.width} × ${it.height}" },
                    supportsAf = supportsAf,
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())
}

private data class ActiveTouchPoint(val id: Int, val x: Float, val y: Float)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MultiTouchTesterTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("multi_touch_tester")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var points by remember { mutableStateOf<List<ActiveTouchPoint>>(emptyList()) }
    var maxSimultaneous by remember { mutableIntStateOf(0) }
    var totalContacts by remember { mutableIntStateOf(0) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 12.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 2.dp,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ImageMetricTile("Active", "${points.size}", modifier = Modifier.weight(1f))
            ImageMetricTile("Max Seen", "$maxSimultaneous", modifier = Modifier.weight(1f))
            ImageMetricTile("Contacts", "$totalContacts", modifier = Modifier.weight(1f))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.divider, RoundedCornerShape(16.dp))
                .pointerInteropFilter { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> totalContacts++
                    }
                    if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        points = emptyList()
                    } else {
                        val list = ArrayList<ActiveTouchPoint>(event.pointerCount)
                        for (i in 0 until event.pointerCount) {
                            list.add(
                                ActiveTouchPoint(
                                    id = event.getPointerId(i),
                                    x = event.getX(i),
                                    y = event.getY(i),
                                ),
                            )
                        }
                        points = list
                        if (list.size > maxSimultaneous) maxSimultaneous = list.size
                    }
                    true
                }
                .testTag("multitouch_canvas"),
        ) {
            if (points.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = "Touch canvas",
                        tint = c.muted,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Touch and hold with multiple fingers",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 13.5.sp,
                    )
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                points.forEachIndexed { idx, pt ->
                    val center = Offset(pt.x, pt.y)
                    val color = if (idx == 0) c.accent else c.ink
                    drawLine(color = color.copy(alpha = 0.25f), start = Offset(0f, pt.y), end = Offset(size.width, pt.y), strokeWidth = 1.dp.toPx())
                    drawLine(color = color.copy(alpha = 0.25f), start = Offset(pt.x, 0f), end = Offset(pt.x, size.height), strokeWidth = 1.dp.toPx())
                    drawCircle(color = color.copy(alpha = 0.16f), radius = 34.dp.toPx(), center = center)
                    drawCircle(color = color, radius = 28.dp.toPx(), center = center, style = Stroke(width = 2.dp.toPx()))
                    drawCircle(color = color, radius = 5.dp.toPx(), center = center)
                }
            }
        }

        if (points.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader(title = "Live Pointer Coordinates", count = "${points.size}")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    points.forEach { pt ->
                        Text(
                            text = "Pointer #${pt.id}  ·  X: ${pt.x.roundToInt()} px  ·  Y: ${pt.y.roundToInt()} px",
                            color = c.ink,
                            fontFamily = AeroMono,
                            fontSize = 11.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surface2)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        AeroButton(
            text = "Reset Statistics",
            variant = AeroButtonVariant.SECONDARY,
            onClick = {
                points = emptyList()
                maxSimultaneous = 0
                totalContacts = 0
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("multitouch_reset_button"),
        )
    }
}
