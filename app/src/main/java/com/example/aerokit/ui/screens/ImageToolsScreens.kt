package com.example.aerokit.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    } catch (_: Exception) {
        null
    }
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

@Composable
fun ImageCompressorScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalBytes by remember { mutableLongStateOf(0L) }
    var quality by rememberSaveable { mutableFloatStateOf(75f) }
    var useWebp by rememberSaveable { mutableStateOf(false) }
    var compressedData by remember { mutableStateOf<ByteArray?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(sourceBitmap, quality, useWebp) {
        val bmp = sourceBitmap ?: return@LaunchedEffect
        if (bmp.isRecycled) return@LaunchedEffect
        compressedData = withContext(Dispatchers.Default) {
            try {
                val out = ByteArrayOutputStream()
                val format = if (useWebp) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                } else {
                    Bitmap.CompressFormat.JPEG
                }
                if (bmp.compress(format, quality.roundToInt().coerceIn(10, 100), out)) {
                    out.toByteArray()
                } else {
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { loadScaledBitmap(context, uri) }
                val bytes = withContext(Dispatchers.IO) { queryUriSizeBytes(context, uri) }
                sourceBitmap = bmp
                originalBytes = bytes
                statusIsError = bmp == null
                statusMessage = if (bmp == null) "Unable to decode the selected image." else null
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val payload = compressedData
        if (destUri != null && payload != null) {
            scope.launch(Dispatchers.IO) {
                val (msg, isError) = try {
                    val out = context.contentResolver.openOutputStream(destUri)
                        ?: throw IOException("Unable to open destination file.")
                    out.use { it.write(payload) }
                    "Saved compressed image (${formatKb(payload.size.toLong())})." to false
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Save failed: ${e.message ?: "Unable to write image."}" to true
                }
                withContext(Dispatchers.Main) {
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
                Text(if (sourceBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        sourceBitmap?.let { bmp ->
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
                                value = formatKb((compressedData?.size ?: 0).toLong()),
                                highlightAccent = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        AeroPrimaryButton(
                            onClick = {
                                val ext = if (useWebp) "webp" else "jpg"
                                saveLauncher.launch("aerokit_compressed_${System.currentTimeMillis()}.$ext")
                            },
                            enabled = compressedData != null,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Compressed Image")
                        }
                        statusMessage?.let {
                            AeroInfoNoticeCard(text = it, isError = statusIsError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageResizerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var targetWidth by rememberSaveable { mutableStateOf("") }
    var targetHeight by rememberSaveable { mutableStateOf("") }
    var lockAspect by rememberSaveable { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { loadScaledBitmap(context, uri, maxDim = 2400) }
                sourceBitmap = bmp
                if (bmp != null) {
                    targetWidth = bmp.width.toString()
                    targetHeight = bmp.height.toString()
                    statusIsError = false
                    statusMessage = null
                } else {
                    statusIsError = true
                    statusMessage = "Unable to decode the selected image."
                }
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val bmp = sourceBitmap
        val w = targetWidth.toIntOrNull()?.coerceIn(1, 4096)
        val h = targetHeight.toIntOrNull()?.coerceIn(1, 4096)
        if (destUri != null && bmp != null && !bmp.isRecycled && w != null && h != null) {
            scope.launch(Dispatchers.IO) {
                var resized: Bitmap? = null
                val (msg, isError) = try {
                    val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
                    resized = scaled
                    val out = context.contentResolver.openOutputStream(destUri)
                        ?: throw IOException("Unable to open destination file.")
                    out.use { stream ->
                        if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                            throw IOException("PNG encoding failed.")
                        }
                    }
                    "Saved resized PNG (${w} × ${h}px)." to false
                } catch (e: CancellationException) {
                    throw e
                } catch (_: OutOfMemoryError) {
                    "Save failed: Target resolution (${w} × ${h}px) exceeds available memory." to true
                } catch (e: Exception) {
                    "Save failed: ${e.message ?: "Unable to write image."}" to true
                } finally {
                    if (resized != null && resized !== bmp) resized.recycle()
                }
                withContext(Dispatchers.Main) {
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
                Text(if (sourceBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        sourceBitmap?.let { bmp ->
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
                            text = "ORIGINAL: ${bmp.width} × ${bmp.height} PX",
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
                                        if (w != null && bmp.width > 0) {
                                            targetHeight = ((w.toDouble() * bmp.height) / bmp.width).roundToInt().coerceAtLeast(1).toString()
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
                                        if (h != null && bmp.height > 0) {
                                            targetWidth = ((h.toDouble() * bmp.width) / bmp.height).roundToInt().coerceAtLeast(1).toString()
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
                            enabled = (targetWidth.toIntOrNull() ?: 0) > 0 && (targetHeight.toIntOrNull() ?: 0) > 0,
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Export Resized PNG")
                        }
                        statusMessage?.let {
                            AeroInfoNoticeCard(text = it, isError = statusIsError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageCropperScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedRatio by rememberSaveable { mutableStateOf("1:1") }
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

    val croppedPreview = remember(sourceBitmap, selectedRatio) {
        val bmp = sourceBitmap ?: return@remember null
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return@remember null
        val targetRatio = ratios.firstOrNull { it.first == selectedRatio }?.second ?: 1f
        val srcRatio = bmp.width.toFloat() / bmp.height.toFloat()
        val cropW: Int
        val cropH: Int
        if (srcRatio > targetRatio) {
            cropH = bmp.height
            cropW = (cropH * targetRatio).roundToInt().coerceIn(1, bmp.width)
        } else {
            cropW = bmp.width
            cropH = (cropW / targetRatio).roundToInt().coerceIn(1, bmp.height)
        }
        val x = ((bmp.width - cropW) / 2).coerceAtLeast(0)
        val y = ((bmp.height - cropH) / 2).coerceAtLeast(0)
        Bitmap.createBitmap(bmp, x, y, cropW, cropH)
    }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { loadScaledBitmap(context, uri, maxDim = 2000) }
                sourceBitmap = bmp
                statusIsError = bmp == null
                statusMessage = if (bmp == null) "Unable to decode the selected image." else null
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val bmp = croppedPreview
        if (destUri != null && bmp != null && !bmp.isRecycled) {
            scope.launch(Dispatchers.IO) {
                val (msg, isError) = try {
                    val out = context.contentResolver.openOutputStream(destUri)
                        ?: throw IOException("Unable to open destination file.")
                    out.use { stream ->
                        if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                            throw IOException("PNG encoding failed.")
                        }
                    }
                    "Saved cropped image (${bmp.width} × ${bmp.height}px)." to false
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Save failed: ${e.message ?: "Unable to write image."}" to true
                }
                withContext(Dispatchers.Main) {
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
                Text(if (sourceBitmap == null) "Select Photo" else "Change Photo")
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
                    useAccent = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Cropped PNG (${croppedPreview.width} × ${croppedPreview.height})")
                }
                statusMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    AeroInfoNoticeCard(text = it, isError = statusIsError)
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

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                sourceBitmap = withContext(Dispatchers.IO) { loadScaledBitmap(context, uri, maxDim = 1200) }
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
