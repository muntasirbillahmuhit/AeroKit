package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.core.graphics.toColorInt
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
import java.util.Locale
import kotlin.math.roundToInt

private fun loadBitmapFromUri(context: android.content.Context, uri: Uri, maxDim: Int = 2048): Pair<Bitmap, Long>? {
    return runCatching {
        var fileSize = 0L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) fileSize = cursor.getLong(0)
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) } ?: return null
        bmp to fileSize
    }.getOrNull()
}

@Composable
fun ImageCompressorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("image_compressor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var sourceBytes by remember { mutableLongStateOf(0L) }
    var quality by remember { mutableFloatStateOf(72f) }
    var useWebp by remember { mutableStateOf(false) }
    var outBytes by remember { mutableStateOf<ByteArray?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { loadBitmapFromUri(ctx, uri) }
            if (loaded != null) {
                sourceBmp = loaded.first
                sourceBytes = loaded.second
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(if (useWebp) "image/webp" else "image/jpeg"),
    ) { uri ->
        val data = outBytes ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                        ?: error("Unable to open destination file")
                }
                vm.showToast("Compressed image saved", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save image", ToastTone.ERROR) }
        }
    }

    LaunchedEffect(sourceBmp, quality, useWebp) {
        val bmp = sourceBmp ?: return@LaunchedEffect
        delay(80L)
        val q = quality.roundToInt()
        val (bytes, decoded) = withContext(Dispatchers.Default) {
            val baos = ByteArrayOutputStream()
            val fmt = if (useWebp) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            } else Bitmap.CompressFormat.JPEG
            bmp.compress(fmt, q, baos)
            val data = baos.toByteArray()
            data to BitmapFactory.decodeByteArray(data, 0, data.size)
        }
        outBytes = bytes
        previewBmp = decoded
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton(
                    text = "Choose Image",
                    icon = Icons.Outlined.Upload,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                AeroChip("JPEG", !useWebp, { useWebp = false })
                AeroChip("WebP", useWebp, { useWebp = true })
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("QUALITY", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                Text("${quality.roundToInt()}%", color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Slider(
                value = quality,
                onValueChange = { quality = it },
                valueRange = 10f..98f,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
            )
            val ob = outBytes
            if (sourceBytes > 0 && ob != null) {
                val delta = (((sourceBytes - ob.size).toDouble() / sourceBytes) * 100.0).roundToInt()
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Original", formatBytes(sourceBytes), Modifier.weight(1f))
                    StatTile("Output", formatBytes(ob.size.toLong()), Modifier.weight(1f))
                    StatTile("Delta", if (delta >= 0) "-$delta%" else "+${-delta}%", Modifier.weight(1f))
                }
            }
        }

        previewBmp?.let { bmp ->
            AeroCard {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Compressed preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(c.bg),
                )
                Spacer(Modifier.height(12.dp))
                AeroButton(
                    text = "Save Compressed Image",
                    icon = Icons.Outlined.Download,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = { saveLauncher.launch("aerokit_compressed.${if (useWebp) "webp" else "jpg"}") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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

    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var widthTxt by remember { mutableStateOf("800") }
    var heightTxt by remember { mutableStateOf("600") }
    var lockAspect by remember { mutableStateOf(true) }
    var aspect by remember { mutableDoubleStateOf(4.0 / 3.0) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) { loadBitmapFromUri(ctx, uri) }?.let { (bmp, _) ->
                sourceBmp = bmp
                widthTxt = bmp.width.toString()
                heightTxt = bmp.height.toString()
                aspect = bmp.width.toDouble() / maxOf(1, bmp.height)
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bmp = sourceBmp ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        val w = (widthTxt.toIntOrNull() ?: bmp.width).coerceIn(1, 4096)
        val h = (heightTxt.toIntOrNull() ?: bmp.height).coerceIn(1, 4096)
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val scaled = bmp.scale(w, h)
                    try {
                        ctx.contentResolver.openOutputStream(uri)?.use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            ?: error("Unable to open destination file")
                    } finally {
                        if (scaled !== bmp) scaled.recycle()
                    }
                }
                vm.showToast("Saved ${w}×${h} PNG", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save resized image", ToastTone.ERROR) }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                AeroButton("Choose Image", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                sourceBmp?.let {
                    Text("${it.width} × ${it.height} px", color = c.muted, fontFamily = AeroMono, fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroTextField(
                    value = widthTxt,
                    onValueChange = { v ->
                        widthTxt = v.filter(Char::isDigit)
                        val w = widthTxt.toIntOrNull()
                        if (lockAspect && w != null && w > 0) heightTxt = maxOf(1, (w / aspect).roundToInt()).toString()
                    },
                    label = "Width (px)", mono = true, modifier = Modifier.weight(1f),
                )
                AeroTextField(
                    value = heightTxt,
                    onValueChange = { v ->
                        heightTxt = v.filter(Char::isDigit)
                        val h = heightTxt.toIntOrNull()
                        if (lockAspect && h != null && h > 0) widthTxt = maxOf(1, (h * aspect).roundToInt()).toString()
                    },
                    label = "Height (px)", mono = true, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            ToggleSwitchRow("Lock aspect ratio", lockAspect, { lockAspect = it })
            if (sourceBmp != null) {
                Spacer(Modifier.height(12.dp))
                AeroButton("Export Resized PNG", icon = Icons.Outlined.Download, variant = AeroButtonVariant.ACCENT, onClick = {
                    saveLauncher.launch("aerokit_${widthTxt}x${heightTxt}.png")
                }, modifier = Modifier.fillMaxWidth())
            }
        }
        sourceBmp?.let { bmp ->
            AeroCard {
                Image(bmp.asImageBitmap(), contentDescription = "Source image", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).clip(RoundedCornerShape(12.dp)))
            }
        }
    }
}

@Composable
fun ImageCropperTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("image_cropper")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    val ratios = remember { listOf("1:1" to 1f, "4:3" to 4f / 3f, "16:9" to 16f / 9f, "3:4" to 3f / 4f, "9:16" to 9f / 16f) }
    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var selectedRatio by remember { mutableStateOf("1:1") }

    val croppedBmp = remember(sourceBmp, selectedRatio) {
        val bmp = sourceBmp ?: return@remember null
        val target = ratios.find { it.first == selectedRatio }?.second ?: 1f
        val cur = bmp.width.toFloat() / bmp.height.toFloat()
        val (cw, ch) = if (cur > target) (bmp.height * target).roundToInt() to bmp.height
        else bmp.width to (bmp.width / target).roundToInt()
        val x = ((bmp.width - cw) / 2).coerceAtLeast(0)
        val y = ((bmp.height - ch) / 2).coerceAtLeast(0)
        runCatching { Bitmap.createBitmap(bmp, x, y, cw.coerceAtMost(bmp.width - x), ch.coerceAtMost(bmp.height - y)) }.getOrNull()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) { loadBitmapFromUri(ctx, uri) }?.let { sourceBmp = it.first }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bmp = croppedBmp ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        ?: error("Unable to open destination file")
                }
                vm.showToast("Cropped image saved", ToastTone.OK)
            }.onFailure { vm.showToast("Failed to save image", ToastTone.ERROR) }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            AeroButton("Choose Image", icon = Icons.Outlined.Upload, variant = AeroButtonVariant.SECONDARY, onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            })
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ratios.forEach { (label, _) -> AeroChip(label, selectedRatio == label, { selectedRatio = label }) }
            }
        }

        croppedBmp?.let { bmp ->
            AeroCard {
                Text("CENTER CROP PREVIEW · ${bmp.width} × ${bmp.height} PX", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Spacer(Modifier.height(10.dp))
                Image(bmp.asImageBitmap(), contentDescription = "Cropped preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(c.bg))
                Spacer(Modifier.height(12.dp))
                AeroButton("Save Cropped PNG", icon = Icons.Outlined.Download, variant = AeroButtonVariant.ACCENT, onClick = {
                    saveLauncher.launch("aerokit_crop_${selectedRatio.replace(":", "x")}.png")
                }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun ColorPickerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("color_picker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var r by remember { mutableFloatStateOf(215f) }
    var g by remember { mutableFloatStateOf(25f) }
    var b by remember { mutableFloatStateOf(32f) }
    var sampleBmp by remember { mutableStateOf<Bitmap?>(null) }
    var swatches by remember { mutableStateOf(vm.storage.loadColorSwatches()) }

    val hex = remember(r, g, b) {
        String.format(Locale.US, "#%02X%02X%02X", r.roundToInt(), g.roundToInt(), b.roundToInt())
    }
    val rgb = remember(r, g, b) { "rgb(${r.roundToInt()}, ${g.roundToInt()}, ${b.roundToInt()})" }
    val color = Color(r.roundToInt(), g.roundToInt(), b.roundToInt())

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) { loadBitmapFromUri(ctx, uri, 1024) }?.let { sampleBmp = it.first }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(hex, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(rgb, color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CopyButton(text = hex, onCopy = { vm.copyText(it) }, label = "HEX")
                    AeroButton("Save", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = {
                        val next = (listOf(hex) + swatches.filterNot { it == hex }).take(20)
                        swatches = next
                        vm.storage.saveColorSwatches(next)
                        vm.showToast("Saved $hex", ToastTone.OK)
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            ColorChannelSlider("R", r, { r = it }, Color(0xFFD71920))
            ColorChannelSlider("G", g, { g = it }, Color(0xFF15803D))
            ColorChannelSlider("B", b, { b = it }, Color(0xFF2563EB))
        }

        AeroCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("SAMPLE FROM PHOTO", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                AeroButton("Pick Photo", icon = Icons.Outlined.Colorize, variant = AeroButtonVariant.SECONDARY, compact = true, onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
            }
            sampleBmp?.let { bmp ->
                Spacer(Modifier.height(10.dp))
                Text("Tap anywhere on the image to pick a pixel color.", color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Tap to sample color",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .pointerInput(bmp) {
                            detectTapGestures { offset ->
                                val px = ((offset.x / size.width) * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
                                val py = ((offset.y / size.height) * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                                val pixel = bmp[px, py]
                                r = AndroidColor.red(pixel).toFloat()
                                g = AndroidColor.green(pixel).toFloat()
                                b = AndroidColor.blue(pixel).toFloat()
                                vm.haptic(8L)
                            }
                        },
                )
            }
        }

        if (swatches.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader("Saved Swatches", count = "${swatches.size}")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    swatches.forEach { s ->
                        val parsed = runCatching { s.toColorInt() }.getOrDefault(AndroidColor.BLACK)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                r = AndroidColor.red(parsed).toFloat()
                                g = AndroidColor.green(parsed).toFloat()
                                b = AndroidColor.blue(parsed).toFloat()
                                vm.copyText(s)
                            },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(parsed))
                                    .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(s, color = c.muted, fontFamily = AeroMono, fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannelSlider(label: String, value: Float, onChange: (Float) -> Unit, color: Color) {
    val c = AeroTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(20.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = c.surface2),
            modifier = Modifier.weight(1f),
        )
        Text("${value.roundToInt()}", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp, modifier = Modifier.width(34.dp))
    }
}
