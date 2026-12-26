package com.example.aerokit.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.roundToInt

private fun getDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment ?: "document.pdf"
    } catch (_: Exception) {
        uri.lastPathSegment ?: "document.pdf"
    }
}

private fun countPdfPages(context: Context, uri: Uri): Int {
    return try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        } ?: 0
    } catch (_: Exception) {
        0
    }
}

private fun renderPdfPagesIntoDocument(
    context: Context,
    sourceUri: Uri,
    pageIndices: IntProgression?,
    rotationDegrees: Float,
    targetDoc: PdfDocument
) {
    context.contentResolver.openFileDescriptor(sourceUri, "r")?.use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            val indices = pageIndices ?: (0 until renderer.pageCount)
            for (idx in indices) {
                if (idx !in 0 until renderer.pageCount) continue
                renderer.openPage(idx).use { page ->
                    val maxPageDim = maxOf(page.width, page.height).coerceAtLeast(1)
                    val scale = minOf(2f, 2400f / maxPageDim.toFloat()).coerceAtLeast(0.25f)
                    val rawW = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val rawH = (page.height * scale).roundToInt().coerceAtLeast(1)
                    var bitmap: Bitmap? = null
                    var finalBitmap: Bitmap? = null
                    try {
                        val rendered = Bitmap.createBitmap(rawW, rawH, Bitmap.Config.ARGB_8888)
                        bitmap = rendered
                        rendered.eraseColor(android.graphics.Color.WHITE)
                        page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                        finalBitmap = if (rotationDegrees != 0f) {
                            val matrix = Matrix().apply { postRotate(rotationDegrees) }
                            val rotated = Bitmap.createBitmap(rendered, 0, 0, rendered.width, rendered.height, matrix, true)
                            if (rotated !== rendered) {
                                rendered.recycle()
                                bitmap = null
                            }
                            rotated
                        } else {
                            bitmap = null
                            rendered
                        }

                        val pageInfo = PdfDocument.PageInfo.Builder(
                            finalBitmap.width,
                            finalBitmap.height,
                            targetDoc.pages.size + 1
                        ).create()
                        val outPage = targetDoc.startPage(pageInfo)
                        outPage.canvas.drawBitmap(finalBitmap, 0f, 0f, null)
                        targetDoc.finishPage(outPage)
                    } finally {
                        bitmap?.recycle()
                        finalBitmap?.recycle()
                    }
                }
            }
        }
    }
}

@Composable
fun MergePdfScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var fileSummary by remember { mutableStateOf<List<String>>(emptyList()) }
    var isWorking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val pickPdfs = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris
            status = null
            scope.launch(Dispatchers.IO) {
                val summary = uris.map { uri ->
                    val name = getDisplayName(context, uri)
                    val count = countPdfPages(context, uri)
                    "$name ($count pages)"
                }
                withContext(Dispatchers.Main) { fileSummary = summary }
            }
        }
    }

    val createMergedPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null && selectedUris.isNotEmpty()) {
            isWorking = true
            scope.launch(Dispatchers.IO) {
                val resultMsg = try {
                    val doc = PdfDocument()
                    try {
                        selectedUris.forEach { uri ->
                            renderPdfPagesIntoDocument(context, uri, null, 0f, doc)
                        }
                        val total = doc.pages.size
                        if (total == 0) {
                            "Merge failed: No readable pages found in selected PDFs."
                        } else {
                            val out = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            out.use { doc.writeTo(it) }
                            "Merged $total pages into a single PDF."
                        }
                    } finally {
                        doc.close()
                    }
                } catch (_: OutOfMemoryError) {
                    "Merge failed: Selected PDFs exceed available memory."
                } catch (e: Exception) {
                    "Merge failed: ${e.message ?: "Unable to read PDF"}"
                }
                withContext(Dispatchers.Main) {
                    isWorking = false
                    status = resultMsg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Merge PDF",
        subtitle = "COMBINE MULTIPLE PDFS",
        tool = AeroTool.PDF_TOOLS,
        onBackClick = onBackClick,
        toolId = "merge_pdf"
    ) {
        item {
            AeroPrimaryButton(
                onClick = { pickPdfs.launch(arrayOf("application/pdf")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (selectedUris.isEmpty()) "Select PDF Files" else "Re-select PDF Files")
            }
        }

        if (fileSummary.isNotEmpty()) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SELECTED FILES [${fileSummary.size}]",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.accent
                        )
                        fileSummary.forEachIndexed { idx, line ->
                            Text(
                                text = "${idx + 1}. $line",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textPrimary
                            )
                            if (idx < fileSummary.lastIndex) AeroDivider()
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        AeroPrimaryButton(
                            onClick = { createMergedPdf.launch("aerokit_merged_${System.currentTimeMillis()}.pdf") },
                            enabled = !isWorking && selectedUris.size >= 2,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isWorking) "Merging..." else "Merge & Export PDF")
                        }
                        if (selectedUris.size < 2) {
                            Text(
                                text = "Select at least 2 PDF files to merge.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        status?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = msg.startsWith("Merge failed"))
            }
        }
    }
}

@Composable
fun SplitPdfScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var totalPages by remember { mutableIntStateOf(0) }
    var fromPage by rememberSaveable { mutableStateOf("1") }
    var toPage by rememberSaveable { mutableStateOf("1") }
    var isWorking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val pickPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            sourceUri = uri
            status = null
            scope.launch(Dispatchers.IO) {
                val name = getDisplayName(context, uri)
                val pages = countPdfPages(context, uri)
                withContext(Dispatchers.Main) {
                    fileName = name
                    totalPages = pages
                    fromPage = "1"
                    toPage = pages.coerceAtLeast(1).toString()
                    status = if (pages == 0) {
                        "Split failed: Unable to read pages from this PDF (it may be encrypted or corrupted)."
                    } else {
                        null
                    }
                }
            }
        }
    }

    val saveSplitPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val uri = sourceUri
        val start = (fromPage.toIntOrNull() ?: 1).coerceIn(1, totalPages.coerceAtLeast(1))
        val end = (toPage.toIntOrNull() ?: totalPages).coerceIn(start, totalPages.coerceAtLeast(1))
        if (destUri != null && uri != null && totalPages > 0) {
            isWorking = true
            scope.launch(Dispatchers.IO) {
                val msg = try {
                    val doc = PdfDocument()
                    try {
                        renderPdfPagesIntoDocument(context, uri, (start - 1) until end, 0f, doc)
                        if (doc.pages.size == 0) {
                            "Split failed: No readable pages found in the selected range."
                        } else {
                            val out = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            out.use { doc.writeTo(it) }
                            "Extracted pages $start–$end into new PDF."
                        }
                    } finally {
                        doc.close()
                    }
                } catch (_: OutOfMemoryError) {
                    "Split failed: Selected pages exceed available memory."
                } catch (e: Exception) {
                    "Split failed: ${e.message ?: "Unable to process PDF"}"
                }
                withContext(Dispatchers.Main) {
                    isWorking = false
                    status = msg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Split PDF",
        subtitle = "EXTRACT PAGE RANGE",
        tool = AeroTool.PDF_TOOLS,
        onBackClick = onBackClick,
        toolId = "split_pdf"
    ) {
        item {
            AeroPrimaryButton(
                onClick = { pickPdf.launch(arrayOf("application/pdf")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (sourceUri == null) "Select PDF Document" else "Change PDF Document")
            }
        }

        if (sourceUri != null && totalPages > 0) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "TOTAL PAGES: $totalPages",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = fromPage,
                                onValueChange = { fromPage = it.filter(Char::isDigit) },
                                label = { Text("From page") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = toPage,
                                onValueChange = { toPage = it.filter(Char::isDigit) },
                                label = { Text("To page") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                        }
                        AeroPrimaryButton(
                            onClick = { saveSplitPdf.launch("aerokit_pages_${fromPage}_to_${toPage}.pdf") },
                            enabled = !isWorking,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isWorking) "Extracting..." else "Extract Pages & Save")
                        }
                    }
                }
            }
        }

        status?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = msg.startsWith("Split failed"))
            }
        }
    }
}

@Composable
fun ImagesToPdfScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var isWorking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val pickImages = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            imageUris = uris
            status = null
        }
    }

    val createPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null && imageUris.isNotEmpty()) {
            isWorking = true
            scope.launch(Dispatchers.IO) {
                val msg = try {
                    val doc = PdfDocument()
                    try {
                        imageUris.forEach { uri ->
                            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                            var sample = 1
                            while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) sample *= 2
                            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                            val bmp = context.contentResolver.openInputStream(uri)?.use {
                                BitmapFactory.decodeStream(it, null, decodeOpts)
                            }
                            if (bmp != null) {
                                try {
                                    val pageInfo = PdfDocument.PageInfo.Builder(
                                        bmp.width.coerceAtLeast(1),
                                        bmp.height.coerceAtLeast(1),
                                        doc.pages.size + 1
                                    ).create()
                                    val page = doc.startPage(pageInfo)
                                    page.canvas.drawBitmap(bmp, 0f, 0f, null)
                                    doc.finishPage(page)
                                } finally {
                                    bmp.recycle()
                                }
                            }
                        }
                        val count = doc.pages.size
                        if (count == 0) {
                            "PDF creation failed: No readable images found."
                        } else {
                            val out = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            out.use { doc.writeTo(it) }
                            "Created $count-page PDF from selected photos."
                        }
                    } finally {
                        doc.close()
                    }
                } catch (_: OutOfMemoryError) {
                    "PDF creation failed: Selected images exceed available memory."
                } catch (e: Exception) {
                    "PDF creation failed: ${e.message ?: "Error"}"
                }
                withContext(Dispatchers.Main) {
                    isWorking = false
                    status = msg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Images to PDF",
        subtitle = "PHOTOS TO DOCUMENT",
        tool = AeroTool.PDF_TOOLS,
        onBackClick = onBackClick,
        toolId = "images_to_pdf"
    ) {
        item {
            AeroPrimaryButton(
                onClick = {
                    pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (imageUris.isEmpty()) "Select Photos" else "Change Photos (${imageUris.size})")
            }
        }

        if (imageUris.isNotEmpty()) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${imageUris.size} PHOTO(S) QUEUED",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary
                        )
                        AeroPrimaryButton(
                            onClick = { createPdf.launch("aerokit_photos_${System.currentTimeMillis()}.pdf") },
                            enabled = !isWorking,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isWorking) "Building PDF..." else "Export PDF Document")
                        }
                    }
                }
            }
        }

        status?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = msg.startsWith("PDF creation failed"))
            }
        }
    }
}

@Composable
fun RotatePdfScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var totalPages by remember { mutableIntStateOf(0) }
    var rotation by rememberSaveable { mutableIntStateOf(90) }
    var isWorking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val pickPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            sourceUri = uri
            status = null
            scope.launch(Dispatchers.IO) {
                val name = getDisplayName(context, uri)
                val pages = countPdfPages(context, uri)
                withContext(Dispatchers.Main) {
                    fileName = name
                    totalPages = pages
                    status = if (pages == 0) {
                        "Rotation failed: Unable to read pages from this PDF (it may be encrypted or corrupted)."
                    } else {
                        null
                    }
                }
            }
        }
    }

    val saveRotatedPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val uri = sourceUri
        if (destUri != null && uri != null && totalPages > 0) {
            isWorking = true
            scope.launch(Dispatchers.IO) {
                val msg = try {
                    val doc = PdfDocument()
                    try {
                        renderPdfPagesIntoDocument(context, uri, 0 until totalPages, rotation.toFloat(), doc)
                        if (doc.pages.size == 0) {
                            "Rotation failed: No readable pages found."
                        } else {
                            val out = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            out.use { doc.writeTo(it) }
                            "Rotated $totalPages page(s) by ${rotation}°."
                        }
                    } finally {
                        doc.close()
                    }
                } catch (_: OutOfMemoryError) {
                    "Rotation failed: PDF pages exceed available memory."
                } catch (e: Exception) {
                    "Rotation failed: ${e.message ?: "Error"}"
                }
                withContext(Dispatchers.Main) {
                    isWorking = false
                    status = msg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Rotate PDF",
        subtitle = "ORIENTATION ADJUSTMENT",
        tool = AeroTool.PDF_TOOLS,
        onBackClick = onBackClick,
        toolId = "rotate_pdf"
    ) {
        item {
            AeroPrimaryButton(
                onClick = { pickPdf.launch(arrayOf("application/pdf")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (sourceUri == null) "Select PDF Document" else "Change PDF Document")
            }
        }

        if (sourceUri != null && totalPages > 0) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "$fileName ($totalPages pages)",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(90, 180, 270).forEach { deg ->
                                AeroChip(
                                    label = "${deg}°",
                                    selected = rotation == deg,
                                    onClick = { rotation = deg },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        AeroPrimaryButton(
                            onClick = { saveRotatedPdf.launch("aerokit_rotated_${rotation}.pdf") },
                            enabled = !isWorking,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isWorking) "Rotating..." else "Rotate & Export PDF")
                        }
                    }
                }
            }
        }

        status?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = msg.startsWith("Rotation failed"))
            }
        }
    }
}
