package com.example.ui.tools

import com.example.data.AeroMimeTypes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.max

private val PAGE_RANGE_REGEX = Regex("^(\\d+)\\s*-\\s*(\\d+)$")
private val pdfRenderMutex = Mutex()

private data class PdfFileEntry(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val pageCount: Int,
)

private data class ImageFileEntry(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
)

private fun displayName(ctx: Context, uri: Uri, fallback: String = "document.pdf"): String {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) return c.getString(0) ?: fallback
    }
    return uri.lastPathSegment ?: fallback
}

private fun fileSizeBytes(ctx: Context, uri: Uri): Long {
    return runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)
}

private fun formatPdfMeta(pageCount: Int, sizeBytes: Long): String = buildString {
    append("$pageCount ${if (pageCount == 1) "page" else "pages"}")
    if (sizeBytes > 0L) append(" · ${formatBytes(sizeBytes)}")
}

private suspend fun inspectPdf(ctx: Context, uri: Uri): PdfFileEntry? = withContext(Dispatchers.IO) {
    runCatching {
        val count = pdfRenderMutex.withLock {
            ctx.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            } ?: error("Unable to open PDF")
        }
        PdfFileEntry(
            uri = uri,
            name = displayName(ctx, uri),
            sizeBytes = fileSizeBytes(ctx, uri),
            pageCount = count,
        )
    }.getOrNull()
}

private suspend fun inspectImage(ctx: Context, uri: Uri): ImageFileEntry? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        ImageFileEntry(
            uri = uri,
            name = displayName(ctx, uri, fallback = "image"),
            sizeBytes = fileSizeBytes(ctx, uri),
            width = bounds.outWidth,
            height = bounds.outHeight,
        )
    }.getOrNull()
}

private suspend fun renderPdfThumbnail(
    ctx: Context,
    uri: Uri,
    pageIndex: Int,
    maxDimPx: Int = 320,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        pdfRenderMutex.withLock {
            ctx.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@use null
                    renderer.openPage(pageIndex).use { page ->
                        val longest = max(page.width, page.height).coerceAtLeast(1)
                        val scale = (maxDimPx.toFloat() / longest).coerceAtMost(2f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }
    }.getOrNull()
}

private suspend fun decodeImageThumbnail(
    ctx: Context,
    uri: Uri,
    maxDimPx: Int = 220,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxDimPx && bounds.outHeight / (sample * 2) >= maxDimPx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
}

private fun parsePageRange(input: String, maxPage: Int): List<Int> {
    if (maxPage <= 0) return emptyList()
    val result = sortedSetOf<Int>()
    for (part in input.split(',')) {
        val t = part.trim()
        val m = PAGE_RANGE_REGEX.matchEntire(t)
        if (m != null) {
            val a = m.groupValues[1].toInt().coerceIn(1, maxPage)
            val b = m.groupValues[2].toInt().coerceIn(1, maxPage)
            for (i in minOf(a, b)..maxOf(a, b)) result.add(i - 1)
        } else if (t.all(Char::isDigit) && t.isNotEmpty()) {
            val n = t.toInt()
            if (n in 1..maxPage) result.add(n - 1)
        }
    }
    return result.toList()
}

private fun formatPageRange(indices: List<Int>): String {
    if (indices.isEmpty()) return ""
    val sorted = indices.distinct().sorted().map { it + 1 }
    val ranges = mutableListOf<String>()
    var start = sorted.first()
    var prev = start
    for (i in 1 until sorted.size) {
        val cur = sorted[i]
        if (cur == prev + 1) {
            prev = cur
        } else {
            ranges.add(if (start == prev) "$start" else "$start-$prev")
            start = cur
            prev = cur
        }
    }
    ranges.add(if (start == prev) "$start" else "$start-$prev")
    return ranges.joinToString(", ")
}

private fun renderPageToPdf(pdfOut: PdfDocument, renderer: PdfRenderer, pageIdx: Int, rotateDeg: Float = 0f, pageNum: Int) {
    renderer.openPage(pageIdx).use { page ->
        val scale = 2
        val rawBmp = createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
        rawBmp.eraseColor(Color.WHITE)
        page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
        val finalBmp = if (rotateDeg != 0f) {
            val matrix = Matrix().apply { postRotate(rotateDeg) }
            Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true).also { rawBmp.recycle() }
        } else rawBmp
        val pw = (finalBmp.width / scale).coerceAtLeast(1)
        val ph = (finalBmp.height / scale).coerceAtLeast(1)
        val outPage = pdfOut.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNum).create())
        val canvas: Canvas = outPage.canvas
        canvas.drawBitmap(finalBmp, null, android.graphics.Rect(0, 0, pw, ph), null)
        pdfOut.finishPage(outPage)
        finalBmp.recycle()
    }
}

private fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    val copy = toMutableList()
    val item = copy.removeAt(from)
    copy.add(to, item)
    return copy
}

@Composable
private fun PdfPageThumb(
    uri: Uri,
    pageIndex: Int,
    modifier: Modifier = Modifier,
    maxDimPx: Int = 320,
    contentDescription: String? = "Page ${pageIndex + 1} preview",
    contentScale: ContentScale = ContentScale.Crop,
    rotationDeg: Float = 0f,
    cornerRadius: Dp = 8.dp,
) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(initialValue = null, uri, pageIndex, maxDimPx) {
        value = renderPdfThumbnail(ctx, uri, pageIndex, maxDimPx)
    }
    val loaded = bmp
    val isRotatedPreview = contentScale == ContentScale.Fit && rotationDeg != 0f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (loaded == null || !isRotatedPreview) c.surface2 else androidx.compose.ui.graphics.Color.Transparent),
    ) {
        if (loaded != null) {
            if (isRotatedPreview) {
                BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    val bw = loaded.width.toFloat().coerceAtLeast(1f)
                    val bh = loaded.height.toFloat().coerceAtLeast(1f)
                    val cw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val ch = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val unrotatedScale = minOf(cw / bw, ch / bh)
                    val drawW = bw * unrotatedScale
                    val drawH = bh * unrotatedScale
                    val rad = Math.toRadians(rotationDeg.toDouble())
                    val absCos = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
                    val absSin = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
                    val rotW = (drawW * absCos + drawH * absSin).coerceAtLeast(1f)
                    val rotH = (drawW * absSin + drawH * absCos).coerceAtLeast(1f)
                    val fitScale = minOf(1f, cw / rotW, ch / rotH)
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = rotationDeg
                                scaleX = fitScale
                                scaleY = fitScale
                            },
                    )
                }
            } else {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Icon(
                imageVector = Icons.Outlined.PictureAsPdf,
                contentDescription = null,
                tint = c.muted.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ImageUriThumb(
    uri: Uri,
    modifier: Modifier = Modifier,
    maxDimPx: Int = 220,
    contentDescription: String? = null,
) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(initialValue = null, uri, maxDimPx) {
        value = decodeImageThumbnail(ctx, uri, maxDimPx)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.surface2),
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = c.muted.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FileReorderActions(
    index: Int,
    lastIndex: Int,
    enabled: Boolean,
    itemLabel: String,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = AeroTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onMoveUp,
            enabled = enabled && index > 0,
            modifier = Modifier.testTag("move_up_$index"),
        ) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowUp,
                contentDescription = "Move $itemLabel up",
                tint = if (enabled && index > 0) c.ink else c.muted.copy(alpha = 0.35f),
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = enabled && index < lastIndex,
            modifier = Modifier.testTag("move_down_$index"),
        ) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Move $itemLabel down",
                tint = if (enabled && index < lastIndex) c.ink else c.muted.copy(alpha = 0.35f),
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier.testTag("remove_item_$index"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove $itemLabel",
                tint = c.muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun MergePdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("merge_pdf")!! }

    var entries by remember { mutableStateOf<List<PdfFileEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        if (picked.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val loaded = picked.mapNotNull { inspectPdf(ctx, it) }
            isLoading = false
            if (loaded.isNotEmpty()) {
                entries = entries + loaded
            }
            if (loaded.size < picked.size) {
                vm.showToast("Some PDF files could not be opened", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PDF)) { outUri ->
        outUri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    pdfRenderMutex.withLock {
                        val outDoc = PdfDocument()
                        var pageNum = 1
                        for (entry in entries) {
                            ctx.contentResolver.openFileDescriptor(entry.uri, "r")?.use { pfd ->
                                PdfRenderer(pfd).use { renderer ->
                                    for (i in 0 until renderer.pageCount) {
                                        renderPageToPdf(outDoc, renderer, i, 0f, pageNum++)
                                    }
                                }
                            }
                        }
                        ctx.contentResolver.openOutputStream(outUri)?.use { outDoc.writeTo(it) }
                        outDoc.close()
                        pageNum - 1
                    }
                }
            }
            busy = false
            res.onSuccess { n -> vm.showToast("Merged $n pages to PDF", ToastTone.OK) }
                .onFailure { vm.showToast(it.message ?: "Failed to merge PDFs", ToastTone.ERROR) }
        }
    }

    val openPicker = { picker.launch(arrayOf(AeroMimeTypes.PDF)) }
    val totalPages = entries.sumOf { it.pageCount }
    val totalBytes = entries.sumOf { it.sizeBytes }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        if (entries.isEmpty()) {
            ImageUploadArea(
                title = "Tap to select PDF files",
                subtitle = "Choose two or more PDFs to combine in order",
                isLoading = isLoading,
                onClick = openPicker,
                icon = Icons.Outlined.PictureAsPdf,
                iconContentDescription = "Select PDF files",
                loadingText = "Loading PDFs…",
                testTag = "merge_pdf_upload_area",
            )
            ImageSettingsCard(title = "How It Works") {
                Text(
                    "Pick two or more PDF files, reorder them using the arrows, and save the combined document locally on your device.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            SelectedFileBar(
                name = "${entries.size} PDF ${if (entries.size == 1) "file" else "files"}",
                meta = formatPdfMeta(totalPages, totalBytes),
                icon = Icons.Outlined.PictureAsPdf,
                onReplace = openPicker,
                onRemove = { if (!busy) entries = emptyList() },
                replaceIcon = Icons.Outlined.Add,
                removeIcon = Icons.Outlined.DeleteSweep,
                replaceContentDescription = "Add more PDFs",
                removeContentDescription = "Clear all PDFs",
                replaceTag = "merge_pdf_add_button",
                removeTag = "merge_pdf_clear_button",
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Files", "${entries.size}", Modifier.weight(1f))
                ImageMetricTile("Pages", "$totalPages", Modifier.weight(1f))
                ImageMetricTile("Size", if (totalBytes > 0L) formatBytes(totalBytes) else "—", Modifier.weight(1f))
            }

            ImageSettingsCard(title = "Selected Files", count = "${entries.size}") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        entries.forEachIndexed { idx, entry ->
                            key(entry.id) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                ) {
                                    PdfPageThumb(
                                        uri = entry.uri,
                                        pageIndex = 0,
                                        maxDimPx = 180,
                                        contentDescription = "First page of ${entry.name}",
                                        modifier = Modifier.size(width = 42.dp, height = 56.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${entry.name}",
                                            color = c.ink,
                                            fontFamily = AeroSans,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = formatPdfMeta(entry.pageCount, entry.sizeBytes),
                                            color = c.muted,
                                            fontFamily = AeroMono,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                    FileReorderActions(
                                        index = idx,
                                        lastIndex = entries.lastIndex,
                                        enabled = !busy,
                                        itemLabel = entry.name,
                                        onMoveUp = { entries = entries.moved(idx, idx - 1) },
                                        onMoveDown = { entries = entries.moved(idx, idx + 1) },
                                        onRemove = { entries = entries.filterNot { it.id == entry.id } },
                                    )
                                }
                                if (idx < entries.lastIndex) HorizontalDivider(color = c.divider)
                            }
                        }
                    }
                    if (busy) {
                        ImageProcessingPill("Merging…", modifier = Modifier.align(Alignment.Center))
                    }
                }
            }

            AeroButton(
                text = if (busy) "Merging…" else "Merge & Save PDF",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = entries.size >= 2 && !busy,
                onClick = { saveLauncher.launch("aerokit_merged.pdf") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("merge_pdf_save_button"),
            )
        }
    }
}

@Composable
fun SplitPdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("split_pdf")!! }

    var entry by remember { mutableStateOf<PdfFileEntry?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var range by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        picked ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val meta = inspectPdf(ctx, picked)
            isLoading = false
            if (meta != null) {
                entry = meta
                range = if (meta.pageCount > 1) "1-${minOf(2, meta.pageCount)}" else "1"
            } else {
                vm.showToast("Unable to open PDF", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PDF)) { outUri ->
        val src = entry ?: return@rememberLauncherForActivityResult
        outUri ?: return@rememberLauncherForActivityResult
        val indices = parsePageRange(range, src.pageCount)
        if (indices.isEmpty()) {
            vm.showToast("Enter a valid page range", ToastTone.ERROR)
            return@rememberLauncherForActivityResult
        }
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    pdfRenderMutex.withLock {
                        val outDoc = PdfDocument()
                        ctx.contentResolver.openFileDescriptor(src.uri, "r")?.use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                indices.forEachIndexed { n, idx -> renderPageToPdf(outDoc, renderer, idx, 0f, n + 1) }
                            }
                        }
                        ctx.contentResolver.openOutputStream(outUri)?.use { outDoc.writeTo(it) }
                        outDoc.close()
                        indices.size
                    }
                }
            }
            busy = false
            res.onSuccess { n -> vm.showToast("Extracted $n page(s)", ToastTone.OK) }
                .onFailure { vm.showToast("Failed to split PDF", ToastTone.ERROR) }
        }
    }

    val openPicker = { picker.launch(arrayOf(AeroMimeTypes.PDF)) }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        val current = entry
        if (current == null) {
            ImageUploadArea(
                title = "Tap to select a PDF file",
                subtitle = "Choose a PDF to preview pages and extract a range",
                isLoading = isLoading,
                onClick = openPicker,
                icon = Icons.Outlined.PictureAsPdf,
                iconContentDescription = "Select PDF file",
                loadingText = "Loading PDF…",
                testTag = "split_pdf_upload_area",
            )
            ImageSettingsCard(title = "How It Works") {
                Text(
                    "Pick a PDF document, tap page thumbnails or enter a page range, and save the extracted pages as a new PDF.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            val selectedIndices = remember(range, current.pageCount) {
                parsePageRange(range, current.pageCount)
            }
            val selectedSet = remember(selectedIndices) { selectedIndices.toSet() }
            val allIndices = remember(current.pageCount) { (0 until current.pageCount).toList() }
            val oddIndices = remember(current.pageCount) { allIndices.filter { (it + 1) % 2 == 1 } }
            val evenIndices = remember(current.pageCount) { allIndices.filter { (it + 1) % 2 == 0 } }
            val presetIndex = when {
                selectedIndices.isNotEmpty() && selectedIndices == allIndices -> 1
                oddIndices.isNotEmpty() && selectedIndices == oddIndices -> 2
                evenIndices.isNotEmpty() && selectedIndices == evenIndices -> 3
                else -> 0
            }

            SelectedFileBar(
                name = current.name,
                meta = formatPdfMeta(current.pageCount, current.sizeBytes),
                icon = Icons.Outlined.PictureAsPdf,
                onReplace = openPicker,
                onRemove = {
                    if (!busy) {
                        entry = null
                        range = ""
                    }
                },
                replaceContentDescription = "Replace PDF",
                removeContentDescription = "Remove PDF",
                replaceTag = "split_pdf_replace_button",
                removeTag = "split_pdf_remove_button",
            )

            ImageSettingsCard(
                title = "Page Preview",
                count = "${selectedIndices.size} / ${current.pageCount}",
                contentPadding = PaddingValues(12.dp),
            ) {
                ImagePreviewFrame(minHeight = 156.dp, maxHeight = 188.dp) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(allIndices, key = { it }) { pageIdx ->
                            val isSelected = pageIdx in selectedSet
                            Box(
                                modifier = Modifier
                                    .size(width = 100.dp, height = 136.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) c.accent else c.divider,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable(
                                        enabled = !busy,
                                        indication = ripple(),
                                        interactionSource = null,
                                    ) {
                                        val updated = if (isSelected) selectedSet - pageIdx else selectedSet + pageIdx
                                        range = formatPageRange(updated.toList())
                                    },
                            ) {
                                PdfPageThumb(
                                    uri = current.uri,
                                    pageIndex = pageIdx,
                                    maxDimPx = 280,
                                    contentDescription = "Page ${pageIdx + 1}",
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) c.accent else c.ink.copy(alpha = 0.72f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "${pageIdx + 1}",
                                        color = c.bg,
                                        fontFamily = AeroMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                    if (busy) {
                        ImageProcessingPill("Extracting…", modifier = Modifier.align(Alignment.Center))
                    }
                }
            }

            ImageSettingsCard(title = "Extract Options") {
                SegmentedOptionBar(
                    options = listOf("Custom", "All", "Odd", "Even"),
                    selectedIndex = presetIndex,
                    onSelect = { idx ->
                        when (idx) {
                            1 -> range = formatPageRange(allIndices)
                            2 -> range = formatPageRange(oddIndices)
                            3 -> range = formatPageRange(evenIndices)
                            else -> Unit
                        }
                    },
                    tagPrefix = "split_pdf_preset",
                )
                Spacer(Modifier.height(12.dp))
                AeroTextField(
                    value = range,
                    onValueChange = { range = it },
                    label = "Pages to Extract",
                    placeholder = "Page range",
                    mono = true,
                )
            }

            AeroButton(
                text = if (busy) "Extracting…" else "Extract & Save PDF",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = selectedIndices.isNotEmpty() && !busy,
                onClick = { saveLauncher.launch("aerokit_split.pdf") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("split_pdf_save_button"),
            )
        }
    }
}

@Composable
fun ImagesToPdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("images_to_pdf")!! }

    var entries by remember { mutableStateOf<List<ImageFileEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { picked ->
        if (picked.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val loaded = picked.mapNotNull { inspectImage(ctx, it) }
            isLoading = false
            if (loaded.isNotEmpty()) {
                entries = entries + loaded
            }
            if (loaded.size < picked.size) {
                vm.showToast("Some images could not be opened", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PDF)) { outUri ->
        outUri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val outDoc = PdfDocument()
                    var n = 1
                    for (entry in entries) {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        ctx.contentResolver.openInputStream(entry.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        var sample = 1
                        while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        val bmp = ctx.contentResolver.openInputStream(entry.uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: continue
                        val page = outDoc.startPage(PdfDocument.PageInfo.Builder(bmp.width, bmp.height, n++).create())
                        page.canvas.drawColor(Color.WHITE)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        outDoc.finishPage(page)
                        bmp.recycle()
                    }
                    ctx.contentResolver.openOutputStream(outUri)?.use { outDoc.writeTo(it) }
                    outDoc.close()
                    n - 1
                }
            }
            busy = false
            res.onSuccess { n -> vm.showToast("Created $n-page PDF", ToastTone.OK) }
                .onFailure { vm.showToast("Unable to create PDF", ToastTone.ERROR) }
        }
    }

    val openPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val totalBytes = entries.sumOf { it.sizeBytes }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        if (entries.isEmpty()) {
            ImageUploadArea(
                title = "Tap to select images",
                subtitle = "Choose JPG, PNG, or WebP photos to build a PDF",
                isLoading = isLoading,
                onClick = openPicker,
                icon = Icons.Outlined.AddPhotoAlternate,
                iconContentDescription = "Select images from gallery",
                loadingText = "Loading images…",
                testTag = "images_to_pdf_upload_area",
            )
            ImageSettingsCard(title = "How It Works") {
                Text(
                    "Pick one or more photos from your gallery, arrange their page order, and export them as a single PDF file.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            SelectedFileBar(
                name = "${entries.size} ${if (entries.size == 1) "image" else "images"}",
                meta = formatPdfMeta(entries.size, totalBytes),
                icon = Icons.Outlined.PhotoLibrary,
                onReplace = openPicker,
                onRemove = { if (!busy) entries = emptyList() },
                replaceIcon = Icons.Outlined.Add,
                removeIcon = Icons.Outlined.DeleteSweep,
                replaceContentDescription = "Add more images",
                removeContentDescription = "Clear all images",
                replaceTag = "images_to_pdf_add_button",
                removeTag = "images_to_pdf_clear_button",
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Images", "${entries.size}", Modifier.weight(1f))
                ImageMetricTile("Pages", "${entries.size}", Modifier.weight(1f))
                ImageMetricTile("Size", if (totalBytes > 0L) formatBytes(totalBytes) else "—", Modifier.weight(1f))
            }

            ImageSettingsCard(title = "Selected Images", count = "${entries.size}") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        entries.forEachIndexed { idx, entry ->
                            key(entry.id) {
                                val meta = buildString {
                                    append("${entry.width} × ${entry.height} px")
                                    if (entry.sizeBytes > 0L) append(" · ${formatBytes(entry.sizeBytes)}")
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                ) {
                                    ImageUriThumb(
                                        uri = entry.uri,
                                        contentDescription = entry.name,
                                        modifier = Modifier.size(width = 44.dp, height = 54.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${entry.name}",
                                            color = c.ink,
                                            fontFamily = AeroSans,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.5.sp,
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
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                    FileReorderActions(
                                        index = idx,
                                        lastIndex = entries.lastIndex,
                                        enabled = !busy,
                                        itemLabel = entry.name,
                                        onMoveUp = { entries = entries.moved(idx, idx - 1) },
                                        onMoveDown = { entries = entries.moved(idx, idx + 1) },
                                        onRemove = { entries = entries.filterNot { it.id == entry.id } },
                                    )
                                }
                                if (idx < entries.lastIndex) HorizontalDivider(color = c.divider)
                            }
                        }
                    }
                    if (busy) {
                        ImageProcessingPill("Building…", modifier = Modifier.align(Alignment.Center))
                    }
                }
            }

            AeroButton(
                text = if (busy) "Building…" else "Create & Save PDF",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = entries.isNotEmpty() && !busy,
                onClick = { saveLauncher.launch("aerokit_images.pdf") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("images_to_pdf_save_button"),
            )
        }
    }
}

@Composable
fun RotatePdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = AeroTheme.reducedMotion
    val tool = remember { ToolRegistry.toolById("rotate_pdf")!! }

    var entry by remember { mutableStateOf<PdfFileEntry?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var angle by remember { mutableIntStateOf(90) }
    var previewPageIndex by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val angles = remember { listOf(90, 180, 270) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        picked ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val meta = inspectPdf(ctx, picked)
            isLoading = false
            if (meta != null) {
                entry = meta
                previewPageIndex = 0
            } else {
                vm.showToast("Unable to open PDF", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PDF)) { outUri ->
        val src = entry ?: return@rememberLauncherForActivityResult
        outUri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    pdfRenderMutex.withLock {
                        val outDoc = PdfDocument()
                        var n = 1
                        ctx.contentResolver.openFileDescriptor(src.uri, "r")?.use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                for (i in 0 until renderer.pageCount) {
                                    renderPageToPdf(outDoc, renderer, i, angle.toFloat(), n++)
                                }
                            }
                        }
                        ctx.contentResolver.openOutputStream(outUri)?.use { outDoc.writeTo(it) }
                        outDoc.close()
                        n - 1
                    }
                }
            }
            busy = false
            res.onSuccess { n -> vm.showToast("Rotated $n pages by ${angle}°", ToastTone.OK) }
                .onFailure { vm.showToast("Failed to rotate PDF", ToastTone.ERROR) }
        }
    }

    val openPicker = { picker.launch(arrayOf(AeroMimeTypes.PDF)) }
    val animatedAngle by animateFloatAsState(
        targetValue = angle.toFloat(),
        animationSpec = if (reducedMotion) tween(0) else tween(220),
        label = "pdf_rotate_preview_angle",
    )

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        val current = entry
        if (current == null) {
            ImageUploadArea(
                title = "Tap to select a PDF file",
                subtitle = "Choose a PDF to preview rotation and save",
                isLoading = isLoading,
                onClick = openPicker,
                icon = Icons.Outlined.PictureAsPdf,
                iconContentDescription = "Select PDF file",
                loadingText = "Loading PDF…",
                testTag = "rotate_pdf_upload_area",
            )
            ImageSettingsCard(title = "How It Works") {
                Text(
                    "Pick a PDF document, choose a clockwise rotation angle, preview the orientation live, and save the rotated file.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            val allIndices = remember(current.pageCount) { (0 until current.pageCount).toList() }

            SelectedFileBar(
                name = current.name,
                meta = formatPdfMeta(current.pageCount, current.sizeBytes),
                icon = Icons.Outlined.PictureAsPdf,
                onReplace = openPicker,
                onRemove = {
                    if (!busy) {
                        entry = null
                        previewPageIndex = 0
                    }
                },
                replaceContentDescription = "Replace PDF",
                removeContentDescription = "Remove PDF",
                replaceTag = "rotate_pdf_replace_button",
                removeTag = "rotate_pdf_remove_button",
            )

            ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
                ImagePreviewFrame(minHeight = 200.dp, maxHeight = 280.dp) {
                    PdfPageThumb(
                        uri = current.uri,
                        pageIndex = previewPageIndex.coerceIn(0, (current.pageCount - 1).coerceAtLeast(0)),
                        maxDimPx = 640,
                        contentDescription = "Rotated preview of page ${previewPageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        rotationDeg = animatedAngle,
                        cornerRadius = 10.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.ink.copy(alpha = 0.78f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "PAGE ${previewPageIndex + 1} · ${angle}°",
                            color = c.bg,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                        )
                    }
                    if (busy) {
                        ImageProcessingPill("Rotating…", modifier = Modifier.align(Alignment.Center))
                    }
                }
                if (current.pageCount > 1) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(allIndices, key = { it }) { pageIdx ->
                            val selected = pageIdx == previewPageIndex
                            Box(
                                modifier = Modifier
                                    .size(width = 52.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) c.accent else c.divider,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .clickable(
                                        enabled = !busy,
                                        indication = ripple(),
                                        interactionSource = null,
                                    ) { previewPageIndex = pageIdx },
                            ) {
                                PdfPageThumb(
                                    uri = current.uri,
                                    pageIndex = pageIdx,
                                    maxDimPx = 180,
                                    contentDescription = "Select page ${pageIdx + 1}",
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            ImageSettingsCard(title = "Rotation Angle") {
                SegmentedOptionBar(
                    options = angles.map { "${it}°" },
                    selectedIndex = angles.indexOf(angle).coerceAtLeast(0),
                    onSelect = { angle = angles[it] },
                    tagPrefix = "rotate_pdf_angle",
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "All ${current.pageCount} ${if (current.pageCount == 1) "page" else "pages"} will be rotated ${angle}° clockwise.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.5.sp,
                )
            }

            AeroButton(
                text = if (busy) "Rotating…" else "Rotate & Save PDF",
                icon = Icons.AutoMirrored.Outlined.RotateRight,
                variant = AeroButtonVariant.ACCENT,
                enabled = !busy,
                onClick = { saveLauncher.launch("aerokit_rotated_${angle}.pdf") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rotate_pdf_save_button"),
            )
        }
    }
}
