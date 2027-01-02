package com.example.ui.tools

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.data.logic.ImageConverterLogic
import com.example.data.logic.ImageConverterLogic.ConvertImageFormat
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private data class ConvertedImageItem(
    val id: String,
    val sourceUri: Uri,
    val originalName: String,
    val originalSizeBytes: Long,
    val width: Int,
    val height: Int,
    val hasAlpha: Boolean,
    val thumbnail: Bitmap?,
    val convertedFile: File? = null,
    val convertedName: String? = null,
    val convertedFormat: ConvertImageFormat? = null,
    val convertedSizeBytes: Long? = null,
    val error: String? = null,
)

@Composable
fun ImageConverterTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("image_converter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var items by remember { mutableStateOf<List<ConvertedImageItem>>(emptyList()) }
    var targetFormat by remember { mutableStateOf(ConvertImageFormat.WEBP) }
    var quality by remember { mutableFloatStateOf(85f) }
    var isLoadingSelection by remember { mutableStateOf(false) }
    var isConverting by remember { mutableStateOf(false) }
    var convertProgress by remember { mutableStateOf(0 to 0) }
    var pendingSaveItem by remember { mutableStateOf<ConvertedImageItem?>(null) }

    // Cleanup temp files when leaving tool
    val currentItems by rememberUpdatedState(items)
    DisposableEffect(Unit) {
        onDispose {
            currentItems.forEach { it.convertedFile?.delete() }
        }
    }

    val saveSingleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(targetFormat.mimeType),
    ) { destUri ->
        val item = pendingSaveItem
        pendingSaveItem = null
        val srcFile = item?.convertedFile
        if (destUri != null && srcFile != null && srcFile.exists()) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(destUri)?.use { out ->
                            srcFile.inputStream().use { inp -> inp.copyTo(out) }
                        } ?: error("Cannot open destination")
                    }.isSuccess
                }
                if (ok) {
                    vm.haptic(14L)
                    vm.showToast("Saved ${item.convertedName ?: "image"}", ToastTone.OK)
                } else {
                    vm.showToast("Failed to save image", ToastTone.ERROR)
                }
            }
        }
    }

    fun loadUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            isLoadingSelection = true
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching { readImageMetadata(context, uri) }.getOrNull()
                }
            }
            if (loaded.isEmpty()) {
                vm.showToast("Unable to decode selected image(s)", ToastTone.ERROR)
            } else {
                items.forEach { it.convertedFile?.delete() }
                items = loaded
                vm.haptic(10L)
            }
            isLoadingSelection = false
        }
    }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        loadUris(uris)
    }

    fun runConversion() {
        if (items.isEmpty() || isConverting) return
        scope.launch {
            isConverting = true
            val snapshot = items
            val fmt = targetFormat
            val q = quality.toInt().coerceIn(10, 100)
            convertProgress = 0 to snapshot.size
            val updated = mutableListOf<ConvertedImageItem>()
            for ((index, entry) in snapshot.withIndex()) {
                entry.convertedFile?.delete()
                val converted = withContext(Dispatchers.IO) {
                    runCatching { convertSingleImage(context, entry, fmt, q) }
                }
                updated.add(
                    converted.getOrElse { err ->
                        entry.copy(
                            convertedFile = null,
                            convertedName = null,
                            convertedFormat = null,
                            convertedSizeBytes = null,
                            error = err.message ?: "Conversion failed",
                        )
                    },
                )
                convertProgress = (index + 1) to snapshot.size
            }
            items = updated
            isConverting = false
            val okCount = updated.count { it.convertedFile != null }
            if (okCount > 0) {
                vm.haptic(16L)
                vm.showToast("Converted $okCount of ${updated.size} image(s)", ToastTone.OK)
            } else {
                vm.showToast("Image conversion failed", ToastTone.ERROR)
            }
        }
    }

    fun saveAllToGallery() {
        val ready = items.filter { it.convertedFile?.exists() == true }
        if (ready.isEmpty()) return
        scope.launch {
            val savedCount = withContext(Dispatchers.IO) {
                var count = 0
                ready.forEach { item ->
                    val file = item.convertedFile ?: return@forEach
                    val mime = item.convertedFormat?.mimeType ?: AeroMimeTypes.JPEG
                    val name = item.convertedName ?: "aerokit_converted.${targetFormat.extension}"
                    if (saveFileToPictures(context, file, name, mime)) count++
                }
                count
            }
            if (savedCount > 0) {
                vm.haptic(16L)
                vm.showToast("Saved $savedCount image(s) to Pictures/AeroKit", ToastTone.OK)
            } else {
                vm.showToast("Use Save on individual files for this Android version", ToastTone.ERROR)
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

        if (items.isEmpty()) {
            ImageUploadArea(
                title = "Select one or multiple images",
                subtitle = "Convert between JPEG, PNG, and WebP locally without resizing",
                isLoading = isLoadingSelection,
                loadingText = "Reading selected images…",
                icon = Icons.Outlined.AddPhotoAlternate,
                testTag = "converter_picker_area",
                onClick = { multiPicker.launch(arrayOf(AeroMimeTypes.IMAGE_ANY)) },
            )
        } else {
            SelectedFileBar(
                name = if (items.size == 1) items.first().originalName else "${items.size} images selected",
                meta = formatBytes(items.sumOf { it.originalSizeBytes.coerceAtLeast(0L) }) + " total",
                icon = Icons.Outlined.Transform,
                onReplace = { multiPicker.launch(arrayOf(AeroMimeTypes.IMAGE_ANY)) },
                onRemove = {
                    items.forEach { it.convertedFile?.delete() }
                    items = emptyList()
                },
                replaceContentDescription = "Choose different images",
                removeContentDescription = "Clear selected images",
                replaceTag = "converter_replace_button",
                removeTag = "converter_clear_button",
            )
        }

        ImageSettingsCard(title = "Output Format") {
            val formats = ConvertImageFormat.entries
            SegmentedOptionBar(
                options = formats.map { it.label },
                selectedIndex = formats.indexOf(targetFormat),
                onSelect = { idx -> targetFormat = formats[idx] },
                tagPrefix = "converter_format",
            )
            if (targetFormat.supportsQuality) {
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "QUALITY",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.7.sp,
                    )
                    Text(
                        text = "${quality.toInt()}%",
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }
                Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 20f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent,
                        inactiveTrackColor = c.surface2,
                    ),
                    modifier = Modifier.testTag("converter_quality_slider"),
                )
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "PNG uses lossless compression and preserves transparency.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
            }
            if (targetFormat == ConvertImageFormat.JPEG && items.any { it.hasAlpha }) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Transparent pixels will be flattened onto a solid white background for JPEG.",
                    color = c.accent,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
            AeroButton(
                text = when {
                    isConverting -> "Converting ${convertProgress.first}/${convertProgress.second}…"
                    items.size > 1 -> "Convert All (${items.size}) to ${targetFormat.label}"
                    else -> "Convert to ${targetFormat.label}"
                },
                icon = Icons.Outlined.Transform,
                variant = AeroButtonVariant.ACCENT,
                enabled = items.isNotEmpty() && !isConverting,
                onClick = { runConversion() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("converter_run_button"),
            )
            if (isConverting && convertProgress.second > 0) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { convertProgress.first.toFloat() / convertProgress.second.toFloat() },
                    color = c.accent,
                    trackColor = c.surface2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }
        }

        val convertedItems = items.filter { it.convertedSizeBytes != null }
        if (convertedItems.isNotEmpty()) {
            val totalOrig = convertedItems.sumOf { it.originalSizeBytes.coerceAtLeast(0L) }
            val totalNew = convertedItems.sumOf { it.convertedSizeBytes ?: 0L }
            ImageSettingsCard(title = "Conversion Summary") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Original", formatBytes(totalOrig), modifier = Modifier.weight(1f))
                    ImageMetricTile("Converted", formatBytes(totalNew), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ImageMetricTile(
                    label = "Size Change",
                    value = ImageConverterLogic.formatSizeDeltaLabel(totalOrig, totalNew),
                    valueColor = if (totalNew <= totalOrig) c.ink else c.accent,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && convertedItems.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    AeroButton(
                        text = "Save All to Pictures/AeroKit",
                        icon = Icons.Outlined.Save,
                        variant = AeroButtonVariant.PRIMARY,
                        onClick = { saveAllToGallery() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("converter_save_all_button"),
                    )
                }
            }
        }

        if (items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEach { item ->
                    ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surface2),
                            ) {
                                val thumb = item.thumbnail
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = item.originalName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Outlined.Transform, contentDescription = null, tint = c.muted)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.convertedName ?: item.originalName,
                                    color = c.ink,
                                    fontFamily = AeroSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${item.width}×${item.height} px · ${formatBytes(item.originalSizeBytes)}",
                                    color = c.muted,
                                    fontFamily = AeroMono,
                                    fontSize = 10.5.sp,
                                )
                                if (item.convertedSizeBytes != null) {
                                    val delta = ImageConverterLogic.formatSizeDeltaLabel(
                                        item.originalSizeBytes,
                                        item.convertedSizeBytes,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Converted",
                                            tint = c.accent,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "${formatBytes(item.convertedSizeBytes)} · $delta",
                                            color = c.ink,
                                            fontFamily = AeroMono,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                } else if (item.error != null) {
                                    Text(
                                        text = item.error,
                                        color = c.accent,
                                        fontFamily = AeroSans,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                            if (item.convertedFile != null) {
                                IconButton(
                                    onClick = {
                                        pendingSaveItem = item
                                        saveSingleLauncher.launch(
                                            item.convertedName ?: "converted.${targetFormat.extension}",
                                        )
                                    },
                                    modifier = Modifier.testTag("converter_save_item_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Save,
                                        contentDescription = "Save ${item.convertedName ?: item.originalName}",
                                        tint = c.ink,
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        item.convertedFile?.delete()
                                        items = items.filterNot { it.id == item.id }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove ${item.originalName}",
                                        tint = c.muted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readImageMetadata(context: Context, uri: Uri): ConvertedImageItem {
    val cr = context.contentResolver
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "image"
    var size = 0L
    runCatching {
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0 && !cursor.isNull(nIdx)) name = cursor.getString(nIdx)
                if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx)
            }
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: throw IllegalStateException("Cannot open image stream.")
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalArgumentException("Unsupported image format.")
    }

    var sample = 1
    while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) sample *= 2
    val thumbOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val thumb = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, thumbOpts) }
    val hasAlpha = thumb?.hasAlpha() == true || name.lowercase().endsWith(".png") || name.lowercase().endsWith(".webp")

    return ConvertedImageItem(
        id = "${uri.hashCode()}_${System.nanoTime()}",
        sourceUri = uri,
        originalName = name,
        originalSizeBytes = size,
        width = bounds.outWidth,
        height = bounds.outHeight,
        hasAlpha = hasAlpha,
        thumbnail = thumb,
    )
}

@Suppress("DEPRECATION")
private fun convertSingleImage(
    context: Context,
    item: ConvertedImageItem,
    format: ConvertImageFormat,
    quality: Int,
): ConvertedImageItem {
    val cr = context.contentResolver
    // Prevent OOM on huge camera photos by downsampling only if > 4096px long edge
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(item.sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 4096) sample *= 2

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val source = cr.openInputStream(item.sourceUri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        ?: throw IllegalStateException("Failed to decode image.")

    val outputBitmap = if (!format.supportsAlpha && source.hasAlpha()) {
        val flattened = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flattened)
        canvas.drawColor(AndroidColor.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        source.recycle()
        flattened
    } else {
        source
    }

    val compressFormat = when (format) {
        ConvertImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
        ConvertImageFormat.PNG -> Bitmap.CompressFormat.PNG
        ConvertImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }

    val buffer = ByteArrayOutputStream()
    try {
        val ok = outputBitmap.compress(compressFormat, if (format.supportsQuality) quality else 100, buffer)
        if (!ok) throw IllegalStateException("Encoder returned false for ${format.label}.")
    } finally {
        outputBitmap.recycle()
    }

    val outBytes = buffer.toByteArray()
    val outFile = File.createTempFile("aerokit_conv_", ".${format.extension}", context.cacheDir)
    outFile.writeBytes(outBytes)

    return item.copy(
        convertedFile = outFile,
        convertedName = ImageConverterLogic.computeConvertedFileName(item.originalName, format),
        convertedFormat = format,
        convertedSizeBytes = outBytes.size.toLong(),
        error = null,
    )
}

private fun saveFileToPictures(context: Context, file: File, displayName: String, mimeType: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AeroKit")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { inp -> inp.copyTo(out) }
        } ?: error("Cannot open MediaStore stream")
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        true
    }.getOrDefault(false)
}
