package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.logic.ImageBlurLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ImageBlurTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("image_blur")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blurredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var radius by remember { mutableFloatStateOf(10f) }
    var isProcessing by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PNG)) { dest ->
        val bmp = blurredBitmap ?: return@rememberLauncherForActivityResult
        if (dest == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(dest)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Cannot save")
                }.isSuccess
            }
            if (ok) vm.showToast("Saved blurred image copy", ToastTone.OK)
            else vm.showToast("Failed to save blurred image", ToastTone.ERROR)
        }
    }

    LaunchedEffect(workingBitmap, radius) {
        val src = workingBitmap ?: return@LaunchedEffect
        isProcessing = true
        val result = withContext(Dispatchers.Default) {
            val w = src.width
            val h = src.height
            val pixels = IntArray(w * h)
            src.getPixels(pixels, 0, w, 0, 0, w, h)
            val blurred = ImageBlurLogic.applyBoxBlur(pixels, w, h, radius.roundToInt(), passes = 2)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(blurred, 0, w, 0, 0, w, h)
            out
        }
        blurredBitmap = result
        isProcessing = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        sourceUri = uri
        scope.launch {
            isProcessing = true
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }.getOrNull()
            }
            if (bmp != null) workingBitmap = bmp
            else vm.showToast("Unable to decode image", ToastTone.ERROR)
            isProcessing = false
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

        if (sourceUri == null) {
            ImageUploadArea(
                title = "Select an image to blur",
                subtitle = "Softens image locally and saves a new copy without touching originals",
                isLoading = isProcessing,
                icon = Icons.Outlined.BlurOn,
                testTag = "image_blur_picker",
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        } else {
            ImageSettingsCard(title = "Blur Preview") {
                ImagePreviewFrame(minHeight = 200.dp, maxHeight = 320.dp) {
                    val display = blurredBitmap ?: workingBitmap
                    if (display != null) {
                        Image(
                            bitmap = display.asImageBitmap(),
                            contentDescription = "Blurred image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (isProcessing) {
                        ImageProcessingPill("Blurring…", modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("BLUR STRENGTH", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.7.sp)
                    Text("${radius.roundToInt()} px", color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Slider(
                    value = radius,
                    onValueChange = { radius = it },
                    valueRange = 0f..32f,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
                    modifier = Modifier.testTag("image_blur_slider"),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroButton(
                        text = "Change",
                        variant = AeroButtonVariant.SECONDARY,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f),
                    )
                    AeroButton(
                        text = "Save Copy",
                        icon = Icons.Outlined.Save,
                        variant = AeroButtonVariant.ACCENT,
                        enabled = blurredBitmap != null && !isProcessing,
                        onClick = { saveLauncher.launch("aerokit_blurred.png") },
                        modifier = Modifier.weight(1f).testTag("image_blur_save_button"),
                    )
                }
            }
        }
    }
}
