package com.example.aerokit.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

internal data class ImageMetadata(
    val width: Int,
    val height: Int,
    val orientation: Int,
    val sizeBytes: Long
)

private sealed interface DecodeResult {
    data class Success(val bitmap: Bitmap) : DecodeResult
    data object OutOfMemory : DecodeResult
    data object Failed : DecodeResult
}

internal fun calculateUprightDimensions(width: Int, height: Int, orientation: Int): Pair<Int, Int> {
    return when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90,
        ExifInterface.ORIENTATION_ROTATE_270,
        ExifInterface.ORIENTATION_TRANSPOSE,
        ExifInterface.ORIENTATION_TRANSVERSE -> height to width
        else -> width to height
    }
}

internal fun calculateCenterCropBounds(
    srcWidth: Int,
    srcHeight: Int,
    targetRatio: Float
): IntArray {
    if (srcWidth <= 0 || srcHeight <= 0 || targetRatio <= 0f) return intArrayOf(0, 0, 0, 0)
    val srcRatio = srcWidth.toFloat() / srcHeight.toFloat()
    val cropW: Int
    val cropH: Int
    if (srcRatio > targetRatio) {
        cropH = srcHeight
        cropW = (cropH * targetRatio).roundToInt().coerceIn(1, srcWidth)
    } else {
        cropW = srcWidth
        cropH = (cropW / targetRatio).roundToInt().coerceIn(1, srcHeight)
    }
    val x = ((srcWidth - cropW) / 2).coerceAtLeast(0)
    val y = ((srcHeight - cropH) / 2).coerceAtLeast(0)
    return intArrayOf(x, y, cropW, cropH)
}

private fun readExifOrientation(context: Context, uri: Uri): Int {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }
}

private fun readImageMetadata(context: Context, uri: Uri): ImageMetadata? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val orientation = readExifOrientation(context, uri)
        val (uprightW, uprightH) = calculateUprightDimensions(bounds.outWidth, bounds.outHeight, orientation)
        ImageMetadata(
            width = uprightW,
            height = uprightH,
            orientation = orientation,
            sizeBytes = queryUriSizeBytes(context, uri)
        )
    } catch (_: Exception) {
        null
    }
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.setRotate(180f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        else -> return bitmap
    }
    return try {
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        rotated
    } catch (oom: OutOfMemoryError) {
        bitmap.recycle()
        throw oom
    }
}

private fun loadPreviewBitmap(context: Context, uri: Uri, maxDim: Int = 1280): DecodeResult {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return DecodeResult.Failed
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return DecodeResult.Failed
        val orientation = readExifOrientation(context, uri)
        DecodeResult.Success(applyExifOrientation(raw, orientation))
    } catch (_: OutOfMemoryError) {
        DecodeResult.OutOfMemory
    } catch (_: Exception) {
        DecodeResult.Failed
    }
}

private fun loadFullResolutionBitmap(context: Context, uri: Uri): DecodeResult {
    return try {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 1
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return DecodeResult.Failed
        val orientation = readExifOrientation(context, uri)
        DecodeResult.Success(applyExifOrientation(raw, orientation))
    } catch (_: OutOfMemoryError) {
        DecodeResult.OutOfMemory
    } catch (_: Exception) {
        DecodeResult.Failed
    }
}

private class CountingOutputStream(private val delegate: OutputStream) : OutputStream() {
    var byteCount: Long = 0L
        private set

    override fun write(b: Int) {
        delegate.write(b)
        byteCount++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        delegate.write(b, off, len)
        byteCount += len
    }

    override fun flush() = delegate.flush()
    override fun close() = delegate.close()
}

private fun queryUriSizeBytes(context: Context, uri: Uri): Long {
    return try {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
    } catch (_: Exception) {
        0L
    }
}

private fun formatKb(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    return if (bytes >= 1024 * 1024) {
        String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    } else {
        String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    }
}

private fun resolveCompressFormat(useWebp: Boolean): Bitmap.CompressFormat {
    return if (useWebp) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    } else {
        Bitmap.CompressFormat.JPEG
    }
}

@Composable
fun ImageCompressorScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalWidth by remember { mutableIntStateOf(0) }
    var originalHeight by remember { mutableIntStateOf(0) }
    var originalBytes by remember { mutableLongStateOf(0L) }
    var quality by rememberSaveable { mutableFloatStateOf(75f) }
    var useWebp by rememberSaveable { mutableStateOf(false) }
    var estimatedBytes by remember { mutableLongStateOf(0L) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(previewBitmap, quality, useWebp, originalWidth, originalHeight) {
        val bmp = previewBitmap ?: return@LaunchedEffect
        if (bmp.isRecycled) return@LaunchedEffect
        estimatedBytes = withContext(Dispatchers.Default) {
            try {
                val out = ByteArrayOutputStream()
                val format = resolveCompressFormat(useWebp)
                if (bmp.compress(format, quality.roundToInt().coerceIn(10, 100), out)) {
                    val previewBytes = out.size().toLong()
                    val previewPixels = bmp.width.toDouble() * bmp.height.toDouble()
                    val origPixels = originalWidth.toDouble() * originalHeight.toDouble()
                    if (previewPixels > 0.0 && origPixels > previewPixels) {
                        // Scale estimate proportionally from preview so export remains full-res
                        (previewBytes * (origPixels / previewPixels) * 0.85).toLong().coerceAtLeast(previewBytes)
                    } else {
                        previewBytes
                    }
                } else {
                    0L
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                0L
            } catch (_: Exception) {
                0L
            }
        }
    }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val metadata = withContext(Dispatchers.IO) { readImageMetadata(context, uri) }
                val decode = withContext(Dispatchers.IO) { loadPreviewBitmap(context, uri, maxDim = 1280) }
                when (decode) {
                    is DecodeResult.Success -> {
                        selectedUri = uri
                        previewBitmap = decode.bitmap
                        originalWidth = metadata?.width ?: decode.bitmap.width
                        originalHeight = metadata?.height ?: decode.bitmap.height
                        originalBytes = metadata?.sizeBytes ?: queryUriSizeBytes(context, uri)
                        statusIsError = false
                        statusMessage = null
                    }
                    DecodeResult.OutOfMemory -> {
                        selectedUri = null
                        previewBitmap = null
                        statusIsError = true
                        statusMessage = "Not enough memory to preview this image."
                    }
                    DecodeResult.Failed -> {
                        selectedUri = null
                        previewBitmap = null
                        statusIsError = true
                        statusMessage = "Unable to decode the selected image."
                    }
                }
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val srcUri = selectedUri
        if (destUri != null && srcUri != null) {
            isSaving = true
            scope.launch(Dispatchers.IO) {
                var fullBitmap: Bitmap? = null
                val (msg, isError) = try {
                    when (val decoded = loadFullResolutionBitmap(context, srcUri)) {
                        is DecodeResult.Success -> {
                            fullBitmap = decoded.bitmap
                            val rawOut = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            val countingOut = CountingOutputStream(rawOut)
                            val format = resolveCompressFormat(useWebp)
                            countingOut.use { stream ->
                                if (!decoded.bitmap.compress(format, quality.roundToInt().coerceIn(10, 100), stream)) {
                                    throw IOException("Image encoding failed.")
                                }
                            }
                            "Saved full-resolution image (${decoded.bitmap.width} × ${decoded.bitmap.height}px, ${formatKb(countingOut.byteCount)})." to false
                        }
                        DecodeResult.OutOfMemory -> {
                            "Save failed: Full-resolution image exceeds available memory." to true
                        }
                        DecodeResult.Failed -> {
                            "Save failed: Unable to read the original image." to true
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: OutOfMemoryError) {
                    "Save failed: Full-resolution image exceeds available memory." to true
                } catch (e: Exception) {
                    "Save failed: ${e.message ?: "Unable to write image."}" to true
                } finally {
                    fullBitmap?.takeIf { !it.isRecycled }?.recycle()
                }
                withContext(Dispatchers.Main) {
                    isSaving = false
                    statusIsError = isError
                    statusMessage = msg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Image Compressor",
        subtitle = "JPEG & WEBP COMPRESSION",
        tool = AeroTool.IMAGE_TOOLS,
        onBackClick = onBackClick,
        toolId = "image_compressor"
    ) {
        item {
            AeroPrimaryButton(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (previewBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        previewBitmap?.let { bmp ->
            item {
                val shape = RoundedCornerShape(14.dp)
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(shape)
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, shape)
                )
            }

            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (originalWidth > 0 && originalHeight > 0) {
                            Text(
                                text = "ORIGINAL: $originalWidth × $originalHeight PX",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "COMPRESSION QUALITY",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                            Text(
                                text = "${quality.roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.accent
                            )
                        }
                        AeroSlider(
                            value = quality,
                            onValueChange = { quality = it },
                            valueRange = 10f..100f,
                            useAccent = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AeroChip(
                                label = "JPEG",
                                selected = !useWebp,
                                onClick = { useWebp = false },
                                modifier = Modifier.weight(1f)
                            )
                            AeroChip(
                                label = "WebP",
                                selected = useWebp,
                                onClick = { useWebp = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AeroStatBox(
                                label = "Original",
                                value = formatKb(originalBytes),
                                modifier = Modifier.weight(1f)
                            )
                            AeroStatBox(
                                label = "Estimated",
                                value = formatKb(estimatedBytes),
                                highlightAccent = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        AeroPrimaryButton(
                            onClick = {
                                val ext = if (useWebp) "webp" else "jpg"
                                saveLauncher.launch("aerokit_compressed_${System.currentTimeMillis()}.$ext")
                            },
                            enabled = selectedUri != null && !isSaving,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isSaving) "Saving…" else "Save Compressed Image")
                        }
                        statusMessage?.let {
                            AeroInfoNoticeCard(text = it, isError = statusIsError)
                        }
                    }
                }
            }
        } ?: statusMessage?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = statusIsError)
            }
        }
    }
}

@Composable
fun ImageResizerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalWidth by remember { mutableIntStateOf(0) }
    var originalHeight by remember { mutableIntStateOf(0) }
    var targetWidth by rememberSaveable { mutableStateOf("") }
    var targetHeight by rememberSaveable { mutableStateOf("") }
    var lockAspect by rememberSaveable { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val metadata = withContext(Dispatchers.IO) { readImageMetadata(context, uri) }
                val decode = withContext(Dispatchers.IO) { loadPreviewBitmap(context, uri, maxDim = 1280) }
                when (decode) {
                    is DecodeResult.Success -> {
                        selectedUri = uri
                        previewBitmap = decode.bitmap
                        val w = metadata?.width ?: decode.bitmap.width
                        val h = metadata?.height ?: decode.bitmap.height
                        originalWidth = w
                        originalHeight = h
                        targetWidth = w.toString()
                        targetHeight = h.toString()
                        statusIsError = false
                        statusMessage = null
                    }
                    DecodeResult.OutOfMemory -> {
                        selectedUri = null
                        previewBitmap = null
                        statusIsError = true
                        statusMessage = "Not enough memory to preview this image."
                    }
                    DecodeResult.Failed -> {
                        selectedUri = null
                        previewBitmap = null
                        statusIsError = true
                        statusMessage = "Unable to decode the selected image."
                    }
                }
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val srcUri = selectedUri
        val w = targetWidth.toIntOrNull()?.coerceIn(1, 8192)
        val h = targetHeight.toIntOrNull()?.coerceIn(1, 8192)
        if (destUri != null && srcUri != null && w != null && h != null) {
            isSaving = true
            scope.launch(Dispatchers.IO) {
                var fullBitmap: Bitmap? = null
                var resized: Bitmap? = null
                val (msg, isError) = try {
                    when (val decoded = loadFullResolutionBitmap(context, srcUri)) {
                        is DecodeResult.Success -> {
                            fullBitmap = decoded.bitmap
                            val scaled = Bitmap.createScaledBitmap(decoded.bitmap, w, h, true)
                            resized = scaled
                            val out = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            out.use { stream ->
                                if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                                    throw IOException("PNG encoding failed.")
                                }
                            }
                            "Saved resized PNG ($w × ${h}px)." to false
                        }
                        DecodeResult.OutOfMemory -> {
                            "Save failed: Target or source resolution exceeds available memory." to true
                        }
                        DecodeResult.Failed -> {
                            "Save failed: Unable to read the original image." to true
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: OutOfMemoryError) {
                    "Save failed: Target resolution ($w × ${h}px) exceeds available memory." to true
                } catch (e: Exception) {
                    "Save failed: ${e.message ?: "Unable to write image."}" to true
                } finally {
                    if (resized != null && resized !== fullBitmap && !resized.isRecycled) resized.recycle()
                    if (fullBitmap != null && !fullBitmap.isRecycled) fullBitmap.recycle()
                }
                withContext(Dispatchers.Main) {
                    isSaving = false
                    statusIsError = isError
                    statusMessage = msg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Image Resizer",
        subtitle = "EXACT PIXEL SCALING",
        tool = AeroTool.IMAGE_TOOLS,
        onBackClick = onBackClick,
        toolId = "image_resizer"
    ) {
        item {
            AeroPrimaryButton(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (previewBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        previewBitmap?.let { bmp ->
            item {
                val shape = RoundedCornerShape(14.dp)
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .clip(shape)
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, shape)
                )
            }

            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "ORIGINAL: $originalWidth × $originalHeight PX",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = targetWidth,
                                onValueChange = { raw ->
                                    val filtered = raw.filter(Char::isDigit)
                                    targetWidth = filtered
                                    if (lockAspect) {
                                        val w = filtered.toIntOrNull()
                                        if (w != null && originalWidth > 0) {
                                            targetHeight = ((w.toDouble() * originalHeight) / originalWidth).roundToInt().coerceAtLeast(1).toString()
                                        }
                                    }
                                },
                                label = { Text("Width (px)") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = targetHeight,
                                onValueChange = { raw ->
                                    val filtered = raw.filter(Char::isDigit)
                                    targetHeight = filtered
                                    if (lockAspect) {
                                        val h = filtered.toIntOrNull()
                                        if (h != null && originalHeight > 0) {
                                            targetWidth = ((h.toDouble() * originalWidth) / originalHeight).roundToInt().coerceAtLeast(1).toString()
                                        }
                                    }
                                },
                                label = { Text("Height (px)") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                        }
                        AeroDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lock aspect ratio", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Switch(
                                checked = lockAspect,
                                onCheckedChange = {
                                    AeroHaptics.tick(context)
                                    lockAspect = it
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent,
                                    uncheckedThumbColor = palette.textSecondary,
                                    uncheckedTrackColor = palette.surfaceSecondary,
                                    uncheckedBorderColor = palette.divider
                                )
                            )
                        }
                        AeroPrimaryButton(
                            onClick = {
                                saveLauncher.launch("aerokit_resized_${System.currentTimeMillis()}.png")
                            },
                            enabled = selectedUri != null && !isSaving && (targetWidth.toIntOrNull() ?: 0) > 0 && (targetHeight.toIntOrNull() ?: 0) > 0,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isSaving) "Exporting…" else "Export Resized PNG")
                        }
                        statusMessage?.let {
                            AeroInfoNoticeCard(text = it, isError = statusIsError)
                        }
                    }
                }
            }
        } ?: statusMessage?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = statusIsError)
            }
        }
    }
}

@Composable
fun ImageCropperScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalWidth by remember { mutableIntStateOf(0) }
    var originalHeight by remember { mutableIntStateOf(0) }
    var selectedRatio by rememberSaveable { mutableStateOf("1:1") }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val ratios = remember {
        listOf(
            "1:1" to 1f,
            "4:3" to (4f / 3f),
            "16:9" to (16f / 9f),
            "3:4" to (3f / 4f)
        )
    }

    val targetRatio = ratios.firstOrNull { it.first == selectedRatio }?.second ?: 1f

    val fullCropBounds = remember(originalWidth, originalHeight, targetRatio) {
        calculateCenterCropBounds(originalWidth, originalHeight, targetRatio)
    }

    val croppedPreview = remember(previewBitmap, targetRatio) {
        val bmp = previewBitmap ?: return@remember null
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return@remember null
        try {
            val bounds = calculateCenterCropBounds(bmp.width, bmp.height, targetRatio)
            Bitmap.createBitmap(bmp, bounds[0], bounds[1], bounds[2], bounds[3])
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val metadata = withContext(Dispatchers.IO) { readImageMetadata(context, uri) }
                val decode = withContext(Dispatchers.IO) { loadPreviewBitmap(context, uri, maxDim = 1280) }
                when (decode) {
                    is DecodeResult.Success -> {
                        selectedUri = uri
                        previewBitmap = decode.bitmap
                        originalWidth = metadata?.width ?: decode.bitmap.width
                        originalHeight = metadata?.height ?: decode.bitmap.height
                        statusIsError = false
                        statusMessage = null
                    }
                    DecodeResult.OutOfMemory -> {
                        selectedUri = null
                        previewBitmap = null
                        statusIsError = true
                        statusMessage = "Not enough memory to preview this image."
                    }
                    DecodeResult.Failed -> {
                        selectedUri = null
                        previewBitmap = null
                        statusIsError = true
                        statusMessage = "Unable to decode the selected image."
                    }
                }
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val srcUri = selectedUri
        if (destUri != null && srcUri != null) {
            isSaving = true
            scope.launch(Dispatchers.IO) {
                var fullBitmap: Bitmap? = null
                var cropped: Bitmap? = null
                val (msg, isError) = try {
                    when (val decoded = loadFullResolutionBitmap(context, srcUri)) {
                        is DecodeResult.Success -> {
                            fullBitmap = decoded.bitmap
                            val bounds = calculateCenterCropBounds(decoded.bitmap.width, decoded.bitmap.height, targetRatio)
                            val cropBmp = Bitmap.createBitmap(decoded.bitmap, bounds[0], bounds[1], bounds[2], bounds[3])
                            cropped = cropBmp
                            val out = context.contentResolver.openOutputStream(destUri)
                                ?: throw IOException("Unable to open destination file.")
                            out.use { stream ->
                                if (!cropBmp.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                                    throw IOException("PNG encoding failed.")
                                }
                            }
                            "Saved cropped image (${cropBmp.width} × ${cropBmp.height}px)." to false
                        }
                        DecodeResult.OutOfMemory -> {
                            "Save failed: Full-resolution image exceeds available memory." to true
                        }
                        DecodeResult.Failed -> {
                            "Save failed: Unable to read the original image." to true
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: OutOfMemoryError) {
                    "Save failed: Full-resolution image exceeds available memory." to true
                } catch (e: Exception) {
                    "Save failed: ${e.message ?: "Unable to write image."}" to true
                } finally {
                    if (cropped != null && cropped !== fullBitmap && !cropped.isRecycled) cropped.recycle()
                    if (fullBitmap != null && !fullBitmap.isRecycled) fullBitmap.recycle()
                }
                withContext(Dispatchers.Main) {
                    isSaving = false
                    statusIsError = isError
                    statusMessage = msg
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Image Cropper",
        subtitle = "ASPECT-RATIO CENTER CROP",
        tool = AeroTool.IMAGE_TOOLS,
        onBackClick = onBackClick,
        toolId = "image_cropper"
    ) {
        item {
            AeroPrimaryButton(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (previewBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        if (croppedPreview != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ratios.forEach { (label, _) ->
                        AeroChip(
                            label = label,
                            selected = selectedRatio == label,
                            onClick = { selectedRatio = label },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item {
                val shape = RoundedCornerShape(14.dp)
                Image(
                    bitmap = croppedPreview.asImageBitmap(),
                    contentDescription = "Cropped preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(shape)
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, shape)
                )
            }
            item {
                AeroPrimaryButton(
                    onClick = {
                        saveLauncher.launch("aerokit_cropped_${System.currentTimeMillis()}.png")
                    },
                    enabled = selectedUri != null && !isSaving,
                    useAccent = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isSaving) "Saving…"
                        else "Save Cropped PNG (${fullCropBounds[2]} × ${fullCropBounds[3]})"
                    )
                }
                statusMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    AeroInfoNoticeCard(text = it, isError = statusIsError)
                }
            }
        } else {
            statusMessage?.let { msg ->
                item {
                    AeroInfoNoticeCard(text = msg, isError = statusIsError)
                }
            }
        }
    }
}

@Composable
fun ColorPickerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var red by rememberSaveable { mutableIntStateOf(229) }
    var green by rememberSaveable { mutableIntStateOf(57) }
    var blue by rememberSaveable { mutableIntStateOf(53) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                when (val decoded = withContext(Dispatchers.IO) { loadPreviewBitmap(context, uri, maxDim = 1200) }) {
                    is DecodeResult.Success -> {
                        sourceBitmap = decoded.bitmap
                        errorMessage = null
                    }
                    DecodeResult.OutOfMemory -> {
                        errorMessage = "Not enough memory to load this image."
                    }
                    DecodeResult.Failed -> {
                        errorMessage = "Unable to decode the selected image."
                    }
                }
            }
        }
    }

    val hexString = remember(red, green, blue) {
        String.format(Locale.US, "#%02X%02X%02X", red, green, blue)
    }
    val rgbString = "rgb($red, $green, $blue)"

    ToolScreenScaffold(
        title = "Color Picker",
        subtitle = "PIXEL SAMPLER & RGB TUNER",
        tool = AeroTool.COLOR_PICKER,
        onBackClick = onBackClick,
        toolId = "color_picker"
    ) {
        item {
            AeroSecondaryButton(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (sourceBitmap == null) "Pick Photo to Sample Color" else "Change Photo")
            }
        }

        errorMessage?.let { msg ->
            item {
                AeroInfoNoticeCard(text = msg, isError = true)
            }
        }

        sourceBitmap?.let { bmp ->
            item {
                val shape = RoundedCornerShape(14.dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tap anywhere on the image to sample its pixel color",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Tap to sample color",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(shape)
                            .background(palette.surfaceSecondary)
                            .border(1.dp, palette.divider, shape)
                            .onSizeChanged { boxSize = it }
                            .pointerInput(bmp, boxSize) {
                                detectTapGestures { offset ->
                                    if (boxSize.width > 0 && boxSize.height > 0 &&
                                        !bmp.isRecycled && bmp.width > 0 && bmp.height > 0
                                    ) {
                                        val scale = min(
                                            boxSize.width.toFloat() / bmp.width,
                                            boxSize.height.toFloat() / bmp.height
                                        )
                                        val renderedW = bmp.width * scale
                                        val renderedH = bmp.height * scale
                                        val padX = (boxSize.width - renderedW) / 2f
                                        val padY = (boxSize.height - renderedH) / 2f
                                        val px = ((offset.x - padX) / scale).roundToInt()
                                        val py = ((offset.y - padY) / scale).roundToInt()
                                        if (px in 0 until bmp.width && py in 0 until bmp.height) {
                                            val pixel = bmp.getPixel(px, py)
                                            red = android.graphics.Color.red(pixel)
                                            green = android.graphics.Color.green(pixel)
                                            blue = android.graphics.Color.blue(pixel)
                                        }
                                    }
                                }
                            }
                    )
                }
            }
        }

        item {
            val shape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(shape)
                    .background(Color(red, green, blue))
                    .border(1.dp, palette.divider, shape)
            )
        }

        item {
            CopyableOutputCard(
                label = "Selected Color",
                output = "$hexString  ·  $rgbString",
                monospace = true
            )
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "R: $red",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textPrimary
                    )
                    AeroSlider(value = red.toFloat(), onValueChange = { red = it.roundToInt() }, valueRange = 0f..255f)
                    Text(
                        text = "G: $green",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textPrimary
                    )
                    AeroSlider(value = green.toFloat(), onValueChange = { green = it.roundToInt() }, valueRange = 0f..255f)
                    Text(
                        text = "B: $blue",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textPrimary
                    )
                    AeroSlider(value = blue.toFloat(), onValueChange = { blue = it.roundToInt() }, valueRange = 0f..255f)
                }
            }
        }
    }
}
