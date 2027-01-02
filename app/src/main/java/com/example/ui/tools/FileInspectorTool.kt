package com.example.ui.tools

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.data.logic.FileInspectorLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class InspectedFileInfo(
    val displayName: String,
    val extension: String,
    val mimeFromProvider: String?,
    val sizeBytes: Long?,
    val lastModifiedMs: Long?,
    val uriString: String,
    val storageAuthority: String?,
    val documentId: String?,
    val detectedType: FileInspectorLogic.DetectedFileType,
    val magicHexPreview: String,
    val imageDimensions: String?,
    val mediaMetadata: List<Pair<String, String>>,
) {
    fun toPlainTextReport(): String = buildString {
        appendLine("AeroKit File Inspector Report")
        appendLine("Name: $displayName")
        if (extension.isNotEmpty()) appendLine("Extension: .$extension")
        appendLine("Detected Type: ${detectedType.formatName} (${if (detectedType.matchedBySignature) "signature" else "heuristic"})")
        mimeFromProvider?.let { appendLine("Provider MIME: $it") }
        detectedType.mimeGuess?.let { appendLine("Signature MIME: $it") }
        sizeBytes?.let { appendLine("Size: ${formatBytes(it)} ($it bytes)") }
        lastModifiedMs?.let {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            appendLine("Last Modified: ${fmt.format(Date(it))}")
        }
        storageAuthority?.let { appendLine("Provider Authority: $it") }
        documentId?.let { appendLine("Document ID: $it") }
        imageDimensions?.let { appendLine("Image Dimensions: $it") }
        if (magicHexPreview.isNotEmpty()) appendLine("Header Bytes (Hex): $magicHexPreview")
        mediaMetadata.forEach { (k, v) -> appendLine("$k: $v") }
        appendLine("URI: $uriString")
    }.trim()
}

@Composable
fun FileInspectorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("file_inspector")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var isLoading by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<InspectedFileInfo?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun inspectUri(uri: Uri) {
        scope.launch {
            isLoading = true
            errorMessage = null
            val outcome = withContext(Dispatchers.IO) {
                runCatching { inspectFileMetadata(context, uri) }
            }
            outcome.onSuccess {
                info = it
                vm.haptic(12L)
            }.onFailure { err ->
                info = null
                errorMessage = err.message ?: "Unable to read metadata from this file."
                vm.showToast("File inspection failed", ToastTone.ERROR)
            }
            isLoading = false
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) inspectUri(uri)
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        if (info == null) {
            ImageUploadArea(
                title = "Select any file to inspect",
                subtitle = "Reads MIME type, magic bytes, dimensions & media metadata locally",
                isLoading = isLoading,
                loadingText = "Inspecting file…",
                icon = Icons.Outlined.FindInPage,
                iconContentDescription = "Select file to inspect",
                testTag = "file_inspector_picker",
                onClick = { filePicker.launch(arrayOf(AeroMimeTypes.ANY)) },
            )
        } else {
            val current = info!!
            SelectedFileBar(
                name = current.displayName,
                meta = buildString {
                    append(current.detectedType.formatName)
                    current.sizeBytes?.let { append(" · ${formatBytes(it)}") }
                },
                icon = Icons.Outlined.FindInPage,
                onReplace = { filePicker.launch(arrayOf(AeroMimeTypes.ANY)) },
                onRemove = {
                    info = null
                    errorMessage = null
                },
                replaceContentDescription = "Inspect another file",
                removeContentDescription = "Clear inspected file",
                replaceTag = "inspector_replace_button",
                removeTag = "inspector_clear_button",
            )
        }

        if (errorMessage != null) {
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = "Error", tint = c.accent, modifier = Modifier.size(20.dp))
                    Text(text = errorMessage!!, color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                }
            }
        }

        val current = info
        if (current != null) {
            val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

            AeroCard {
                AeroSectionHeader(
                    title = "File Summary",
                    trailing = {
                        CopyButton(
                            text = current.toPlainTextReport(),
                            label = "Copy Info",
                            onCopy = { vm.copyText(it, "File metadata copied") },
                            modifier = Modifier.testTag("inspector_copy_all_button"),
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InspectorRow("Name", current.displayName)
                    InspectorRow("Extension", if (current.extension.isEmpty()) "None" else ".${current.extension}")
                    InspectorRow("Detected Format", current.detectedType.formatName)
                    InspectorRow(
                        "Detection Method",
                        if (current.detectedType.matchedBySignature) "Magic-byte header signature" else "Heuristic / provider fallback",
                    )
                    InspectorRow("Category", current.detectedType.category)
                    InspectorRow("Provider MIME", current.mimeFromProvider ?: "Unavailable")
                    current.detectedType.mimeGuess?.let {
                        InspectorRow("Signature MIME", it)
                    }
                    InspectorRow(
                        "Size",
                        current.sizeBytes?.let { "${formatBytes(it)} ($it bytes)" } ?: "Unavailable from provider",
                    )
                    InspectorRow(
                        "Last Modified",
                        current.lastModifiedMs?.let { dateFmt.format(Date(it)) } ?: "Unavailable from provider",
                    )
                }
            }

            if (current.magicHexPreview.isNotEmpty()) {
                AeroCard {
                    AeroSectionHeader(title = "Header Signature (Hex)")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = current.magicHexPreview,
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2)
                            .padding(12.dp),
                    )
                }
            }

            if (current.imageDimensions != null || current.mediaMetadata.isNotEmpty()) {
                AeroCard {
                    AeroSectionHeader(title = "Format-Specific Metadata")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        current.imageDimensions?.let {
                            InspectorRow("Image Dimensions", it)
                        }
                        current.mediaMetadata.forEach { (label, value) ->
                            InspectorRow(label, value)
                        }
                    }
                }
            }

            AeroCard {
                AeroSectionHeader(title = "Location & URI")
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    current.storageAuthority?.let { InspectorRow("Authority", it) }
                    current.documentId?.let { InspectorRow("Document ID", it) }
                    InspectorRow("Content URI", current.uriString)
                }
            }
        }
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    val c = AeroTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface2)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label.uppercase(),
            color = c.muted,
            fontFamily = AeroMono,
            fontWeight = FontWeight.Medium,
            fontSize = 9.5.sp,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = c.ink,
            fontFamily = AeroMono,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
    }
}

private fun inspectFileMetadata(context: Context, uri: Uri): InspectedFileInfo {
    val cr = context.contentResolver
    var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Unknown file"
    var sizeBytes: Long? = null
    var lastModifiedMs: Long? = null

    runCatching {
        cr.query(
            uri,
            arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                    val v = cursor.getLong(modIdx)
                    if (v > 0L) lastModifiedMs = v
                }
            }
        }
    }

    val mimeProvider = runCatching { cr.getType(uri) }.getOrNull()
    val header = ByteArray(64)
    val bytesRead = cr.openInputStream(uri)?.use { it.read(header) } ?: 0
    val headerSlice = if (bytesRead > 0) header.copyOf(bytesRead) else ByteArray(0)

    val detected = FileInspectorLogic.detectFileTypeByMagicBytes(
        header = headerSlice,
        fallbackMime = mimeProvider,
        fileName = displayName,
    )
    val ext = FileInspectorLogic.extractExtension(displayName)
    val hexPreview = FileInspectorLogic.hexPreview(headerSlice, maxBytes = 16)

    // Image dimensions (bounds only — zero full bitmap allocation)
    var imageDims: String? = null
    if (detected.category == "Image" || mimeProvider?.startsWith("image/") == true) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                val mp = (opts.outWidth.toLong() * opts.outHeight.toLong()) / 1_000_000.0
                imageDims = "${opts.outWidth} × ${opts.outHeight} px (%.2f MP)".format(mp)
            }
        }
    }

    // Audio / Video metadata via MediaMetadataRetriever
    val mediaMeta = mutableListOf<Pair<String, String>>()
    if (detected.category.contains("Audio") || detected.category.contains("Video") ||
        mimeProvider?.startsWith("audio/") == true || mimeProvider?.startsWith("video/") == true
    ) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { dur ->
                if (dur > 0L) mediaMeta.add("Duration" to FileInspectorLogic.formatDurationMs(dur))
            }
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            if (!w.isNullOrBlank() && !h.isNullOrBlank()) {
                mediaMeta.add("Video Resolution" to "$w × $h px")
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.let { rot ->
                if (rot.isNotBlank() && rot != "0") mediaMeta.add("Rotation" to "$rot°")
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { br ->
                if (br > 0L) mediaMeta.add("Bitrate" to "${br / 1000L} kbps")
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.takeIf { it.isNotBlank() }?.let { m ->
                mediaMeta.add("Container MIME" to m)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let {
                mediaMeta.add("Title" to it)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let {
                mediaMeta.add("Artist" to it)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let {
                mediaMeta.add("Album" to it)
            }
        } catch (_: Exception) {
            // Leave metadata absent rather than fabricating values.
        } finally {
            runCatching { retriever.release() }
        }
    }

    val docId = runCatching {
        if (DocumentsContract.isDocumentUri(context, uri)) DocumentsContract.getDocumentId(uri) else null
    }.getOrNull()

    return InspectedFileInfo(
        displayName = displayName,
        extension = ext,
        mimeFromProvider = mimeProvider,
        sizeBytes = sizeBytes,
        lastModifiedMs = lastModifiedMs,
        uriString = uri.toString(),
        storageAuthority = uri.authority,
        documentId = docId,
        detectedType = detected,
        magicHexPreview = hexPreview,
        imageDimensions = imageDims,
        mediaMetadata = mediaMeta,
    )
}
