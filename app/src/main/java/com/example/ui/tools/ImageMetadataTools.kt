package com.example.ui.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val EXIF_TAG_SPECS: List<Pair<String, String>> = listOf(
    ExifInterface.TAG_MAKE to "Camera Make",
    ExifInterface.TAG_MODEL to "Camera Model",
    ExifInterface.TAG_DATETIME_ORIGINAL to "Date Taken",
    ExifInterface.TAG_DATETIME to "Modified Date",
    ExifInterface.TAG_IMAGE_WIDTH to "Width",
    ExifInterface.TAG_IMAGE_LENGTH to "Height",
    ExifInterface.TAG_ORIENTATION to "Orientation",
    ExifInterface.TAG_F_NUMBER to "Aperture (f/)",
    ExifInterface.TAG_EXPOSURE_TIME to "Exposure Time",
    ExifInterface.TAG_ISO_SPEED_RATINGS to "ISO",
    ExifInterface.TAG_FOCAL_LENGTH to "Focal Length",
    ExifInterface.TAG_FLASH to "Flash",
    ExifInterface.TAG_WHITE_BALANCE to "White Balance",
    ExifInterface.TAG_SOFTWARE to "Software",
    ExifInterface.TAG_GPS_LATITUDE to "GPS Latitude",
    ExifInterface.TAG_GPS_LONGITUDE to "GPS Longitude",
    ExifInterface.TAG_GPS_ALTITUDE to "GPS Altitude",
)

private fun readExifFields(context: Context, uri: Uri): List<Pair<String, String>> {
    val fields = mutableListOf<Pair<String, String>>()
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    }
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        fields.add("Pixel Dimensions" to "${bounds.outWidth} × ${bounds.outHeight} px")
    }
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            for ((tag, label) in EXIF_TAG_SPECS) {
                val value = exif.getAttribute(tag)?.takeIf { it.isNotBlank() }
                if (value != null) {
                    fields.add(label to value)
                }
            }
            val latLong = FloatArray(2)
            if (exif.getLatLong(latLong)) {
                fields.add("GPS Coordinates" to "%.6f, %.6f".format(latLong[0], latLong[1]))
            }
        }
    }
    return fields
}

private fun readExifFieldsFromFile(file: File): List<String> = runCatching {
    val exif = ExifInterface(file.absolutePath)
    EXIF_TAG_SPECS.mapNotNull { (tag, label) ->
        if (!exif.getAttribute(tag).isNullOrBlank()) label else null
    }
}.getOrDefault(emptyList())

@Composable
fun ExifViewerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("exif_viewer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var fileName by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var exifFields by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            isLoading = true
            val res = withContext(Dispatchers.IO) {
                val name = resolveDisplayName(context, uri)
                name to readExifFields(context, uri)
            }
            fileName = res.first
            exifFields = res.second
            isLoading = false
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
            text = "All image metadata is inspected locally on your device and never transmitted externally.",
            icon = Icons.Outlined.PhotoCamera,
        )

        if (fileName == null) {
            ImageUploadArea(
                title = "Select an image to read EXIF",
                subtitle = "Inspect camera model, exposure, ISO, date, orientation & GPS tags",
                isLoading = isLoading,
                icon = Icons.Outlined.PhotoCamera,
                testTag = "exif_picker_area",
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        } else {
            SelectedFileBar(
                name = fileName!!,
                meta = "${exifFields.size} metadata field(s) found",
                icon = Icons.Outlined.PhotoCamera,
                onReplace = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemove = {
                    fileName = null
                    exifFields = emptyList()
                },
            )

            AeroCard {
                AeroSectionHeader(
                    title = "EXIF Metadata",
                    count = "${exifFields.size}",
                    trailing = if (exifFields.isNotEmpty()) {
                        {
                            CopyButton(
                                text = exifFields.joinToString("\n") { "${it.first}: ${it.second}" },
                                label = "Copy",
                                onCopy = { vm.copyText(it, "EXIF copied") },
                            )
                        }
                    } else null,
                )
                Spacer(Modifier.height(10.dp))
                if (exifFields.isEmpty()) {
                    Text(
                        text = "No readable EXIF metadata tags were found in this image.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        exifFields.forEach { (k, v) ->
                            ImageMetricTile(k, v, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

private data class CleanedMetadataResult(
    val tempFile: File,
    val outputName: String,
    val originalSize: Long,
    val cleanedSize: Long,
    val removedLabels: List<String>,
    val remainingLabels: List<String>,
)

@Composable
fun MetadataCleanerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("metadata_cleaner")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var foundTags by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isProcessing by remember { mutableStateOf(false) }
    var cleaned by remember { mutableStateOf<CleanedMetadataResult?>(null) }

    val currentCleaned by rememberUpdatedState(cleaned)
    DisposableEffect(Unit) {
        onDispose { currentCleaned?.tempFile?.delete() }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.JPEG)) { dest ->
        val out = cleaned?.tempFile ?: return@rememberLauncherForActivityResult
        if (dest == null || !out.exists()) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(dest)?.use { stream ->
                        out.inputStream().use { inp -> inp.copyTo(stream) }
                    } ?: error("Cannot write copy")
                }.isSuccess
            }
            if (ok) vm.showToast("Saved cleaned image copy", ToastTone.OK)
            else vm.showToast("Failed to save cleaned copy", ToastTone.ERROR)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        cleaned?.tempFile?.delete()
        cleaned = null
        sourceUri = uri
        scope.launch {
            isProcessing = true
            val info = withContext(Dispatchers.IO) {
                resolveDisplayName(context, uri) to readExifFields(context, uri)
            }
            fileName = info.first
            foundTags = info.second
            isProcessing = false
        }
    }

    fun cleanCopy() {
        val uri = sourceUri ?: return
        val name = fileName ?: "image.jpg"
        scope.launch {
            isProcessing = true
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val beforeLabels = foundTags.map { it.first }.filterNot { it == "Pixel Dimensions" }
                    val origSize = resolveFileSize(context, uri)
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: throw IllegalStateException("Could not decode image.")
                    val temp = File.createTempFile("aerokit_clean_", ".jpg", context.cacheDir)
                    try {
                        temp.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                    val afterLabels = readExifFieldsFromFile(temp)
                    val removed = beforeLabels.filterNot { it in afterLabels }
                    CleanedMetadataResult(
                        tempFile = temp,
                        outputName = name.substringBeforeLast('.') + "_clean.jpg",
                        originalSize = origSize,
                        cleanedSize = temp.length(),
                        removedLabels = removed,
                        remainingLabels = afterLabels,
                    )
                }
            }
            outcome.onSuccess {
                cleaned?.tempFile?.delete()
                cleaned = it
                vm.haptic(14L)
                vm.showToast("Clean copy ready & verified", ToastTone.OK)
            }.onFailure { err ->
                vm.showToast(err.message ?: "Failed to clean image metadata", ToastTone.ERROR)
            }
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

        ToolInfoBanner(
            text = "Creates a brand-new re-encoded JPEG copy with EXIF stripped while leaving your original untouched. Note: Android EXIF verification covers standard EXIF tags; non-standard vendor/XMP chunks may differ by decoder.",
            icon = Icons.Outlined.CleaningServices,
        )

        if (fileName == null) {
            ImageUploadArea(
                title = "Select an image to sanitize",
                subtitle = "Strip camera, date & GPS EXIF metadata into a fresh copy",
                isLoading = isProcessing,
                icon = Icons.Outlined.CleaningServices,
                testTag = "metadata_cleaner_picker",
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        } else {
            SelectedFileBar(
                name = fileName!!,
                meta = "${foundTags.count { it.first != "Pixel Dimensions" }} EXIF tag(s) detected",
                icon = Icons.Outlined.CleaningServices,
                onReplace = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemove = {
                    cleaned?.tempFile?.delete()
                    cleaned = null
                    sourceUri = null
                    fileName = null
                    foundTags = emptyList()
                },
            )

            AeroButton(
                text = if (isProcessing) "Cleaning…" else "Create Clean Copy",
                icon = Icons.Outlined.CleaningServices,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isProcessing,
                onClick = { cleanCopy() },
                modifier = Modifier.fillMaxWidth().testTag("metadata_clean_button"),
            )
        }

        val res = cleaned
        if (res != null) {
            AeroCard {
                AeroSectionHeader(title = "Verification Report")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Original", if (res.originalSize > 0) formatBytes(res.originalSize) else "—", modifier = Modifier.weight(1f))
                    ImageMetricTile("Cleaned", formatBytes(res.cleanedSize), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (res.removedLabels.isEmpty()) {
                        "No removable EXIF fields were present in the source image."
                    } else {
                        "Removed (${res.removedLabels.size}): ${res.removedLabels.joinToString(", ")}"
                    },
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface2)
                        .padding(10.dp),
                )
                if (res.remainingLabels.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Remaining tags after re-encode: ${res.remainingLabels.joinToString(", ")}",
                        color = c.accent,
                        fontFamily = AeroSans,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                AeroButton(
                    text = "Save Clean Copy",
                    icon = Icons.Outlined.Save,
                    variant = AeroButtonVariant.PRIMARY,
                    onClick = { saveLauncher.launch(res.outputName) },
                    modifier = Modifier.fillMaxWidth().testTag("metadata_save_button"),
                )
            }
        }
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "image"
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) name = c.getString(0)
        }
    }
    return name
}

private fun resolveFileSize(context: Context, uri: Uri): Long {
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) size = c.getLong(0)
        }
    }
    return size
}
