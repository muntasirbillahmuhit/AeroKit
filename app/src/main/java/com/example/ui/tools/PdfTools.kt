package com.example.ui.tools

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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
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

private val PAGE_RANGE_REGEX = Regex("^(\\d+)\\s*-\\s*(\\d+)$")

private fun displayName(ctx: android.content.Context, uri: Uri): String {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) return c.getString(0) ?: "document.pdf"
    }
    return uri.lastPathSegment ?: "document.pdf"
}

private fun parsePageRange(input: String, maxPage: Int): List<Int> {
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

@Composable
fun MergePdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("merge_pdf")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var uris by remember { mutableStateOf<List<Pair<Uri, String>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        if (picked.isNotEmpty()) {
            uris = uris + picked.map { it to displayName(ctx, it) }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { outUri ->
        outUri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val outDoc = PdfDocument()
                    var pageNum = 1
                    for ((u, _) in uris) {
                        ctx.contentResolver.openFileDescriptor(u, "r")?.use { pfd ->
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
            busy = false
            res.onSuccess { n -> vm.showToast("Merged $n pages to PDF", ToastTone.OK) }
                .onFailure { vm.showToast(it.message ?: "Failed to merge PDFs", ToastTone.ERROR) }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton("Add PDFs", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                    picker.launch(arrayOf("application/pdf"))
                }, modifier = Modifier.weight(1f))
                AeroButton(
                    text = if (busy) "Merging…" else "Merge (${uris.size})",
                    icon = Icons.Outlined.Download,
                    variant = AeroButtonVariant.ACCENT,
                    enabled = uris.size >= 2 && !busy,
                    onClick = { saveLauncher.launch("aerokit_merged.pdf") },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            if (uris.isEmpty()) {
                Text("Select two or more PDF files. All processing happens locally on your device.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
            } else {
                uris.forEachIndexed { idx, (_, name) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text("${idx + 1}. $name", color = c.ink, fontFamily = AeroSans, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { uris = uris.filterIndexed { i, _ -> i != idx } }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove PDF", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < uris.lastIndex) HorizontalDivider(color = c.divider)
                }
            }
        }
    }
}

@Composable
fun SplitPdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("split_pdf")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var range by remember { mutableStateOf("1") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        picked ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openFileDescriptor(picked, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { r ->
                            displayName(ctx, picked) to r.pageCount
                        }
                    } ?: error("Unable to open PDF")
                }
            }.onSuccess { (name, count) ->
                uri = picked
                fileName = name
                pageCount = count
                range = if (count > 1) "1-${minOf(2, count)}" else "1"
            }.onFailure { vm.showToast("Unable to open PDF", ToastTone.ERROR) }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { outUri ->
        val srcUri = uri ?: return@rememberLauncherForActivityResult
        outUri ?: return@rememberLauncherForActivityResult
        val indices = parsePageRange(range, pageCount)
        if (indices.isEmpty()) {
            vm.showToast("Enter a valid page range (e.g. 1-3, 5)", ToastTone.ERROR)
            return@rememberLauncherForActivityResult
        }
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val outDoc = PdfDocument()
                    ctx.contentResolver.openFileDescriptor(srcUri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            indices.forEachIndexed { n, idx -> renderPageToPdf(outDoc, renderer, idx, 0f, n + 1) }
                        }
                    }
                    ctx.contentResolver.openOutputStream(outUri)?.use { outDoc.writeTo(it) }
                    outDoc.close()
                    indices.size
                }
            }
            busy = false
            res.onSuccess { n -> vm.showToast("Extracted $n page(s)", ToastTone.OK) }
                .onFailure { vm.showToast("Failed to split PDF", ToastTone.ERROR) }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            AeroButton("Select PDF", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                picker.launch(arrayOf("application/pdf"))
            })
            if (uri != null) {
                Spacer(Modifier.height(8.dp))
                Text("$fileName · $pageCount pages", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))
            AeroTextField(value = range, onValueChange = { range = it }, label = "Pages to Extract", placeholder = "e.g. 1-3, 5", mono = true)
            Spacer(Modifier.height(14.dp))
            AeroButton(
                text = if (busy) "Extracting…" else "Extract Pages",
                icon = Icons.Outlined.Download,
                variant = AeroButtonVariant.ACCENT,
                enabled = uri != null && !busy,
                onClick = { saveLauncher.launch("aerokit_split.pdf") },
                modifier = Modifier.fillMaxWidth(),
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
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var uris by remember { mutableStateOf<List<Pair<Uri, String>>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { picked ->
        if (picked.isNotEmpty()) {
            scope.launch {
                val names = withContext(Dispatchers.IO) { picked.map { it to displayName(ctx, it) } }
                uris = uris + names
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { outUri ->
        outUri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val outDoc = PdfDocument()
                    var n = 1
                    for ((u, _) in uris) {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        var sample = 1
                        while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        val bmp = ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: continue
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

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton("Add Photos", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, modifier = Modifier.weight(1f))
                AeroButton(
                    text = if (busy) "Building…" else "Create PDF (${uris.size})",
                    icon = Icons.Outlined.Download,
                    variant = AeroButtonVariant.ACCENT,
                    enabled = uris.isNotEmpty() && !busy,
                    onClick = { saveLauncher.launch("aerokit_images.pdf") },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            if (uris.isEmpty()) {
                Text("Select one or more JPG, PNG, or WebP photos using the system Photo Picker.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
            } else {
                uris.forEachIndexed { idx, (_, name) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text("${idx + 1}. $name", color = c.ink, fontFamily = AeroSans, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { uris = uris.filterIndexed { i, _ -> i != idx } }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove photo", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < uris.lastIndex) HorizontalDivider(color = c.divider)
                }
            }
        }
    }
}

@Composable
fun RotatePdfTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("rotate_pdf")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(0) }
    var angle by remember { mutableIntStateOf(90) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        picked ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openFileDescriptor(picked, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { r ->
                            displayName(ctx, picked) to r.pageCount
                        }
                    } ?: error("Unable to open PDF")
                }
            }.onSuccess { (name, count) ->
                uri = picked
                fileName = name
                pageCount = count
            }.onFailure { vm.showToast("Unable to open PDF", ToastTone.ERROR) }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { outUri ->
        val srcUri = uri ?: return@rememberLauncherForActivityResult
        outUri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val outDoc = PdfDocument()
                    var n = 1
                    ctx.contentResolver.openFileDescriptor(srcUri, "r")?.use { pfd ->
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
            busy = false
            res.onSuccess { n -> vm.showToast("Rotated $n pages by ${angle}°", ToastTone.OK) }
                .onFailure { vm.showToast("Failed to rotate PDF", ToastTone.ERROR) }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            AeroButton("Select PDF", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                picker.launch(arrayOf("application/pdf"))
            })
            if (uri != null) {
                Spacer(Modifier.height(8.dp))
                Text("$fileName · $pageCount pages", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))
            Text("ROTATION ANGLE", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90, 180, 270).forEach { deg ->
                    AeroChip("${deg}°", angle == deg, { angle = deg })
                }
            }
            Spacer(Modifier.height(14.dp))
            AeroButton(
                text = if (busy) "Rotating…" else "Rotate & Save PDF",
                icon = Icons.AutoMirrored.Outlined.RotateRight,
                variant = AeroButtonVariant.ACCENT,
                enabled = uri != null && !busy,
                onClick = { saveLauncher.launch("aerokit_rotated_${angle}.pdf") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
