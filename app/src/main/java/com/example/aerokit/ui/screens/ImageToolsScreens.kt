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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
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
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalBytes by remember { mutableLongStateOf(0L) }
    var quality by rememberSaveable { mutableFloatStateOf(75f) }
    var useWebp by rememberSaveable { mutableStateOf(false) }
    var compressedData by remember { mutableStateOf<ByteArray?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sourceBitmap, quality, useWebp) {
        val bmp = sourceBitmap ?: return@LaunchedEffect
        compressedData = withContext(Dispatchers.Default) {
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
            bmp.compress(format, quality.roundToInt().coerceIn(10, 100), out)
            out.toByteArray()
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
                statusMessage = null
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val payload = compressedData
        if (destUri != null && payload != null) {
            scope.launch(Dispatchers.IO) {
                context.contentResolver.openOutputStream(destUri)?.use { it.write(payload) }
                withContext(Dispatchers.Main) {
                    statusMessage = "Saved compressed image (${formatKb(payload.size.toLong())})."
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Image Compressor",
        subtitle = "Reduce JPEG or WebP file size",
        tool = AeroTool.IMAGE_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            Button(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (sourceBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        sourceBitmap?.let { bmp ->
            item {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }

            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Quality: ${quality.roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Slider(
                            value = quality,
                            onValueChange = { quality = it },
                            valueRange = 10f..100f
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassChip(
                                label = "JPEG",
                                selected = !useWebp,
                                onClick = { useWebp = false }
                            )
                            LiquidGlassChip(
                                label = "WebP",
                                selected = useWebp,
                                onClick = { useWebp = true }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Original: ${formatKb(originalBytes)}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Estimated: ${formatKb((compressedData?.size ?: 0).toLong())}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                val ext = if (useWebp) "webp" else "jpg"
                                saveLauncher.launch("aerokit_compressed_${System.currentTimeMillis()}.$ext")
                            },
                            enabled = compressedData != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Save Compressed Image")
                        }
                        statusMessage?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var targetWidth by rememberSaveable { mutableStateOf("") }
    var targetHeight by rememberSaveable { mutableStateOf("") }
    var lockAspect by rememberSaveable { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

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
                }
                statusMessage = null
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val bmp = sourceBitmap
        val w = targetWidth.toIntOrNull()?.coerceIn(1, 4096)
        val h = targetHeight.toIntOrNull()?.coerceIn(1, 4096)
        if (destUri != null && bmp != null && w != null && h != null) {
            scope.launch(Dispatchers.IO) {
                val resized = Bitmap.createScaledBitmap(bmp, w, h, true)
                try {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        resized.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    withContext(Dispatchers.Main) {
                        statusMessage = "Saved resized PNG (${w} × ${h}px)."
                    }
                } finally {
                    if (resized !== bmp) resized.recycle()
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Image Resizer",
        subtitle = "Scale dimensions accurately",
        tool = AeroTool.IMAGE_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            Button(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (sourceBitmap == null) "Select Photo" else "Change Photo")
            }
        }

        sourceBitmap?.let { bmp ->
            item {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }

            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Original: ${bmp.width} × ${bmp.height} px",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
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
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lock aspect ratio", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = lockAspect, onCheckedChange = { lockAspect = it })
                        }
                        Button(
                            onClick = {
                                saveLauncher.launch("aerokit_resized_${System.currentTimeMillis()}.png")
                            },
                            enabled = (targetWidth.toIntOrNull() ?: 0) > 0 && (targetHeight.toIntOrNull() ?: 0) > 0,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Export Resized PNG")
                        }
                        statusMessage?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedRatio by rememberSaveable { mutableStateOf("1:1") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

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
                sourceBitmap = withContext(Dispatchers.IO) { loadScaledBitmap(context, uri, maxDim = 2000) }
                statusMessage = null
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val bmp = croppedPreview
        if (destUri != null && bmp != null) {
            scope.launch(Dispatchers.IO) {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                withContext(Dispatchers.Main) {
                    statusMessage = "Saved cropped image (${bmp.width} × ${bmp.height}px)."
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Image Cropper",
        subtitle = "Aspect-ratio center crop & export",
        tool = AeroTool.IMAGE_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            Button(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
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
                        LiquidGlassChip(
                            label = label,
                            selected = selectedRatio == label,
                            onClick = { selectedRatio = label },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item {
                Image(
                    bitmap = croppedPreview.asImageBitmap(),
                    contentDescription = "Cropped preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            item {
                Button(
                    onClick = {
                        saveLauncher.launch("aerokit_cropped_${System.currentTimeMillis()}.png")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save Cropped PNG (${croppedPreview.width} × ${croppedPreview.height})")
                }
                statusMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun ColorPickerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var red by rememberSaveable { mutableIntStateOf(47) }
    var green by rememberSaveable { mutableIntStateOf(127) }
    var blue by rememberSaveable { mutableIntStateOf(245) }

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
        subtitle = "Sample pixels from photos or tune RGB",
        tool = AeroTool.COLOR_PICKER,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedButton(
                onClick = {
                    pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (sourceBitmap == null) "Pick Photo to Sample Color" else "Change Photo")
            }
        }

        sourceBitmap?.let { bmp ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tap anywhere on the image to sample its pixel color",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Tap to sample color",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .onSizeChanged { boxSize = it }
                            .pointerInput(bmp, boxSize) {
                                detectTapGestures { offset ->
                                    if (boxSize.width > 0 && boxSize.height > 0) {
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(red, green, blue))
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
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column {
                    Text("Red: $red", style = MaterialTheme.typography.labelMedium)
                    Slider(value = red.toFloat(), onValueChange = { red = it.roundToInt() }, valueRange = 0f..255f)
                    Text("Green: $green", style = MaterialTheme.typography.labelMedium)
                    Slider(value = green.toFloat(), onValueChange = { green = it.roundToInt() }, valueRange = 0f..255f)
                    Text("Blue: $blue", style = MaterialTheme.typography.labelMedium)
                    Slider(value = blue.toFloat(), onValueChange = { blue = it.roundToInt() }, valueRange = 0f..255f)
                }
            }
        }
    }
}
