package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.get
import androidx.core.graphics.toColorInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.ColorExtractorLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun rgbToHslString(r: Int, g: Int, b: Int): String {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val d = maxC - minC
    val l = (maxC + minC) / 2f
    val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
    val h = when {
        d == 0f -> 0f
        maxC == rf -> 60f * (((gf - bf) / d) % 6f)
        maxC == gf -> 60f * (((bf - rf) / d) + 2f)
        else -> 60f * (((rf - gf) / d) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return "hsl(${h.roundToInt()}, ${(s * 100f).roundToInt()}%, ${(l * 100f).roundToInt()}%)"
}

@Composable
fun ColorPickerTool(vm: AeroViewModel, initialTab: String? = null) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("color_picker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "extract") 1 else 0) }
    var r by remember { mutableFloatStateOf(215f) }
    var g by remember { mutableFloatStateOf(25f) }
    var b by remember { mutableFloatStateOf(32f) }
    var sampleLoaded by remember { mutableStateOf<LoadedImage?>(null) }
    var isLoadingPhoto by remember { mutableStateOf(false) }
    var lastTapNorm by remember { mutableStateOf<Offset?>(null) }
    var swatches by remember { mutableStateOf(vm.storage.loadColorSwatches()) }
    var paletteBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var extractedColors by remember { mutableStateOf<List<ColorExtractorLogic.ExtractedColor>>(emptyList()) }
    var isExtracting by remember { mutableStateOf(false) }

    val rInt = r.roundToInt()
    val gInt = g.roundToInt()
    val bInt = b.roundToInt()
    val hex = remember(rInt, gInt, bInt) { String.format(Locale.US, "#%02X%02X%02X", rInt, gInt, bInt) }
    val rgb = remember(rInt, gInt, bInt) { "rgb($rInt, $gInt, $bInt)" }
    val hsl = remember(rInt, gInt, bInt) { rgbToHslString(rInt, gInt, bInt) }
    val color = Color(rInt, gInt, bInt)
    val onPreview = if (color.luminance() > 0.52f) Color(0xFF111111) else Color.White

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoadingPhoto = true
            val result = withContext(Dispatchers.IO) { loadImageFromUri(ctx, uri, 1024) }
            isLoadingPhoto = false
            if (result != null) {
                sampleLoaded = result
                lastTapNorm = null
            } else {
                vm.showToast("Unable to decode image", ToastTone.ERROR)
            }
        }
    }
    val openPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    val palettePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isExtracting = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Cannot decode image bounds")
                    var sample = 1
                    while (max(bounds.outWidth, bounds.outHeight) / sample > 1280) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                        ?: error("Cannot decode image")
                    try {
                        val smallW = 64
                        val smallH = (64f * bmp.height.toFloat() / max(1f, bmp.width.toFloat())).roundToInt().coerceIn(16, 96)
                        val small = Bitmap.createScaledBitmap(bmp, smallW, smallH, true)
                        val px = IntArray(smallW * smallH)
                        small.getPixels(px, 0, smallW, 0, 0, smallW, smallH)
                        if (small !== bmp) small.recycle()
                        bmp to ColorExtractorLogic.extractDominantColors(px, maxColors = 8)
                    } catch (e: Exception) {
                        bmp.recycle()
                        throw e
                    }
                }.getOrNull()
            }
            if (res != null) {
                paletteBitmap = res.first
                extractedColors = res.second
                vm.haptic(10L)
            } else {
                vm.showToast("Failed to extract colors from image", ToastTone.ERROR)
            }
            isExtracting = false
        }
    }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        SegmentedOptionBar(
            options = listOf("Pick & Blend", "Extract Palette"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.testTag("color_picker_mode_tabs"),
        )

        if (activeTab == 1) {
            val bmp = paletteBitmap
            if (bmp == null) {
                ImageUploadArea(
                    title = "Select an image to extract colors",
                    subtitle = "Finds dominant palette colors with HEX, RGB & HSL values",
                    isLoading = isExtracting,
                    icon = Icons.Outlined.ColorLens,
                    testTag = "color_extractor_picker",
                    onClick = { palettePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
            } else {
                ImageSettingsCard {
                    ImagePreviewFrame(minHeight = 180.dp, maxHeight = 260.dp) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Source palette image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AeroButton(
                        text = "Choose Another Image",
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        onClick = { palettePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (extractedColors.isNotEmpty()) {
                    AeroCard {
                        AeroSectionHeader(title = "Dominant Palette", count = "${extractedColors.size}")
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            extractedColors.forEach { col ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.surface2)
                                        .clickable {
                                            r = col.r.toFloat()
                                            g = col.g.toFloat()
                                            b = col.b.toFloat()
                                            activeTab = 0
                                            vm.haptic(8L)
                                        }
                                        .padding(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(col.r, col.g, col.b))
                                            .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${col.hex}  ·  %.1f%%".format(col.sharePercent), color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("RGB(${col.r}, ${col.g}, ${col.b})", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                                        Text("HSL(${col.hsl})", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                                    }
                                    CopyButton(text = col.hex, label = "HEX", onCopy = { vm.copyText(it, "Copied ${col.hex}") })
                                }
                            }
                        }
                    }
                }
            }
            return@StandardToolScreen
        }

        ImageSettingsCard(contentPadding = PaddingValues(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
                    .background(color)
                    .clickable { vm.copyText(hex) }
                    .padding(16.dp),
            ) {
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = hex,
                        color = onPreview,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                    )
                    Text(
                        text = "Tap preview to copy HEX",
                        color = onPreview.copy(alpha = 0.78f),
                        fontFamily = AeroMono,
                        fontSize = 10.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton(
                    text = "Add to Blend",
                    icon = Icons.Outlined.Add,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = {
                        AeroColorBlendBridge.pendingColors.add(com.example.data.logic.RgbColor(rInt, gInt, bInt))
                        vm.haptic(10L)
                        vm.showToast("Added $hex to blend", ToastTone.OK)
                    },
                    modifier = Modifier.weight(1f).testTag("color_add_to_blend_button"),
                )
                AeroButton(
                    text = "Save Swatch",
                    icon = Icons.Outlined.BookmarkBorder,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = {
                        val next = (listOf(hex) + swatches.filterNot { it == hex }).take(20)
                        swatches = next
                        vm.storage.saveColorSwatches(next)
                        vm.showToast("Saved $hex", ToastTone.OK)
                    },
                    modifier = Modifier.weight(1f).testTag("color_save_swatch_button"),
                )
            }
        }

        ImageSettingsCard(title = "Sample from Photo") {
            val photo = sampleLoaded
            if (photo == null) {
                ImageUploadArea(
                    subtitle = "Tap any pixel to extract its exact color",
                    isLoading = isLoadingPhoto,
                    onClick = openPicker,
                    minHeight = 156.dp,
                )
            } else {
                val bmp = photo.bitmap
                val photoRatio = (bmp.width.toFloat() / max(1, bmp.height).toFloat()).coerceIn(0.45f, 2.5f)
                SelectedImageBar(
                    name = photo.displayName,
                    width = bmp.width,
                    height = bmp.height,
                    fileSizeBytes = photo.fileSizeBytes,
                    onReplace = openPicker,
                    onRemove = {
                        sampleLoaded = null
                        lastTapNorm = null
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tap anywhere on the photo to pick a color.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(photoRatio)
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
                        .pointerInput(bmp) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                lastTapNorm = Offset(nx, ny)
                                val px = (nx * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
                                val py = (ny * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                                val pixel = bmp[px, py]
                                r = AndroidColor.red(pixel).toFloat()
                                g = AndroidColor.green(pixel).toFloat()
                                b = AndroidColor.blue(pixel).toFloat()
                                vm.haptic(8L)
                            }
                        },
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Tap to sample color",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                    lastTapNorm?.let { n ->
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pt = Offset(n.x * size.width, n.y * size.height)
                            drawCircle(Color.Black.copy(alpha = 0.55f), radius = 14.dp.toPx(), center = pt, style = Stroke(3.dp.toPx()))
                            drawCircle(Color.White, radius = 14.dp.toPx(), center = pt, style = Stroke(2.dp.toPx()))
                            drawCircle(color, radius = 6.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        }

        ImageSettingsCard(contentPadding = PaddingValues(0.dp)) {
            ColorValueRow("HEX", hex) { vm.copyText(it) }
            HorizontalDivider(color = c.divider)
            ColorValueRow("RGB", rgb) { vm.copyText(it) }
            HorizontalDivider(color = c.divider)
            ColorValueRow("HSL", hsl) { vm.copyText(it) }
        }

        ImageSettingsCard(title = "Adjust Channels") {
            ColorChannelSlider("R", r, { r = it }, Color(0xFFD71920))
            ColorChannelSlider("G", g, { g = it }, Color(0xFF15803D))
            ColorChannelSlider("B", b, { b = it }, Color(0xFF2563EB))
        }

        if (swatches.isNotEmpty()) {
            ImageSettingsCard(
                title = "Saved Swatches",
                count = "${swatches.size}",
                trailing = {
                    Text(
                        text = "Clear",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        modifier = Modifier
                            .clickable {
                                swatches = emptyList()
                                vm.storage.saveColorSwatches(emptyList())
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    swatches.forEach { s ->
                        val parsed = runCatching { s.toColorInt() }.getOrDefault(AndroidColor.BLACK)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    r = AndroidColor.red(parsed).toFloat()
                                    g = AndroidColor.green(parsed).toFloat()
                                    b = AndroidColor.blue(parsed).toFloat()
                                    vm.copyText(s)
                                }
                                .padding(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(parsed))
                                    .border(1.5.dp, c.divider, CircleShape),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(s, color = c.muted, fontFamily = AeroMono, fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }

        // Integrated Color Blender Section
        ColorBlenderSection(
            vm = vm,
            onUseBlended = { blended ->
                r = blended.r.toFloat()
                g = blended.g.toFloat()
                b = blended.b.toFloat()
            },
        )
    }
}

private object AeroColorBlendBridge {
    val pendingColors = mutableStateListOf<com.example.data.logic.RgbColor>()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorBlenderSection(
    vm: AeroViewModel,
    onUseBlended: (com.example.data.logic.RgbColor) -> Unit,
) {
    val c = AeroTheme.colors
    val colorsToBlend = AeroColorBlendBridge.pendingColors
    var hexInput by remember { mutableStateOf("") }
    var rInput by remember { mutableStateOf("") }
    var gInput by remember { mutableStateOf("") }
    var bInput by remember { mutableStateOf("") }
    var blendedResult by remember { mutableStateOf<com.example.data.logic.RgbColor?>(null) }

    val hexPreview = remember(hexInput) { com.example.data.logic.ColorBlenderLogic.parseHex(hexInput) }
    val rgbPreview = remember(rInput, gInput, bInput) { com.example.data.logic.ColorBlenderLogic.parseRgbInputs(rInput, gInput, bInput) }

    ImageSettingsCard(
        title = "Color Blender",
        count = if (colorsToBlend.isNotEmpty()) "${colorsToBlend.size}" else null,
        trailing = if (colorsToBlend.isNotEmpty()) {
            {
                Text(
                    text = "Clear All",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    modifier = Modifier
                        .clickable {
                            colorsToBlend.clear()
                            blendedResult = null
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("blender_clear_all"),
                )
            }
        } else null,
    ) {
        Text("QUICK ADD", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            com.example.data.logic.ColorBlenderLogic.QUICK_ADD_SWATCHES.forEachIndexed { idx, swatch ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            colorsToBlend.add(swatch)
                            vm.haptic(8L)
                        }
                        .testTag("blender_quick_swatch_$idx"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(swatch.toArgbInt()))
                            .border(1.5.dp, c.divider, CircleShape),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(hexPreview?.let { Color(it.toArgbInt()) } ?: c.surface2)
                    .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
            )
            AeroTextField(
                value = hexInput,
                onValueChange = { hexInput = it.take(7) },
                placeholder = "HEX",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_hex_input"),
            )
            AeroButton(
                text = "Add",
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                onClick = {
                    val parsed = com.example.data.logic.ColorBlenderLogic.parseHex(hexInput)
                    if (parsed != null) {
                        colorsToBlend.add(parsed)
                        hexInput = ""
                        vm.haptic(10L)
                    } else {
                        vm.showToast("Enter a valid HEX color", ToastTone.ERROR)
                    }
                },
                modifier = Modifier.testTag("blender_add_hex_button"),
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroTextField(
                value = rInput,
                onValueChange = { rInput = it.filter(Char::isDigit).take(3) },
                label = "R",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_r_input"),
            )
            AeroTextField(
                value = gInput,
                onValueChange = { gInput = it.filter(Char::isDigit).take(3) },
                label = "G",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_g_input"),
            )
            AeroTextField(
                value = bInput,
                onValueChange = { bInput = it.filter(Char::isDigit).take(3) },
                label = "B",
                mono = true,
                modifier = Modifier.weight(1f).testTag("blender_b_input"),
            )
            AeroButton(
                text = "Add",
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                onClick = {
                    val parsed = com.example.data.logic.ColorBlenderLogic.parseRgbInputs(rInput, gInput, bInput)
                    if (parsed != null) {
                        colorsToBlend.add(parsed)
                        rInput = ""; gInput = ""; bInput = ""
                        vm.haptic(10L)
                    } else {
                        vm.showToast("RGB values must be 0 to 255", ToastTone.ERROR)
                    }
                },
                modifier = Modifier.testTag("blender_add_rgb_button"),
            )
        }
        if (rgbPreview != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(rgbPreview.toArgbInt())),
            )
        }

        if (colorsToBlend.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                colorsToBlend.forEachIndexed { idx, col ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bg)
                            .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                            .padding(start = 10.dp, end = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(col.toArgbInt()))
                                .border(1.dp, c.divider, CircleShape),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(col.toHex(), color = c.ink, fontFamily = AeroMono, fontSize = 12.sp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clickable {
                                    if (idx in colorsToBlend.indices) colorsToBlend.removeAt(idx)
                                }
                                .testTag("blender_remove_color_$idx"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove ${col.toHex()}", tint = c.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AeroButton(
            text = "Blend Colors",
            icon = Icons.Outlined.Palette,
            variant = AeroButtonVariant.ACCENT,
            onClick = {
                val result = com.example.data.logic.ColorBlenderLogic.blendColors(colorsToBlend)
                if (result != null) {
                    blendedResult = result
                    vm.haptic(14L)
                } else {
                    vm.showToast("Add at least one color to blend", ToastTone.ERROR)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("blender_blend_button"),
        )

        blendedResult?.let { blended ->
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(blended.toArgbInt()))
                    .border(1.dp, c.divider, RoundedCornerShape(14.dp))
                    .clickable { onUseBlended(blended) },
            )
            if (colorsToBlend.size >= 2) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(colorsToBlend.map { Color(it.toArgbInt()) }))
                        .border(1.dp, c.divider, RoundedCornerShape(6.dp)),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(blended.toHex(), color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text("${blended.toRgbString()}  ·  ${blended.toHslString()}", color = c.muted, fontFamily = AeroMono, fontSize = 11.5.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyButton(text = blended.toHex(), onCopy = { vm.copyText(it, "HEX copied") }, label = "Copy HEX")
                CopyButton(text = blended.toRgbString(), onCopy = { vm.copyText(it, "RGB copied") }, label = "Copy RGB")
            }
        }
    }
}

@Composable
private fun ColorValueRow(
    label: String,
    value: String,
    onCopy: (String) -> Unit,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.6.sp)
            Text(
                text = value,
                color = c.ink,
                fontFamily = AeroMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        CopyButton(text = value, onCopy = onCopy, label = "Copy")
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
