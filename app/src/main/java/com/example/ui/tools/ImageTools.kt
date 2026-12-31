package com.example.ui.tools

import com.example.data.AeroMimeTypes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.scale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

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

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PNG)) { uri ->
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

