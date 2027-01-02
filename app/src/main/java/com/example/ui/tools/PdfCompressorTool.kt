package com.example.ui.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.data.logic.PdfCompressorLogic
import com.example.data.logic.PdfCompressorLogic.PdfCompressQuality
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

private data class SelectedPdfSource(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val pageCount: Int,
)

private data class CompressedPdfOutput(
    val tempFile: File,
    val outputName: String,
    val stats: PdfCompressorLogic.CompressionResult,
    val previewBitmap: Bitmap?,
)

@Composable
fun PdfCompressorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("pdf_compressor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var source by remember { mutableStateOf<SelectedPdfSource?>(null) }
    var quality by remember { mutableStateOf(PdfCompressQuality.BALANCED) }
    var isInspecting by remember { mutableStateOf(false) }
    var isCompressing by remember { mutableStateOf(false) }
    var progressPage by remember { mutableStateOf(0 to 0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var output by remember { mutableStateOf<CompressedPdfOutput?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val currentOutput by rememberUpdatedState(output)
    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            currentOutput?.tempFile?.delete()
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AeroMimeTypes.PDF),
    ) { destUri ->
        val outFile = output?.tempFile ?: return@rememberLauncherForActivityResult
        if (destUri == null || !outFile.exists()) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        outFile.inputStream().use { inp -> inp.copyTo(out) }
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            if (ok) {
                vm.haptic(16L)
                vm.showToast("Saved compressed PDF copy", ToastTone.OK)
            } else {
                vm.showToast("Failed to save PDF", ToastTone.ERROR)
            }
        }
    }

    fun loadPdfSource(uri: Uri) {
        activeJob?.cancel()
        output?.tempFile?.delete()
        output = null
        errorMessage = null
        scope.launch {
            isInspecting = true
            val res = withContext(Dispatchers.IO) {
                runCatching { inspectSelectedPdf(context, uri) }
            }
            res.onSuccess {
                source = it
                vm.haptic(10L)
            }.onFailure { err ->
                source = null
                errorMessage = err.message ?: "Unable to open this PDF. It may be corrupted or password-protected."
                vm.showToast("Cannot read PDF", ToastTone.ERROR)
            }
            isInspecting = false
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadPdfSource(uri)
    }

    fun startCompression() {
        val current = source ?: return
        activeJob?.cancel()
        output?.tempFile?.delete()
        output = null
        errorMessage = null

        activeJob = scope.launch {
            isCompressing = true
            progressPage = 0 to current.pageCount
            val selectedQuality = quality
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    compressPdfToTempFile(
                        context = context,
                        source = current,
                        quality = selectedQuality,
                        isCancelled = { !isActive },
                        onPageProgress = { done, total -> progressPage = done to total },
                    )
                }
            }
            outcome.onSuccess {
                output = it
                vm.haptic(16L)
                if (it.stats.isActuallySmaller) {
                    vm.showToast("Compressed by ${it.stats.reductionPercent.roundToInt()}%", ToastTone.OK)
                } else {
                    vm.showToast("Output is not smaller — review before saving", ToastTone.DEFAULT)
                }
            }.onFailure { err ->
                if (err !is InterruptedException) {
                    errorMessage = err.message ?: "PDF compression failed."
                    vm.showToast("PDF compression failed", ToastTone.ERROR)
                }
            }
            isCompressing = false
            activeJob = null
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
            text = "Renders each PDF page to an optimized JPEG bitmap inside a new PDF copy. Your original PDF is never overwritten. Already-compact or text-only PDFs may grow larger; AeroKit will warn honestly.",
            icon = Icons.Outlined.PictureAsPdf,
        )

        if (source == null) {
            ImageUploadArea(
                title = "Select a PDF document",
                subtitle = "Optimize image-heavy PDFs locally while keeping page order",
                isLoading = isInspecting,
                loadingText = "Reading PDF metadata…",
                icon = Icons.Outlined.Archive,
                iconContentDescription = "Select PDF file",
                testTag = "pdf_compress_picker",
                onClick = { pdfPicker.launch(arrayOf(AeroMimeTypes.PDF)) },
            )
        } else {
            val current = source!!
            SelectedFileBar(
                name = current.displayName,
                meta = "${current.pageCount} page${if (current.pageCount == 1) "" else "s"} · ${formatBytes(current.sizeBytes)}",
                icon = Icons.Outlined.PictureAsPdf,
                onReplace = { pdfPicker.launch(arrayOf(AeroMimeTypes.PDF)) },
                onRemove = {
                    activeJob?.cancel()
                    output?.tempFile?.delete()
                    output = null
                    source = null
                    errorMessage = null
                },
                replaceContentDescription = "Choose another PDF",
                removeContentDescription = "Clear PDF",
                replaceTag = "pdf_compress_replace",
                removeTag = "pdf_compress_clear",
            )
        }

        if (errorMessage != null) {
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = "PDF error", tint = c.accent, modifier = Modifier.size(20.dp))
                    Text(text = errorMessage!!, color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                }
            }
        }

        if (source != null) {
            ImageSettingsCard(title = "Compression Quality") {
                val presets = PdfCompressQuality.entries
                SegmentedOptionBar(
                    options = presets.map { it.label },
                    selectedIndex = presets.indexOf(quality),
                    onSelect = { idx -> quality = presets[idx] },
                    tagPrefix = "pdf_compress_quality",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = quality.subtitle,
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(12.dp))
                if (isCompressing) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "OPTIMIZING PAGES",
                            color = c.ink,
                            fontFamily = AeroMono,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.7.sp,
                        )
                        Text(
                            text = "${progressPage.first}/${progressPage.second}",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (progressPage.second > 0) progressPage.first.toFloat() / progressPage.second.toFloat() else 0f
                        },
                        color = c.accent,
                        trackColor = c.surface2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                    Spacer(Modifier.height(10.dp))
                    AeroButton(
                        text = "Cancel",
                        icon = Icons.Outlined.Close,
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        onClick = { activeJob?.cancel() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    AeroButton(
                        text = "Compress PDF",
                        icon = Icons.Outlined.Archive,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = { startCompression() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_compress_run_button"),
                    )
                }
            }
        }

        val result = output
        if (result != null) {
            ImageSettingsCard(title = "Result") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Original", formatBytes(result.stats.originalBytes), modifier = Modifier.weight(1f))
                    ImageMetricTile("Output", formatBytes(result.stats.compressedBytes), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                val summaryLabel = if (result.stats.isActuallySmaller) {
                    "Saved ${formatBytes(result.stats.savedBytes)} (${result.stats.reductionPercent.roundToInt()}% smaller)"
                } else {
                    val grew = result.stats.compressedBytes - result.stats.originalBytes
                    "No savings (+${formatBytes(grew.coerceAtLeast(0L))} larger)"
                }
                ImageMetricTile(
                    label = "Actual Change",
                    value = summaryLabel,
                    valueColor = if (result.stats.isActuallySmaller) c.ink else c.accent,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!result.stats.isActuallySmaller) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.accent.copy(alpha = 0.10f))
                            .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = "Warning", tint = c.accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "This PDF is already compact (e.g., vector/text-only). Try the Compact preset, or keep your original file.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.sp,
                        )
                    }
                }

                val preview = result.previewBitmap
                if (preview != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "PAGE 1 PREVIEW",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 10.sp,
                        letterSpacing = 0.7.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    ImagePreviewFrame(minHeight = 160.dp, maxHeight = 280.dp) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "Compressed PDF page 1 preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                AeroButton(
                    text = if (result.stats.isActuallySmaller) "Save Compressed Copy" else "Save Output Copy Anyway",
                    icon = Icons.Outlined.Save,
                    variant = if (result.stats.isActuallySmaller) AeroButtonVariant.PRIMARY else AeroButtonVariant.SECONDARY,
                    onClick = { saveLauncher.launch(result.outputName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_compress_save_button"),
                )
            }
        }
    }
}

private fun inspectSelectedPdf(context: Context, uri: Uri): SelectedPdfSource {
    val cr = context.contentResolver
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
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

    val pfd: ParcelFileDescriptor = cr.openFileDescriptor(uri, "r")
        ?: throw IllegalStateException("Cannot open PDF file descriptor.")
    val pageCount: Int
    try {
        PdfRenderer(pfd).use { renderer ->
            pageCount = renderer.pageCount
        }
        if (size <= 0L) size = pfd.statSize.coerceAtLeast(0L)
    } catch (e: SecurityException) {
        pfd.close()
        throw IllegalStateException("This PDF is password-protected and cannot be compressed.")
    } catch (e: Exception) {
        pfd.close()
        throw IllegalStateException("Invalid or corrupted PDF file.")
    }
    pfd.close()

    if (pageCount <= 0) throw IllegalStateException("The selected PDF has no readable pages.")

    return SelectedPdfSource(
        uri = uri,
        displayName = name,
        sizeBytes = size,
        pageCount = pageCount,
    )
}

private fun compressPdfToTempFile(
    context: Context,
    source: SelectedPdfSource,
    quality: PdfCompressQuality,
    isCancelled: () -> Boolean,
    onPageProgress: (done: Int, total: Int) -> Unit,
): CompressedPdfOutput {
    val pfd = context.contentResolver.openFileDescriptor(source.uri, "r")
        ?: throw IllegalStateException("Cannot reopen PDF file.")
    val tempOut = File.createTempFile("aerokit_pdfcomp_", ".pdf", context.cacheDir)
    var firstPreview: Bitmap? = null
    val doc = PdfDocument()

    try {
        PdfRenderer(pfd).use { renderer ->
            val count = renderer.pageCount
            for (i in 0 until count) {
                if (isCancelled()) throw InterruptedException("Cancelled")
                val page = renderer.openPage(i)
                val pageW = page.width.coerceAtLeast(1)
                val pageH = page.height.coerceAtLeast(1)
                val (targetW, targetH) = PdfCompressorLogic.computeRenderTargetSize(pageW, pageH, quality)

                val rawBmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                try {
                    rawBmp.eraseColor(AndroidColor.WHITE)
                    page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                } finally {
                    page.close()
                }

                // Re-encode page bitmap as JPEG to reduce embedded image size
                val jpegBytes = ByteArrayOutputStream().use { baos ->
                    rawBmp.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, baos)
                    baos.toByteArray()
                }
                rawBmp.recycle()

                val reencoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                    ?: throw IllegalStateException("Failed to decode compressed page ${i + 1}.")
                try {
                    val info = PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create()
                    val pdfPage = doc.startPage(info)
                    val dst = Rect(0, 0, pageW, pageH)
                    pdfPage.canvas.drawColor(AndroidColor.WHITE)
                    pdfPage.canvas.drawBitmap(reencoded, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    doc.finishPage(pdfPage)

                    if (i == 0) {
                        val previewW = 540.coerceAtMost(reencoded.width)
                        val previewH = (previewW.toFloat() * reencoded.height.toFloat() / reencoded.width.toFloat())
                            .roundToInt().coerceAtLeast(1)
                        firstPreview = Bitmap.createScaledBitmap(reencoded, previewW, previewH, true)
                    }
                } finally {
                    reencoded.recycle()
                }
                onPageProgress(i + 1, count)
            }
        }
        tempOut.outputStream().use { out ->
            doc.writeTo(out)
        }
    } catch (e: Exception) {
        tempOut.delete()
        firstPreview?.recycle()
        throw e
    } finally {
        doc.close()
        runCatching { pfd.close() }
    }

    val stats = PdfCompressorLogic.computeCompressionResult(source.sizeBytes, tempOut.length())
    return CompressedPdfOutput(
        tempFile = tempOut,
        outputName = PdfCompressorLogic.buildCompressedFileName(source.displayName),
        stats = stats,
        previewBitmap = firstPreview,
    )
}
