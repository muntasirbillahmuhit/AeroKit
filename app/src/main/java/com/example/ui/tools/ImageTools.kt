package com.example.ui.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.core.graphics.toColorInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class LoadedImage(
    val bitmap: Bitmap,
    val fileSizeBytes: Long,
    val displayName: String,
)

private enum class CompressFormat(
    val label: String,
    val mime: String,
    val ext: String,
    val isLossy: Boolean,
) {
    JPG("JPG", "image/jpeg", "jpg", true),
    PNG("PNG", "image/png", "png", false),
    WEBP("WEBP", "image/webp", "webp", true),
}

private fun loadImageFromUri(context: Context, uri: Uri, maxDim: Int = 2048): LoadedImage? {
    return runCatching {
        var fileSize = 0L
        var name = "Selected image"
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx) ?: name
            }
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null
        LoadedImage(bmp, fileSize, name)
    }.getOrNull()
}

private fun applyImageTransform(
    source: Bitmap,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
): Bitmap {
    val normRot = ((rotationDeg % 360) + 360) % 360
    if (normRot == 0 && !flipH && !flipV) return source
    val matrix = Matrix().apply {
        val sx = if (flipH) -1f else 1f
        val sy = if (flipV) -1f else 1f
        postScale(sx, sy)
        if (normRot != 0) postRotate(normRot.toFloat())
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun rgbToHslString(r: Int, g: Int, b: Int): String {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val d = maxC - minC
    val l = (maxC + minC) / 2f
    val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
    val h = when {
        d == 0f -> 0f
        maxC == rf -> 60f * (((gf - bf) / d) % 6f)
        maxC == gf -> 60f * (((bf - rf) / d) + 2f)
        else -> 60f * (((rf - gf) / d) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return "hsl(${h.roundToInt()}, ${(s * 100f).roundToInt()}%, ${(l * 100f).roundToInt()}%)"
}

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
fun ImageCompressorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("image_compressor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var loaded by remember { mutableStateOf<LoadedImage?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isCompressing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var quality by remember { mutableFloatStateOf(72f) }
    var format by remember { mutableStateOf(CompressFormat.JPG) }
    var showOriginal by remember { mutableStateOf(false) }
    var outBytes by remember { mutableStateOf<ByteArray?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val result = withContext(Dispatchers.IO) { loadImageFromUri(ctx, uri) }
            isLoading = false
            if (result != null) {
                loaded = result
                outBytes = null
                previewBmp = null
                showOriginal = false
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = key(format) {
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(format.mime),
        ) { uri ->
            val data = outBytes ?: return@rememberLauncherForActivityResult
            uri ?: return@rememberLauncherForActivityResult
            scope.launch {
                isSaving = true
                runCatching {
                    withContext(Dispatchers.IO) {
                        ctx.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                            ?: error("Unable to open destination file")
                    }
                    vm.showToast("Compressed ${format.label} saved", ToastTone.OK)
                }.onFailure { vm.showToast("Failed to save image", ToastTone.ERROR) }
                isSaving = false
            }
        }
    }

    LaunchedEffect(loaded?.bitmap, quality, format) {
        val bmp = loaded?.bitmap ?: return@LaunchedEffect
        isCompressing = true
        delay(80L)
        val q = quality.roundToInt()
        val (bytes, decoded) = withContext(Dispatchers.Default) {
            val baos = ByteArrayOutputStream()
            val fmt = when (format) {
                CompressFormat.JPG -> Bitmap.CompressFormat.JPEG
                CompressFormat.PNG -> Bitmap.CompressFormat.PNG
                CompressFormat.WEBP -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                    else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                }
            }
            bmp.compress(fmt, if (format.isLossy) q else 100, baos)
            val data = baos.toByteArray()
            data to BitmapFactory.decodeByteArray(data, 0, data.size)
        }
        outBytes = bytes
        previewBmp = decoded
        isCompressing = false
    }

    val openPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        val current = loaded
        if (current == null) {
            ImageUploadArea(
                subtitle = "Choose JPG, PNG, or WebP from your gallery",
                isLoading = isLoading,
                onClick = openPicker,
            )
            ImageSettingsCard(title = "How It Works") {
                Text(
                    "Pick an image, switch between JPG, PNG, and WebP formats, tune quality with the slider, and save the compressed result.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            SelectedImageBar(
                name = current.displayName,
                width = current.bitmap.width,
                height = current.bitmap.height,
                fileSizeBytes = current.fileSizeBytes,
                onReplace = openPicker,
                onRemove = {
                    loaded = null
                    outBytes = null
                    previewBmp = null
                },
            )

            ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
                SegmentedOptionBar(
                    options = listOf("Compressed", "Original"),
                    selectedIndex = if (showOriginal) 1 else 0,
                    onSelect = { showOriginal = it == 1 },
                )
                Spacer(Modifier.height(10.dp))
                val displayed = if (showOriginal) current.bitmap else (previewBmp ?: current.bitmap)
                ImagePreviewFrame(minHeight = 190.dp, maxHeight = 290.dp) {
                    Image(
                        bitmap = displayed.asImageBitmap(),
                        contentDescription = if (showOriginal) "Original image preview" else "Compressed image preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 290.dp),
                    )
                    val tagText = if (showOriginal) {
                        if (current.fileSizeBytes > 0L) "BEFORE · ${formatBytes(current.fileSizeBytes)}" else "BEFORE"
                    } else {
                        val size = outBytes?.size?.toLong()
                        if (size != null) "AFTER · ${formatBytes(size)}" else "AFTER"
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.ink.copy(alpha = 0.78f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(tagText, color = c.bg, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
                    }
                    if (isCompressing) {
                        ImageProcessingPill("Compressing…", modifier = Modifier.align(Alignment.Center))
                    }
                }
            }

            val ob = outBytes
            if (ob != null) {
                val orig = current.fileSizeBytes
                val savedBytes = if (orig > 0L) orig - ob.size.toLong() else 0L
                val savedPct = if (orig > 0L) ((savedBytes.toDouble() / orig) * 100.0).roundToInt() else null
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Original", if (orig > 0L) formatBytes(orig) else "—", Modifier.weight(1f))
                    ImageMetricTile("Compressed", formatBytes(ob.size.toLong()), Modifier.weight(1f))
                    ImageMetricTile(
                        label = "Saved",
                        value = when {
                            savedPct == null -> "—"
                            savedPct >= 0 -> "$savedPct%"
                            else -> "+${-savedPct}%"
                        },
                        valueColor = when {
                            savedPct == null -> c.ink
                            savedPct > 0 -> c.ok
                            savedPct < 0 -> c.warn
                            else -> c.ink
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            ImageSettingsCard(title = "Output Settings") {
                SegmentedOptionBar(
                    options = CompressFormat.entries.map { it.label },
                    selectedIndex = CompressFormat.entries.indexOf(format),
                    onSelect = { format = CompressFormat.entries[it] },
                    tagPrefix = "compress_format",
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "QUALITY",
                        color = if (format.isLossy) c.muted else c.muted.copy(alpha = 0.55f),
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (format.isLossy) c.accent.copy(alpha = 0.12f) else c.surface2)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (format.isLossy) "${quality.roundToInt()}%" else "LOSSLESS",
                            color = if (format.isLossy) c.accent else c.muted,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                }
                Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 10f..98f,
                    enabled = format.isLossy,
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent,
                        inactiveTrackColor = c.surface2,
                        disabledThumbColor = c.muted.copy(alpha = 0.45f),
                        disabledActiveTrackColor = c.muted.copy(alpha = 0.3f),
                    ),
                )
                if (format.isLossy) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Low · 45%" to 45f, "Balanced · 72%" to 72f, "High · 90%" to 90f).forEach { (label, valF) ->
                            AeroChip(label, abs(quality - valF) < 2f, { quality = valF })
                        }
                    }
                } else {
                    Text(
                        text = "PNG uses lossless compression — quality slider applies to JPG and WebP.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.sp,
                    )
                }
            }

            AeroButton(
                text = if (isSaving) "Saving…" else "Compress & Save ${format.label}",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = ob != null && !isCompressing && !isSaving,
                onClick = { saveLauncher.launch("aerokit_compressed.${format.ext}") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compress_save_button"),
            )
        }
    }
}

@Composable
fun ImageResizerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("image_resizer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var loaded by remember { mutableStateOf<LoadedImage?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var widthTxt by remember { mutableStateOf("") }
    var heightTxt by remember { mutableStateOf("") }
    var lockAspect by remember { mutableStateOf(true) }
    var aspect by remember { mutableDoubleStateOf(4.0 / 3.0) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val result = withContext(Dispatchers.IO) { loadImageFromUri(ctx, uri) }
            isLoading = false
            if (result != null) {
                loaded = result
                widthTxt = result.bitmap.width.toString()
                heightTxt = result.bitmap.height.toString()
                aspect = result.bitmap.width.toDouble() / max(1, result.bitmap.height)
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bmp = loaded?.bitmap ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        val w = (widthTxt.toIntOrNull() ?: bmp.width).coerceIn(1, 4096)
        val h = (heightTxt.toIntOrNull() ?: bmp.height).coerceIn(1, 4096)
        scope.launch {
            isSaving = true
            runCatching {
                withContext(Dispatchers.IO) {
                    val scaled = bmp.scale(w, h)
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use {
                            scaled.compress(Bitmap.CompressFormat.PNG, 100, it)
                        } ?: error("Unable to open destination file")
                    } finally {
                        if (scaled !== bmp) scaled.recycle()
                    }
                }
                vm.showToast("Saved ${w}×${h} PNG", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save resized image", ToastTone.ERROR) }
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
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        val current = loaded
        if (current == null) {
            ImageUploadArea(
                subtitle = "Pick a photo to set exact pixel dimensions",
                isLoading = isLoading,
                onClick = openPicker,
            )
            ImageSettingsCard(title = "Exact Scaling") {
                Text(
                    "Set custom width and height values, lock the aspect ratio to prevent distortion, or apply quick dimension presets before exporting.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            val outW = (widthTxt.toIntOrNull() ?: current.bitmap.width).coerceIn(1, 4096)
            val outH = (heightTxt.toIntOrNull() ?: current.bitmap.height).coerceIn(1, 4096)

            SelectedImageBar(
                name = current.displayName,
                width = current.bitmap.width,
                height = current.bitmap.height,
                fileSizeBytes = current.fileSizeBytes,
                onReplace = openPicker,
                onRemove = { loaded = null },
            )

            ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
                ImagePreviewFrame(minHeight = 180.dp, maxHeight = 250.dp) {
                    Image(
                        bitmap = current.bitmap.asImageBitmap(),
                        contentDescription = "Source image preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 250.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Original", "${current.bitmap.width} × ${current.bitmap.height}", Modifier.weight(1f))
                ImageMetricTile("Output", "$outW × $outH", Modifier.weight(1f), valueColor = c.accent)
            }

            ImageSettingsCard(title = "Dimensions (px)") {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AeroTextField(
                        value = widthTxt,
                        onValueChange = { v ->
                            widthTxt = v.filter(Char::isDigit).take(4)
                            val w = widthTxt.toIntOrNull()
                            if (lockAspect && w != null && w > 0) {
                                heightTxt = max(1, (w / aspect).roundToInt()).toString()
                            }
                        },
                        label = "Width",
                        mono = true,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
                            .background(if (lockAspect) c.accent.copy(alpha = 0.12f) else c.surface2)
                            .clickable {
                                lockAspect = !lockAspect
                                if (lockAspect) {
                                    aspect = current.bitmap.width.toDouble() / max(1, current.bitmap.height)
                                    val w = widthTxt.toIntOrNull()
                                    if (w != null && w > 0) heightTxt = max(1, (w / aspect).roundToInt()).toString()
                                }
                                vm.haptic(8L)
                            }
                            .testTag("aspect_lock_button"),
                    ) {
                        Icon(
                            imageVector = if (lockAspect) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = if (lockAspect) "Unlock aspect ratio" else "Lock aspect ratio",
                            tint = if (lockAspect) c.accent else c.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    AeroTextField(
                        value = heightTxt,
                        onValueChange = { v ->
                            heightTxt = v.filter(Char::isDigit).take(4)
                            val h = heightTxt.toIntOrNull()
                            if (lockAspect && h != null && h > 0) {
                                widthTxt = max(1, (h * aspect).roundToInt()).toString()
                            }
                        },
                        label = "Height",
                        mono = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "DIMENSION PRESETS",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    val scalePresets = listOf(0.25, 0.5, 0.75, 1.0)
                    scalePresets.forEach { factor ->
                        val pw = max(1, (current.bitmap.width * factor).roundToInt()).coerceAtMost(4096)
                        val ph = max(1, (current.bitmap.height * factor).roundToInt()).coerceAtMost(4096)
                        AeroChip(
                            label = "${(factor * 100).roundToInt()}%",
                            selected = outW == pw && outH == ph,
                            onClick = {
                                widthTxt = pw.toString()
                                heightTxt = ph.toString()
                            },
                        )
                    }
                    listOf(1080, 720).forEach { targetLong ->
                        val isLandscape = current.bitmap.width >= current.bitmap.height
                        val pw = if (isLandscape) targetLong else max(1, (targetLong * aspect).roundToInt())
                        val ph = if (isLandscape) max(1, (targetLong / aspect).roundToInt()) else targetLong
                        AeroChip(
                            label = "${targetLong}px",
                            selected = outW == pw && outH == ph,
                            onClick = {
                                widthTxt = pw.coerceIn(1, 4096).toString()
                                heightTxt = ph.coerceIn(1, 4096).toString()
                            },
                        )
                    }
                }
            }

            AeroButton(
                text = if (isSaving) "Resizing…" else "Resize & Save ($outW × $outH)",
                icon = Icons.Outlined.AspectRatio,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isSaving,
                onClick = { saveLauncher.launch("aerokit_${outW}x${outH}.png") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resize_save_button"),
            )
        }
    }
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

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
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
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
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

@Composable
fun ColorPickerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("color_picker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var r by remember { mutableFloatStateOf(215f) }
    var g by remember { mutableFloatStateOf(25f) }
    var b by remember { mutableFloatStateOf(32f) }
    var sampleLoaded by remember { mutableStateOf<LoadedImage?>(null) }
    var isLoadingPhoto by remember { mutableStateOf(false) }
    var lastTapNorm by remember { mutableStateOf<Offset?>(null) }
    var swatches by remember { mutableStateOf(vm.storage.loadColorSwatches()) }

    val rInt = r.roundToInt()
    val gInt = g.roundToInt()
    val bInt = b.roundToInt()
    val hex = remember(rInt, gInt, bInt) { String.format(Locale.US, "#%02X%02X%02X", rInt, gInt, bInt) }
    val rgb = remember(rInt, gInt, bInt) { "rgb($rInt, $gInt, $bInt)" }
    val hsl = remember(rInt, gInt, bInt) { rgbToHslString(rInt, gInt, bInt) }
    val color = Color(rInt, gInt, bInt)
    val onPreview = if (color.luminance() > 0.52f) Color(0xFF111111) else Color.White

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoadingPhoto = true
            val result = withContext(Dispatchers.IO) { loadImageFromUri(ctx, uri, 1024) }
            isLoadingPhoto = false
            if (result != null) {
                sampleLoaded = result
                lastTapNorm = null
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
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
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
                    .background(color)
                    .clickable { vm.copyText(hex) }
                    .padding(16.dp),
            ) {
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = hex,
                        color = onPreview,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                    )
                    Text(
                        text = "Tap preview to copy HEX",
                        color = onPreview.copy(alpha = 0.78f),
                        fontFamily = AeroMono,
                        fontSize = 10.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton(
                    text = "Add to Blend",
                    icon = Icons.Outlined.Add,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = {
                        AeroColorBlendBridge.pendingColors.add(com.example.data.logic.RgbColor(rInt, gInt, bInt))
                        vm.haptic(10L)
                        vm.showToast("Added $hex to blend", ToastTone.OK)
                    },
                    modifier = Modifier.weight(1f).testTag("color_add_to_blend_button"),
                )
                AeroButton(
                    text = "Save Swatch",
                    icon = Icons.Outlined.BookmarkBorder,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = {
                        val next = (listOf(hex) + swatches.filterNot { it == hex }).take(20)
                        swatches = next
                        vm.storage.saveColorSwatches(next)
                        vm.showToast("Saved $hex", ToastTone.OK)
                    },
                    modifier = Modifier.weight(1f).testTag("color_save_swatch_button"),
                )
            }
        }

        ImageSettingsCard(title = "Sample from Photo") {
            val photo = sampleLoaded
            if (photo == null) {
                ImageUploadArea(
                    subtitle = "Tap any pixel to extract its exact color",
                    isLoading = isLoadingPhoto,
                    onClick = openPicker,
                    minHeight = 156.dp,
                )
            } else {
                val bmp = photo.bitmap
                val photoRatio = (bmp.width.toFloat() / max(1, bmp.height).toFloat()).coerceIn(0.45f, 2.5f)
                SelectedImageBar(
                    name = photo.displayName,
                    width = bmp.width,
                    height = bmp.height,
                    fileSizeBytes = photo.fileSizeBytes,
                    onReplace = openPicker,
                    onRemove = {
                        sampleLoaded = null
                        lastTapNorm = null
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tap anywhere on the photo to pick a color.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(photoRatio)
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
                        .pointerInput(bmp) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                lastTapNorm = Offset(nx, ny)
                                val px = (nx * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
                                val py = (ny * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                                val pixel = bmp[px, py]
                                r = AndroidColor.red(pixel).toFloat()
                                g = AndroidColor.green(pixel).toFloat()
                                b = AndroidColor.blue(pixel).toFloat()
                                vm.haptic(8L)
                            }
                        },
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Tap to sample color",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                    lastTapNorm?.let { n ->
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pt = Offset(n.x * size.width, n.y * size.height)
                            drawCircle(Color.Black.copy(alpha = 0.55f), radius = 14.dp.toPx(), center = pt, style = Stroke(3.dp.toPx()))
                            drawCircle(Color.White, radius = 14.dp.toPx(), center = pt, style = Stroke(2.dp.toPx()))
                            drawCircle(color, radius = 6.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        }

        ImageSettingsCard(contentPadding = PaddingValues(0.dp)) {
            ColorValueRow("HEX", hex) { vm.copyText(it) }
            HorizontalDivider(color = c.divider)
            ColorValueRow("RGB", rgb) { vm.copyText(it) }
            HorizontalDivider(color = c.divider)
            ColorValueRow("HSL", hsl) { vm.copyText(it) }
        }

        ImageSettingsCard(title = "Adjust Channels") {
            ColorChannelSlider("R", r, { r = it }, Color(0xFFD71920))
            ColorChannelSlider("G", g, { g = it }, Color(0xFF15803D))
            ColorChannelSlider("B", b, { b = it }, Color(0xFF2563EB))
        }

        if (swatches.isNotEmpty()) {
            ImageSettingsCard(
                title = "Saved Swatches",
                count = "${swatches.size}",
                trailing = {
                    Text(
                        text = "Clear",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        modifier = Modifier
                            .clickable {
                                swatches = emptyList()
                                vm.storage.saveColorSwatches(emptyList())
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    swatches.forEach { s ->
                        val parsed = runCatching { s.toColorInt() }.getOrDefault(AndroidColor.BLACK)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    r = AndroidColor.red(parsed).toFloat()
                                    g = AndroidColor.green(parsed).toFloat()
                                    b = AndroidColor.blue(parsed).toFloat()
                                    vm.copyText(s)
                                }
                                .padding(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(parsed))
                                    .border(1.5.dp, c.divider, CircleShape),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(s, color = c.muted, fontFamily = AeroMono, fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }

        // Integrated Color Blender Section
        ColorBlenderSection(
            vm = vm,
            onUseBlended = { blended ->
                r = blended.r.toFloat()
                g = blended.g.toFloat()
                b = blended.b.toFloat()
            },
        )
    }
}

private object AeroColorBlendBridge {
    val pendingColors = mutableStateListOf<com.example.data.logic.RgbColor>()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorBlenderSection(
    vm: AeroViewModel,
    onUseBlended: (com.example.data.logic.RgbColor) -> Unit,
) {
    val c = AeroTheme.colors
    val colorsToBlend = AeroColorBlendBridge.pendingColors
    var hexInput by remember { mutableStateOf("") }
    var rInput by remember { mutableStateOf("") }
    var gInput by remember { mutableStateOf("") }
    var bInput by remember { mutableStateOf("") }
    var blendedResult by remember { mutableStateOf<com.example.data.logic.RgbColor?>(null) }

    val hexPreview = remember(hexInput) { com.example.data.logic.ColorBlenderLogic.parseHex(hexInput) }
    val rgbPreview = remember(rInput, gInput, bInput) { com.example.data.logic.ColorBlenderLogic.parseRgbInputs(rInput, gInput, bInput) }

    ImageSettingsCard(
        title = "Color Blender",
        count = if (colorsToBlend.isNotEmpty()) "${colorsToBlend.size}" else null,
        trailing = if (colorsToBlend.isNotEmpty()) {
            {
                Text(
                    text = "Clear All",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    modifier = Modifier
                        .clickable {
                            colorsToBlend.clear()
                            blendedResult = null
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("blender_clear_all"),
                )
            }
        } else null,
    ) {
        Text("QUICK ADD", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            com.example.data.logic.ColorBlenderLogic.QUICK_ADD_SWATCHES.forEachIndexed { idx, swatch ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            colorsToBlend.add(swatch)
                            vm.haptic(8L)
                        }
                        .testTag("blender_quick_swatch_$idx"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(swatch.toArgbInt()))
                            .border(1.5.dp, c.divider, CircleShape),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(hexPreview?.let { Color(it.toArgbInt()) } ?: c.surface2)
                    .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
            )
            AeroTextField(
                value = hexInput,
                onValueChange = { hexInput = it.take(7) },
                placeholder = "HEX",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_hex_input"),
            )
            AeroButton(
                text = "Add",
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                onClick = {
                    val parsed = com.example.data.logic.ColorBlenderLogic.parseHex(hexInput)
                    if (parsed != null) {
                        colorsToBlend.add(parsed)
                        hexInput = ""
                        vm.haptic(10L)
                    } else {
                        vm.showToast("Enter a valid HEX color", ToastTone.ERROR)
                    }
                },
                modifier = Modifier.testTag("blender_add_hex_button"),
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroTextField(
                value = rInput,
                onValueChange = { rInput = it.filter(Char::isDigit).take(3) },
                label = "R",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_r_input"),
            )
            AeroTextField(
                value = gInput,
                onValueChange = { gInput = it.filter(Char::isDigit).take(3) },
                label = "G",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_g_input"),
            )
            AeroTextField(
                value = bInput,
                onValueChange = { bInput = it.filter(Char::isDigit).take(3) },
                label = "B",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_b_input"),
            )
            AeroButton(
                text = "Add",
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                onClick = {
                    val parsed = com.example.data.logic.ColorBlenderLogic.parseRgbInputs(rInput, gInput, bInput)
                    if (parsed != null) {
                        colorsToBlend.add(parsed)
                        rInput = ""; gInput = ""; bInput = ""
                        vm.haptic(10L)
                    } else {
                        vm.showToast("RGB values must be 0 to 255", ToastTone.ERROR)
                    }
                },
                modifier = Modifier.testTag("blender_add_rgb_button"),
            )
        }
        if (rgbPreview != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(rgbPreview.toArgbInt())),
            )
        }

        if (colorsToBlend.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                colorsToBlend.forEachIndexed { idx, col ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bg)
                            .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                            .padding(start = 10.dp, end = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(col.toArgbInt()))
                                .border(1.dp, c.divider, CircleShape),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(col.toHex(), color = c.ink, fontFamily = AeroMono, fontSize = 12.sp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clickable {
                                    if (idx in colorsToBlend.indices) colorsToBlend.removeAt(idx)
                                }
                                .testTag("blender_remove_color_$idx"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove ${col.toHex()}", tint = c.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AeroButton(
            text = "Blend Colors",
            icon = Icons.Outlined.Palette,
            variant = AeroButtonVariant.ACCENT,
            onClick = {
                val result = com.example.data.logic.ColorBlenderLogic.blendColors(colorsToBlend)
                if (result != null) {
                    blendedResult = result
                    vm.haptic(14L)
                } else {
                    vm.showToast("Add at least one color to blend", ToastTone.ERROR)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("blender_blend_button"),
        )

        blendedResult?.let { blended ->
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(blended.toArgbInt()))
                    .border(1.dp, c.divider, RoundedCornerShape(14.dp))
                    .clickable { onUseBlended(blended) },
            )
            if (colorsToBlend.size >= 2) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(colorsToBlend.map { Color(it.toArgbInt()) }))
                        .border(1.dp, c.divider, RoundedCornerShape(6.dp)),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(blended.toHex(), color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text("${blended.toRgbString()}  ·  ${blended.toHslString()}", color = c.muted, fontFamily = AeroMono, fontSize = 11.5.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyButton(text = blended.toHex(), onCopy = { vm.copyText(it, "HEX copied") }, label = "Copy HEX")
                CopyButton(text = blended.toRgbString(), onCopy = { vm.copyText(it, "RGB copied") }, label = "Copy RGB")
            }
        }
    }
}

@Composable
private fun ColorValueRow(
    label: String,
    value: String,
    onCopy: (String) -> Unit,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.6.sp)
            Text(
                text = value,
                color = c.ink,
                fontFamily = AeroMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        CopyButton(text = value, onCopy = onCopy, label = "Copy")
    }
}

@Composable
private fun ColorChannelSlider(label: String, value: Float, onChange: (Float) -> Unit, color: Color) {
    val c = AeroTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(20.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = c.surface2),
            modifier = Modifier.weight(1f),
        )
        Text("${value.roundToInt()}", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp, modifier = Modifier.width(34.dp))
    }
}
