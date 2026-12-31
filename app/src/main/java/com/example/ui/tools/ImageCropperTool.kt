package com.example.ui.tools

import com.example.data.AeroMimeTypes

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun computeCropRect(
    imgW: Int,
    imgH: Int,
    targetAspect: Float?,
    panX: Float,
    panY: Float,
): Rect {
    val safeW = max(1, imgW).toFloat()
    val safeH = max(1, imgH).toFloat()
    val target = targetAspect ?: (safeW / safeH)
    val current = safeW / safeH
    val cropW: Float
    val cropH: Float
    if (current > target) {
        cropH = safeH
        cropW = min(safeW, safeH * target)
    } else {
        cropW = safeW
        cropH = min(safeH, safeW / target)
    }
    val maxX = (safeW - cropW).coerceAtLeast(0f)
    val maxY = (safeH - cropH).coerceAtLeast(0f)
    val left = (maxX * panX.coerceIn(0f, 1f)).coerceIn(0f, maxX)
    val top = (maxY * panY.coerceIn(0f, 1f)).coerceIn(0f, maxY)
    return Rect(left, top, left + cropW, top + cropH)
}

@Composable
fun ImageCropperTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("image_cropper")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    val ratios = remember {
        listOf(
            "Original" to null,
            "1:1" to 1f,
            "4:3" to 4f / 3f,
            "16:9" to 16f / 9f,
            "3:4" to 3f / 4f,
            "9:16" to 9f / 16f,
        )
    }

    var loaded by remember { mutableStateOf<LoadedImage?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var selectedRatio by remember { mutableStateOf("1:1") }
    var panX by remember { mutableFloatStateOf(0.5f) }
    var panY by remember { mutableFloatStateOf(0.5f) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }

    val targetAspect = ratios.find { it.first == selectedRatio }?.second
    val transformedBmp = remember(loaded?.bitmap, rotationDeg, flipH, flipV) {
        loaded?.bitmap?.let { applyImageTransform(it, rotationDeg, flipH, flipV) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val result = withContext(Dispatchers.IO) { loadImageFromUri(ctx, uri) }
            isLoading = false
            if (result != null) {
                loaded = result
                panX = 0.5f
                panY = 0.5f
                rotationDeg = 0
                flipH = false
                flipV = false
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PNG)) { uri ->
        val bmp = transformedBmp ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        val rect = computeCropRect(bmp.width, bmp.height, targetAspect, panX, panY)
        scope.launch {
            isSaving = true
            runCatching {
                withContext(Dispatchers.IO) {
                    val x = rect.left.roundToInt().coerceIn(0, bmp.width - 1)
                    val y = rect.top.roundToInt().coerceIn(0, bmp.height - 1)
                    val cw = rect.width.roundToInt().coerceIn(1, bmp.width - x)
                    val ch = rect.height.roundToInt().coerceIn(1, bmp.height - y)
                    val out = Bitmap.createBitmap(bmp, x, y, cw, ch)
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            ?: error("Unable to open destination file")
                    } finally {
                        if (out !== bmp) out.recycle()
                    }
                }
                vm.showToast("Cropped image saved", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save image", ToastTone.ERROR) }
            isSaving = false
        }
    }

    val openPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        val current = loaded
        val bmp = transformedBmp
        if (current == null || bmp == null) {
            ImageUploadArea(
                subtitle = "Pick a photo to crop, rotate, and flip",
                isLoading = isLoading,
                onClick = openPicker,
            )
            ImageSettingsCard(title = "Precision Cropping") {
                Text(
                    "Choose an aspect ratio, rotate or flip as needed, drag the highlighted crop frame directly on the photo, and save a crisp lossless PNG.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            val cropRect = remember(bmp, targetAspect, panX, panY) {
                computeCropRect(bmp.width, bmp.height, targetAspect, panX, panY)
            }
            val outW = cropRect.width.roundToInt().coerceIn(1, bmp.width)
            val outH = cropRect.height.roundToInt().coerceIn(1, bmp.height)
            val imgRatio = (bmp.width.toFloat() / max(1, bmp.height).toFloat()).coerceIn(0.4f, 2.5f)

            SelectedImageBar(
                name = current.displayName,
                width = bmp.width,
                height = bmp.height,
                fileSizeBytes = current.fileSizeBytes,
                onReplace = openPicker,
                onRemove = {
                    loaded = null
                    rotationDeg = 0
                    flipH = false
                    flipV = false
                },
            )

            ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Text(
                        text = "DRAG FRAME TO ADJUST",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                    )
                    AeroButton(
                        text = "Center",
                        variant = AeroButtonVariant.GHOST,
                        compact = true,
                        onClick = {
                            panX = 0.5f
                            panY = 0.5f
                        },
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
                        .background(c.bg),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(imgRatio)
                            .heightIn(max = 340.dp)
                            .pointerInput(bmp, targetAspect) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val slackX = (bmp.width - cropRect.width).coerceAtLeast(0f)
                                    val slackY = (bmp.height - cropRect.height).coerceAtLeast(0f)
                                    if (slackX > 1f && size.width > 0) {
                                        val normDx = dragAmount.x / (size.width * (slackX / bmp.width))
                                        panX = (panX + normDx).coerceIn(0f, 1f)
                                    }
                                    if (slackY > 1f && size.height > 0) {
                                        val normDy = dragAmount.y / (size.height * (slackY / bmp.height))
                                        panY = (panY + normDy).coerceIn(0f, 1f)
                                    }
                                }
                            },
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Crop workspace",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                        val accentColor = c.accent
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sx = size.width / bmp.width
                            val sy = size.height / bmp.height
                            val l = cropRect.left * sx
                            val t = cropRect.top * sy
                            val r = cropRect.right * sx
                            val b = cropRect.bottom * sy
                            val scrim = Color.Black.copy(alpha = 0.52f)
                            if (t > 0f) drawRect(scrim, Offset.Zero, Size(size.width, t))
                            if (b < size.height) drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                            if (l > 0f) drawRect(scrim, Offset(0f, t), Size(l, b - t))
                            if (r < size.width) drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

                            val gridColor = Color.White.copy(alpha = 0.42f)
                            val w = r - l
                            val h = b - t
                            val gridStroke = 1.dp.toPx()
                            for (i in 1..2) {
                                val gx = l + w * i / 3f
                                val gy = t + h * i / 3f
                                drawLine(gridColor, Offset(gx, t), Offset(gx, b), gridStroke)
                                drawLine(gridColor, Offset(l, gy), Offset(r, gy), gridStroke)
                            }
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                            val handleLen = min(22.dp.toPx(), min(w, h) * 0.26f)
                            val handleW = 3.5.dp.toPx()
                            drawLine(accentColor, Offset(l, t), Offset(l + handleLen, t), handleW)
                            drawLine(accentColor, Offset(l, t), Offset(l, t + handleLen), handleW)
                            drawLine(accentColor, Offset(r - handleLen, t), Offset(r, t), handleW)
                            drawLine(accentColor, Offset(r, t), Offset(r, t + handleLen), handleW)
                            drawLine(accentColor, Offset(l, b - handleLen), Offset(l, b), handleW)
                            drawLine(accentColor, Offset(l, b), Offset(l + handleLen, b), handleW)
                            drawLine(accentColor, Offset(r - handleLen, b), Offset(r, b), handleW)
                            drawLine(accentColor, Offset(r, b - handleLen), Offset(r, b), handleW)
                        }
                    }
                }
            }

            ImageSettingsCard(title = "Aspect Ratio & Transform", count = "$outW × $outH px") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ratios.forEach { (label, _) ->
                        AeroChip(
                            label = label,
                            selected = selectedRatio == label,
                            onClick = {
                                selectedRatio = label
                                panX = 0.5f
                                panY = 0.5f
                            },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageTransformButton(
                        label = "Rotate L",
                        icon = Icons.AutoMirrored.Outlined.RotateLeft,
                        onClick = {
                            rotationDeg = (rotationDeg - 90) % 360
                            panX = 0.5f
                            panY = 0.5f
                        },
                        modifier = Modifier.weight(1f).testTag("crop_rotate_left_button"),
                    )
                    ImageTransformButton(
                        label = "Rotate R",
                        icon = Icons.AutoMirrored.Outlined.RotateRight,
                        onClick = {
                            rotationDeg = (rotationDeg + 90) % 360
                            panX = 0.5f
                            panY = 0.5f
                        },
                        modifier = Modifier.weight(1f).testTag("crop_rotate_right_button"),
                    )
                    ImageTransformButton(
                        label = "Flip H",
                        icon = Icons.Outlined.Flip,
                        active = flipH,
                        onClick = {
                            flipH = !flipH
                            panX = 0.5f
                            panY = 0.5f
                        },
                        modifier = Modifier.weight(1f).testTag("crop_flip_h_button"),
                    )
                    ImageTransformButton(
                        label = "Flip V",
                        icon = Icons.Outlined.SwapVert,
                        active = flipV,
                        onClick = {
                            flipV = !flipV
                            panX = 0.5f
                            panY = 0.5f
                        },
                        modifier = Modifier.weight(1f).testTag("crop_flip_v_button"),
                    )
                }
            }

            AeroButton(
                text = if (isSaving) "Saving…" else "Crop & Save PNG ($outW × $outH)",
                icon = Icons.Outlined.Crop,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isSaving,
                onClick = { saveLauncher.launch("aerokit_crop_${selectedRatio.lowercase().replace(":", "x")}.png") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("crop_save_button"),
            )
        }
    }
}

