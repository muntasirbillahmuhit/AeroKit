package com.example.ui.tools

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.DocumentScannerLogic
import com.example.data.logic.DocumentScannerLogic.NormalizedPoint
import com.example.data.logic.DocumentScannerLogic.NormalizedQuad
import com.example.data.logic.DocumentScannerLogic.ScanFilter
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class ScannedPage(
    val id: String,
    val sourceBitmap: Bitmap,
    val rotationDeg: Int = 0,
    val quad: NormalizedQuad = NormalizedQuad.FULL,
    val applyCrop: Boolean = false,
    val filter: ScanFilter = ScanFilter.ORIGINAL,
    val brightness: Float = 0f,
    val contrast: Float = 1.05f,
    val processedPreview: Bitmap? = null,
)

@Composable
fun DocumentScannerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("document_scanner")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var pages by remember { mutableStateOf<List<ScannedPage>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var showCropEditor by remember { mutableStateOf(false) }
    var cameraActive by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var hasCamPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamPerm = granted
        if (granted) cameraActive = true
        else vm.showToast("Camera permission is needed to capture documents", ToastTone.ERROR)
    }

    fun addBitmapAsPage(bitmap: Bitmap) {
        scope.launch {
            val autoQuad = withContext(Dispatchers.Default) { detectQuadFromBitmap(bitmap) }
            val page = ScannedPage(
                id = "pg_${System.nanoTime()}",
                sourceBitmap = bitmap,
                quad = autoQuad,
                applyCrop = false,
                filter = ScanFilter.GRAYSCALE,
                brightness = 0.04f,
                contrast = 1.25f,
            )
            val preview = withContext(Dispatchers.Default) { renderScannedPage(page, maxEdge = 1280) }
            pages = pages + page.copy(processedPreview = preview)
            selectedIndex = pages.lastIndex
            showCropEditor = false
            vm.haptic(12L)
        }
    }

    fun updateSelectedPage(transform: (ScannedPage) -> ScannedPage) {
        if (selectedIndex !in pages.indices) return
        val updated = transform(pages[selectedIndex])
        pages = pages.toMutableList().also { it[selectedIndex] = updated }
        scope.launch {
            val preview = withContext(Dispatchers.Default) { renderScannedPage(updated, maxEdge = 1280) }
            val idx = pages.indexOfFirst { it.id == updated.id }
            if (idx >= 0) {
                pages = pages.toMutableList().also { it[idx] = it[idx].copy(processedPreview = preview) }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            val newPages = withContext(Dispatchers.IO) {
                val built = mutableListOf<ScannedPage>()
                for (uri in uris) {
                    val bitmap = decodeCappedBitmap(context, uri, maxEdge = 1800) ?: continue
                    val page = withContext(Dispatchers.Default) {
                        val autoQuad = detectQuadFromBitmap(bitmap)
                        val base = ScannedPage(
                            id = "pg_${System.nanoTime()}",
                            sourceBitmap = bitmap,
                            quad = autoQuad,
                            applyCrop = false,
                            filter = ScanFilter.GRAYSCALE,
                            brightness = 0.04f,
                            contrast = 1.25f,
                        )
                        base.copy(processedPreview = renderScannedPage(base, maxEdge = 1280))
                    }
                    built.add(page)
                }
                built
            }
            if (newPages.isEmpty()) {
                vm.showToast("Could not decode selected photo(s)", ToastTone.ERROR)
            } else {
                pages = pages + newPages
                selectedIndex = pages.lastIndex
                showCropEditor = false
                vm.haptic(12L)
            }
            isImporting = false
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AeroMimeTypes.PDF),
    ) { destUri ->
        if (destUri == null || pages.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                runCatching { exportPagesToPdf(context, pages, destUri) }
            }
            result.onSuccess {
                vm.haptic(18L)
                vm.showToast("Saved ${pages.size}-page PDF", ToastTone.OK)
            }.onFailure { err ->
                vm.showToast(err.message ?: "Failed to export PDF", ToastTone.ERROR)
            }
            isExporting = false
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

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton(
                    text = if (cameraActive) "Close Camera" else "Capture Page",
                    icon = if (cameraActive) Icons.Outlined.Close else Icons.Outlined.CameraAlt,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = {
                        if (cameraActive) cameraActive = false
                        else if (hasCamPerm) cameraActive = true
                        else camPermLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scanner_camera_button"),
                )
                AeroButton(
                    text = if (isImporting) "Loading…" else "Import Photos",
                    icon = Icons.Outlined.AddPhotoAlternate,
                    variant = AeroButtonVariant.SECONDARY,
                    enabled = !isImporting,
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scanner_import_button"),
                )
            }

            if (cameraActive && hasCamPerm) {
                val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
                var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                var capturing by remember { mutableStateOf(false) }
                val disposedRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

                DisposableEffect(cameraExecutor) {
                    onDispose {
                        disposedRef.set(true)
                        runCatching { cameraProviderRef?.unbindAll() }
                        cameraExecutor.shutdown()
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, c.divider, RoundedCornerShape(14.dp)),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                if (disposedRef.get() || cameraExecutor.isShutdown) return@addListener
                                runCatching {
                                    val provider = future.get()
                                    cameraProviderRef = provider
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    imageCaptureRef = capture
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        capture,
                                    )
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                AeroButton(
                    text = if (capturing) "Capturing…" else "Snap Document",
                    icon = Icons.Outlined.CameraAlt,
                    variant = AeroButtonVariant.PRIMARY,
                    enabled = !capturing && imageCaptureRef != null,
                    onClick = {
                        val capture = imageCaptureRef ?: return@AeroButton
                        capturing = true
                        val temp = File.createTempFile("aerokit_scan_", ".jpg", context.cacheDir)
                        val opts = ImageCapture.OutputFileOptions.Builder(temp).build()
                        capture.takePicture(
                            opts,
                            cameraExecutor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    val bmp = decodeCappedBitmapFromFile(temp, maxEdge = 1800)
                                    temp.delete()
                                    ContextCompat.getMainExecutor(context).execute {
                                        if (disposedRef.get()) {
                                            bmp?.recycle()
                                            return@execute
                                        }
                                        capturing = false
                                        if (bmp != null) {
                                            addBitmapAsPage(bmp)
                                            cameraActive = false
                                        } else {
                                            vm.showToast("Failed to decode captured photo", ToastTone.ERROR)
                                        }
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    temp.delete()
                                    ContextCompat.getMainExecutor(context).execute {
                                        if (disposedRef.get()) return@execute
                                        capturing = false
                                        vm.showToast("Capture failed: ${exception.message}", ToastTone.ERROR)
                                    }
                                }
                            },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scanner_shutter_button"),
                )
            }
        }

        if (pages.isEmpty()) {
            AeroEmptyState(
                icon = Icons.Outlined.PictureAsPdf,
                title = "No pages scanned yet",
                message = "Capture a page with your camera or import existing document photos to crop, enhance, and export as a multi-page PDF.",
            )
        } else {
            val active = pages[selectedIndex.coerceIn(0, pages.lastIndex)]

            // Multi-page strip
            ImageSettingsCard(title = "Pages", count = "${pages.size}") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(pages, key = { _, p -> p.id }) { idx, pg ->
                        val isSelected = idx == selectedIndex
                        Box(
                            modifier = Modifier
                                .size(width = 68.dp, height = 88.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) c.accent else c.divider,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .background(c.surface2)
                                .clickable { selectedIndex = idx }
                                .testTag("scanner_page_thumb_$idx"),
                        ) {
                            val bmp = pg.processedPreview ?: pg.sourceBitmap
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Scanned page ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Text(
                                text = "${idx + 1}",
                                color = c.onAccent,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSelected) c.accent else c.ink.copy(alpha = 0.72f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (pages.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AeroButton(
                            text = "Move Left",
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            enabled = selectedIndex > 0,
                            onClick = {
                                val mutable = pages.toMutableList()
                                val item = mutable.removeAt(selectedIndex)
                                mutable.add(selectedIndex - 1, item)
                                pages = mutable
                                selectedIndex--
                            },
                            modifier = Modifier.weight(1f),
                        )
                        AeroButton(
                            text = "Move Right",
                            icon = Icons.AutoMirrored.Outlined.ArrowForward,
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            enabled = selectedIndex < pages.lastIndex,
                            onClick = {
                                val mutable = pages.toMutableList()
                                val item = mutable.removeAt(selectedIndex)
                                mutable.add(selectedIndex + 1, item)
                                pages = mutable
                                selectedIndex++
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Active page preview / corner editor
            ImageSettingsCard(
                title = if (showCropEditor) "Adjust Corners" else "Page ${selectedIndex + 1} Preview",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                updateSelectedPage { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
                            },
                            modifier = Modifier.testTag("scanner_rotate_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Rotate page 90°", tint = c.ink)
                        }
                        IconButton(
                            onClick = {
                                val next = pages.toMutableList().apply { removeAt(selectedIndex) }
                                pages = next
                                selectedIndex = selectedIndex.coerceAtMost((next.size - 1).coerceAtLeast(0))
                            },
                            modifier = Modifier.testTag("scanner_delete_page_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete page", tint = c.muted)
                        }
                    }
                },
            ) {
                if (showCropEditor) {
                    val rotatedSource = remember(active.sourceBitmap, active.rotationDeg) {
                        rotateBitmap(active.sourceBitmap, active.rotationDeg)
                    }
                    InteractiveQuadOverlay(
                        bitmap = rotatedSource,
                        quad = active.quad,
                        onQuadChange = { newQuad ->
                            val idx = selectedIndex
                            if (idx in pages.indices) {
                                pages = pages.toMutableList().also {
                                    it[idx] = it[idx].copy(quad = newQuad, applyCrop = true)
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AeroButton(
                            text = "Auto Detect",
                            icon = Icons.Outlined.AutoFixHigh,
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = {
                                val detected = detectQuadFromBitmap(rotatedSource)
                                updateSelectedPage { it.copy(quad = detected, applyCrop = true) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        AeroButton(
                            text = "Apply Crop",
                            variant = AeroButtonVariant.ACCENT,
                            compact = true,
                            onClick = {
                                updateSelectedPage { it.copy(applyCrop = true) }
                                showCropEditor = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scanner_apply_crop_button"),
                        )
                    }
                } else {
                    ImagePreviewFrame(minHeight = 220.dp, maxHeight = 380.dp) {
                        val preview = active.processedPreview ?: active.sourceBitmap
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "Page ${selectedIndex + 1} preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AeroButton(
                        text = "Adjust Corners / Perspective",
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        onClick = { showCropEditor = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_edit_corners_button"),
                    )
                }
            }

            // Enhancement controls
            ImageSettingsCard(title = "Enhancement & Filter") {
                val filters = ScanFilter.entries
                SegmentedOptionBar(
                    options = filters.map { it.label },
                    selectedIndex = filters.indexOf(active.filter),
                    onSelect = { idx ->
                        updateSelectedPage { it.copy(filter = filters[idx]) }
                    },
                    tagPrefix = "scanner_filter",
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("BRIGHTNESS", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.7.sp)
                    Text("${(active.brightness * 100).roundToInt()}", color = c.ink, fontFamily = AeroMono, fontSize = 11.sp)
                }
                Slider(
                    value = active.brightness,
                    onValueChange = { b -> updateSelectedPage { it.copy(brightness = b) } },
                    valueRange = -0.35f..0.35f,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
                )
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("CONTRAST", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.7.sp)
                    Text("%.2f×".format(active.contrast), color = c.ink, fontFamily = AeroMono, fontSize = 11.sp)
                }
                Slider(
                    value = active.contrast,
                    onValueChange = { ct -> updateSelectedPage { it.copy(contrast = ct) } },
                    valueRange = 0.7f..1.8f,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
                )
                Spacer(Modifier.height(8.dp))
                AeroButton(
                    text = if (isExporting) "Exporting PDF…" else "Export ${pages.size}-Page PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    variant = AeroButtonVariant.PRIMARY,
                    enabled = !isExporting,
                    onClick = {
                        val fileName = DocumentScannerLogic.buildScannedPdfFileName(pages.size, System.currentTimeMillis() / 1000L)
                        exportPdfLauncher.launch(fileName)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scanner_export_pdf_button"),
                )
            }
        }
    }
}

@Composable
private fun InteractiveQuadOverlay(
    bitmap: Bitmap,
    quad: NormalizedQuad,
    onQuadChange: (NormalizedQuad) -> Unit,
) {
    val c = AeroTheme.colors
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var draggingIdx by remember { mutableIntStateOf(-1) }
    val latestQuad by rememberUpdatedState(quad)
    val latestCallback by rememberUpdatedState(onQuadChange)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio((bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.6f, 1.8f))
            .clip(RoundedCornerShape(12.dp))
            .background(c.bg)
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        if (boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                        val nx = start.x / boxSize.width
                        val ny = start.y / boxSize.height
                        val corners = latestQuad.asList()
                        var nearest = -1
                        var minDist = 0.16f
                        corners.forEachIndexed { idx, p ->
                            val d = hypot(p.x - nx, p.y - ny)
                            if (d < minDist) {
                                minDist = d
                                nearest = idx
                            }
                        }
                        draggingIdx = nearest
                    },
                    onDrag = { change, _ ->
                        if (draggingIdx < 0 || boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                        change.consume()
                        val nx = (change.position.x / boxSize.width).coerceIn(0f, 1f)
                        val ny = (change.position.y / boxSize.height).coerceIn(0f, 1f)
                        latestCallback(latestQuad.updateCorner(draggingIdx, NormalizedPoint(nx, ny)))
                    },
                    onDragEnd = { draggingIdx = -1 },
                    onDragCancel = { draggingIdx = -1 },
                )
            },
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Document crop canvas",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pts = quad.asList().map { Offset(it.x * size.width, it.y * size.height) }
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                lineTo(pts[1].x, pts[1].y)
                lineTo(pts[2].x, pts[2].y)
                lineTo(pts[3].x, pts[3].y)
                close()
            }
            drawPath(path, color = c.accent.copy(alpha = 0.14f))
            drawPath(path, color = c.accent, style = Stroke(width = 2.5.dp.toPx()))
            pts.forEach { pt ->
                drawCircle(color = c.surface, radius = 11.dp.toPx(), center = pt)
                drawCircle(color = c.accent, radius = 7.dp.toPx(), center = pt)
            }
        }
    }
}

private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
    val norm = ((degrees % 360) + 360) % 360
    if (norm == 0) return source
    val m = Matrix().apply { postRotate(norm.toFloat()) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
}

private fun detectQuadFromBitmap(source: Bitmap): NormalizedQuad {
    val w = 64
    val h = (64f * source.height.toFloat() / source.width.toFloat()).roundToInt().coerceIn(24, 96)
    val scaled = Bitmap.createScaledBitmap(source, w, h, true)
    val pixels = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
    if (scaled !== source) scaled.recycle()
    val lum = IntArray(w * h) { idx ->
        val px = pixels[idx]
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        (0.299f * r + 0.587f * g + 0.114f * b).roundToInt()
    }
    return DocumentScannerLogic.detectDocumentBoundsFromLuminance(lum, w, h)
}

private fun renderScannedPage(page: ScannedPage, maxEdge: Int): Bitmap {
    val rotated = rotateBitmap(page.sourceBitmap, page.rotationDeg)
    val warped = if (page.applyCrop && page.quad.isReasonableQuad()) {
        warpPerspective(rotated, page.quad, maxEdge)
    } else {
        rotated
    }
    val scale = if (maxOf(warped.width, warped.height) > maxEdge) {
        maxEdge.toFloat() / maxOf(warped.width, warped.height).toFloat()
    } else 1f
    val outW = (warped.width * scale).roundToInt().coerceAtLeast(1)
    val outH = (warped.height * scale).roundToInt().coerceAtLeast(1)
    val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    canvas.drawColor(AndroidColor.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix(
                DocumentScannerLogic.buildColorMatrixValues(
                    filter = page.filter,
                    brightness = page.brightness,
                    contrast = page.contrast,
                ),
            ),
        )
    }
    val dstRect = android.graphics.Rect(0, 0, outW, outH)
    canvas.drawBitmap(warped, null, dstRect, paint)
    if (warped !== rotated && warped !== page.sourceBitmap) warped.recycle()
    if (rotated !== page.sourceBitmap) rotated.recycle()
    return result
}

private fun warpPerspective(source: Bitmap, quad: NormalizedQuad, maxEdge: Int): Bitmap {
    val w = source.width.toFloat()
    val h = source.height.toFloat()
    val srcPts = floatArrayOf(
        quad.topLeft.x * w, quad.topLeft.y * h,
        quad.topRight.x * w, quad.topRight.y * h,
        quad.bottomRight.x * w, quad.bottomRight.y * h,
        quad.bottomLeft.x * w, quad.bottomLeft.y * h,
    )
    val topLen = hypot(srcPts[2] - srcPts[0], srcPts[3] - srcPts[1])
    val bottomLen = hypot(srcPts[4] - srcPts[6], srcPts[5] - srcPts[7])
    val leftLen = hypot(srcPts[6] - srcPts[0], srcPts[7] - srcPts[1])
    val rightLen = hypot(srcPts[4] - srcPts[2], srcPts[5] - srcPts[3])

    var dstW = maxOf(topLen, bottomLen).roundToInt().coerceAtLeast(100)
    var dstH = maxOf(leftLen, rightLen).roundToInt().coerceAtLeast(100)
    if (maxOf(dstW, dstH) > maxEdge) {
        val ratio = maxEdge.toFloat() / maxOf(dstW, dstH).toFloat()
        dstW = (dstW * ratio).roundToInt().coerceAtLeast(1)
        dstH = (dstH * ratio).roundToInt().coerceAtLeast(1)
    }
    val dstPts = floatArrayOf(
        0f, 0f,
        dstW.toFloat(), 0f,
        dstW.toFloat(), dstH.toFloat(),
        0f, dstH.toFloat(),
    )
    val matrix = Matrix()
    val ok = matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
    if (!ok) return source
    val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(AndroidColor.WHITE)
    canvas.drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return out
}

private fun decodeCappedBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
    val cr = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}

private fun decodeCappedBitmapFromFile(file: File, maxEdge: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
}

private fun exportPagesToPdf(context: Context, pages: List<ScannedPage>, destUri: Uri) {
    val pdf = PdfDocument()
    try {
        pages.forEachIndexed { idx, pg ->
            val rendered = renderScannedPage(pg, maxEdge = 1800)
            try {
                // Standard A4-like points scaled to match page aspect ratio cleanly
                val pageW = 595
                val pageH = (595f * rendered.height.toFloat() / rendered.width.toFloat()).roundToInt().coerceIn(300, 1000)
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val pdfPage = pdf.startPage(info)
                val dst = android.graphics.Rect(0, 0, pageW, pageH)
                pdfPage.canvas.drawColor(AndroidColor.WHITE)
                pdfPage.canvas.drawBitmap(rendered, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                pdf.finishPage(pdfPage)
            } finally {
                rendered.recycle()
            }
        }
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            pdf.writeTo(out)
        } ?: throw IllegalStateException("Unable to write to destination PDF.")
    } finally {
        pdf.close()
    }
}
