package com.example.ui.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
private fun ImageUploadArea(
    title: String,
    subtitle: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 172.dp)
            .clip(shape)
            .background(c.surface)
            .clickable(enabled = !isLoading, onClick = onClick)
            .testTag("image_upload_area"),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = c.divider,
                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.accent.copy(alpha = 0.12f))
                    .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = c.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Text(
                text = if (isLoading) "Loading image…" else title,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
            Text(
                text = subtitle,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun SelectedImageBar(
    name: String,
    width: Int,
    height: Int,
    fileSizeBytes: Long,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val meta = buildString {
        append("$width × $height px")
        if (fileSizeBytes > 0L) append(" · ${formatBytes(fileSizeBytes)}")
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.divider, RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.surface2)
                .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
        ) {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onReplace) {
            Icon(Icons.Outlined.SwapHoriz, contentDescription = "Replace image", tint = c.ink, modifier = Modifier.size(19.dp))
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Outlined.Close, contentDescription = "Remove image", tint = c.muted, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun SegmentedOptionBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
            .padding(4.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) c.surface else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) c.divider else Color.Transparent,
                        shape = RoundedCornerShape(9.dp),
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    color = if (selected) c.ink else c.muted,
                    fontFamily = AeroMono,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ImageMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AeroTheme.colors.ink,
) {
    val c = AeroTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label.uppercase(),
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 9.5.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = AeroMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProcessingPill(label: String, modifier: Modifier = Modifier) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface.copy(alpha = 0.92f))
            .border(1.dp, c.divider, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
        Text(label, color = c.ink, fontFamily = AeroMono, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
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
    var useWebp by remember { mutableStateOf(false) }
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

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(if (useWebp) "image/webp" else "image/jpeg"),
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
                vm.showToast("Compressed image saved", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save image", ToastTone.ERROR) }
            isSaving = false
        }
    }

    LaunchedEffect(loaded?.bitmap, quality, useWebp) {
        val bmp = loaded?.bitmap ?: return@LaunchedEffect
        isCompressing = true
        delay(80L)
        val q = quality.roundToInt()
        val (bytes, decoded) = withContext(Dispatchers.Default) {
            val baos = ByteArrayOutputStream()
            val fmt = if (useWebp) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            } else Bitmap.CompressFormat.JPEG
            bmp.compress(fmt, q, baos)
            val data = baos.toByteArray()
            data to BitmapFactory.decodeByteArray(data, 0, data.size)
        }
        outBytes = bytes
        previewBmp = decoded
        isCompressing = false
    }

    val openPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        val current = loaded
        if (current == null) {
            ImageUploadArea(
                title = "Select an image to compress",
                subtitle = "Tap to choose JPEG, PNG, or WebP from your gallery",
                isLoading = isLoading,
                onClick = openPicker,
            )
            AeroCard {
                AeroSectionHeader("How It Works")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Choose a photo, compare JPEG vs. WebP file size in real time, inspect before and after quality, and save directly to your device.",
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

            // Before / After Preview Card
            AeroCard(contentPadding = PaddingValues(12.dp)) {
                SegmentedOptionBar(
                    options = listOf("Compressed", "Original"),
                    selectedIndex = if (showOriginal) 1 else 0,
                    onSelect = { showOriginal = it == 1 },
                )
                Spacer(Modifier.height(10.dp))
                val displayed = if (showOriginal) current.bitmap else (previewBmp ?: current.bitmap)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.bg)
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
                ) {
                    Image(
                        bitmap = displayed.asImageBitmap(),
                        contentDescription = if (showOriginal) "Original image preview" else "Compressed image preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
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
                        ProcessingPill("Compressing…", modifier = Modifier.align(Alignment.Center))
                    }
                }
            }

            // Stats Row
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

            // Controls Card
            AeroCard {
                AeroSectionHeader("Output Format")
                Spacer(Modifier.height(8.dp))
                SegmentedOptionBar(
                    options = listOf("JPEG", "WebP"),
                    selectedIndex = if (useWebp) 1 else 0,
                    onSelect = { useWebp = it == 1 },
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("QUALITY", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, letterSpacing = 0.6.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.accent.copy(alpha = 0.12f))
                            .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "${quality.roundToInt()}%",
                            color = c.accent,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 10f..98f,
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent,
                        inactiveTrackColor = c.surface2,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Low · 45%" to 45f, "Balanced · 72%" to 72f, "High · 90%" to 90f).forEach { (label, valF) ->
                        AeroChip(label, abs(quality - valF) < 2f, { quality = valF })
                    }
                }
            }

            AeroButton(
                text = if (isSaving) "Saving…" else "Save Compressed Image",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = ob != null && !isCompressing && !isSaving,
                onClick = { saveLauncher.launch("aerokit_compressed.${if (useWebp) "webp" else "jpg"}") },
                modifier = Modifier.fillMaxWidth(),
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
    var widthTxt by remember { mutableStateOf("800") }
    var heightTxt by remember { mutableStateOf("600") }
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

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        val current = loaded
        if (current == null) {
            ImageUploadArea(
                title = "Select an image to resize",
                subtitle = "Tap to pick a photo and set exact pixel dimensions",
                isLoading = isLoading,
                onClick = openPicker,
            )
            AeroCard {
                AeroSectionHeader("Exact Scaling")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Set custom width and height values, lock the aspect ratio to prevent distortion, or apply quick percentage presets before exporting as PNG.",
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

            // Preview card
            AeroCard(contentPadding = PaddingValues(12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.bg)
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
                ) {
                    Image(
                        bitmap = current.bitmap.asImageBitmap(),
                        contentDescription = "Source image preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    )
                }
            }

            // Original -> Output summary
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Original", "${current.bitmap.width} × ${current.bitmap.height}", Modifier.weight(1f))
                ImageMetricTile("Output", "$outW × $outH", Modifier.weight(1f), valueColor = c.accent)
            }

            // Dimensions & Lock control
            AeroCard {
                AeroSectionHeader("Dimensions (px)")
                Spacer(Modifier.height(10.dp))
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (lockAspect) c.accent.copy(alpha = 0.12f) else c.surface2)
                            .border(
                                1.dp,
                                if (lockAspect) c.accent.copy(alpha = 0.5f) else c.divider,
                                RoundedCornerShape(12.dp),
                            )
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
                Text("QUICK PRESETS", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.6.sp)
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
                text = if (isSaving) "Exporting…" else "Export Resized PNG ($outW × $outH)",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isSaving,
                onClick = { saveLauncher.launch("aerokit_${outW}x${outH}.png") },
                modifier = Modifier.fillMaxWidth(),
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

    val targetAspect = ratios.find { it.first == selectedRatio }?.second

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
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bmp = loaded?.bitmap ?: return@rememberLauncherForActivityResult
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

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        val current = loaded
        if (current == null) {
            ImageUploadArea(
                title = "Select an image to crop",
                subtitle = "Drag the crop boundary to frame your exact shot",
                isLoading = isLoading,
                onClick = openPicker,
            )
            AeroCard {
                AeroSectionHeader("Precision Cropping")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pick any aspect ratio preset, drag the highlighted crop box directly on your image, and export a crisp lossless PNG.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            val bmp = current.bitmap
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
                onRemove = { loaded = null },
            )

            // Interactive Crop Workspace
            AeroCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                ) {
                    Text(
                        "DRAG FRAME TO ADJUST",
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.bg)
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(imgRatio)
                            .heightIn(max = 360.dp)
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
                            // Outer darkened scrim
                            if (t > 0f) drawRect(scrim, Offset.Zero, Size(size.width, t))
                            if (b < size.height) drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                            if (l > 0f) drawRect(scrim, Offset(0f, t), Size(l, b - t))
                            if (r < size.width) drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

                            // Rule of thirds lines
                            val gridColor = Color.White.copy(alpha = 0.38f)
                            val w = r - l
                            val h = b - t
                            val gridStroke = 1.dp.toPx()
                            for (i in 1..2) {
                                val gx = l + w * i / 3f
                                val gy = t + h * i / 3f
                                drawLine(gridColor, Offset(gx, t), Offset(gx, b), gridStroke)
                                drawLine(gridColor, Offset(l, gy), Offset(r, gy), gridStroke)
                            }
                            // Crop boundary border
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(l, t),
                                size = Size(w, h),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                            // Corner handles
                            val handleLen = min(20.dp.toPx(), min(w, h) * 0.25f)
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

            // Aspect ratios & output stats
            AeroCard {
                AeroSectionHeader("Aspect Ratio", count = "$outW × $outH px")
                Spacer(Modifier.height(10.dp))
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
            }

            AeroButton(
                text = if (isSaving) "Saving…" else "Save Cropped PNG ($outW × $outH)",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isSaving,
                onClick = { saveLauncher.launch("aerokit_crop_${selectedRatio.lowercase().replace(":", "x")}.png") },
                modifier = Modifier.fillMaxWidth(),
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

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        // Hero Preview Card
        AeroCard(contentPadding = PaddingValues(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color)
                    .border(1.dp, c.divider, RoundedCornerShape(14.dp))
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
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Color Values Card (HEX, RGB, HSL)
        AeroCard(contentPadding = PaddingValues(0.dp)) {
            ColorValueRow("HEX", hex) { vm.copyText(it) }
            HorizontalDivider(color = c.divider)
            ColorValueRow("RGB", rgb) { vm.copyText(it) }
            HorizontalDivider(color = c.divider)
            ColorValueRow("HSL", hsl) { vm.copyText(it) }
        }

        // RGB Sliders
        AeroCard {
            AeroSectionHeader("Adjust Channels")
            Spacer(Modifier.height(8.dp))
            ColorChannelSlider("R", r, { r = it }, Color(0xFFD71920))
            ColorChannelSlider("G", g, { g = it }, Color(0xFF15803D))
            ColorChannelSlider("B", b, { b = it }, Color(0xFF2563EB))
        }

        // Sample from Photo
        AeroCard {
            AeroSectionHeader("Sample from Photo")
            Spacer(Modifier.height(10.dp))
            val photo = sampleLoaded
            if (photo == null) {
                ImageUploadArea(
                    title = "Pick a photo to sample",
                    subtitle = "Tap any pixel to extract its exact color",
                    isLoading = isLoadingPhoto,
                    onClick = openPicker,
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
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp))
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

        // Saved Swatches
        if (swatches.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader(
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
                )
                Spacer(Modifier.height(10.dp))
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
