package com.example.ui.tools

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import com.example.data.logic.AudioTagLogic
import com.example.data.logic.AudioTagLogic.AudioTags
import com.example.data.logic.FileInspectorLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

@Composable
fun AudioTagEditorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("audio_tag_editor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var isMp3Editable by remember { mutableStateOf(false) }
    var tags by remember { mutableStateOf(AudioTags()) }
    var isBusy by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mpeg")) { dest ->
        val src = sourceUri ?: return@rememberLauncherForActivityResult
        if (dest == null || !isMp3Editable) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(src)?.use { it.readBytes() }
                        ?: error("Cannot read audio file")
                    val audioOffset = AudioTagLogic.findId3v2EndOffset(bytes).coerceIn(0, bytes.size)
                    val newId3 = AudioTagLogic.buildId3v23TagBytes(tags)
                    context.contentResolver.openOutputStream(dest)?.use { out ->
                        out.write(newId3)
                        out.write(bytes, audioOffset, bytes.size - audioOffset)
                    } ?: error("Cannot write edited copy")
                }.isSuccess
            }
            if (ok) vm.showToast("Saved tagged MP3 copy", ToastTone.OK)
            else vm.showToast("Failed to export tagged copy", ToastTone.ERROR)
            isBusy = false
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        sourceUri = uri
        scope.launch {
            isBusy = true
            val loaded = withContext(Dispatchers.IO) {
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "audio"
                val header = ByteArray(16)
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.read(header) } }
                val mp3 = AudioTagLogic.isMp3Bytes(header, name)
                val retriever = MediaMetadataRetriever()
                val readTags = try {
                    retriever.setDataSource(context, uri)
                    AudioTags(
                        title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty(),
                        artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty(),
                        album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty(),
                        year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR).orEmpty(),
                        genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE).orEmpty(),
                    )
                } catch (_: Exception) {
                    AudioTags()
                } finally {
                    runCatching { retriever.release() }
                }
                Triple(name, mp3, readTags)
            }
            fileName = loaded.first
            isMp3Editable = loaded.second
            tags = loaded.third
            isBusy = false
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
            text = "Reads tags for common audio formats. Writing edited ID3v2.3 tags into a new copy is supported for MP3 files while preserving the original file untouched.",
            icon = Icons.Outlined.LibraryMusic,
        )

        if (fileName == null) {
            ImageUploadArea(
                title = "Select an audio file",
                subtitle = "Inspect metadata tags and save edited ID3v2.3 MP3 copies",
                isLoading = isBusy,
                icon = Icons.Outlined.LibraryMusic,
                testTag = "audio_tag_picker",
                onClick = { picker.launch(arrayOf("audio/*")) },
            )
        } else {
            SelectedFileBar(
                name = fileName!!,
                meta = if (isMp3Editable) "MP3 · ID3v2.3 editable copy" else "Read-only metadata preview",
                icon = Icons.Outlined.LibraryMusic,
                onReplace = { picker.launch(arrayOf("audio/*")) },
                onRemove = {
                    sourceUri = null
                    fileName = null
                    tags = AudioTags()
                },
            )

            AeroCard {
                AeroTextField(tags.title, { tags = tags.copy(title = it) }, label = "Title")
                Spacer(Modifier.height(8.dp))
                AeroTextField(tags.artist, { tags = tags.copy(artist = it) }, label = "Artist")
                Spacer(Modifier.height(8.dp))
                AeroTextField(tags.album, { tags = tags.copy(album = it) }, label = "Album")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroTextField(tags.year, { tags = tags.copy(year = it) }, label = "Year", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(tags.genre, { tags = tags.copy(genre = it) }, label = "Genre", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                AeroTextField(tags.comment, { tags = tags.copy(comment = it) }, label = "Comment")
                Spacer(Modifier.height(12.dp))
                if (isMp3Editable) {
                    AeroButton(
                        text = if (isBusy) "Saving…" else "Export Tagged MP3 Copy",
                        icon = Icons.Outlined.Save,
                        variant = AeroButtonVariant.ACCENT,
                        enabled = !isBusy,
                        onClick = { saveLauncher.launch("tagged_${fileName ?: "audio.mp3"}") },
                        modifier = Modifier.fillMaxWidth().testTag("audio_tag_export_button"),
                    )
                } else {
                    Text(
                        text = "Editing tags is currently supported only for MP3 (ID3v2.3). Non-MP3 files remain safely read-only.",
                        color = c.accent,
                        fontFamily = AeroSans,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun VideoThumbnailExtractorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("video_thumbnail_extractor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableFloatStateOf(0f) }
    var frameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PNG)) { dest ->
        val bmp = frameBitmap ?: return@rememberLauncherForActivityResult
        if (dest == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(dest)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Cannot save frame")
                }.isSuccess
            }
            if (ok) vm.showToast("Saved frame thumbnail", ToastTone.OK)
            else vm.showToast("Failed to save frame", ToastTone.ERROR)
        }
    }

    LaunchedEffect(videoUri, positionMs) {
        val uri = videoUri ?: return@LaunchedEffect
        isLoading = true
        val bmp = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                if (durationMs <= 0L) {
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                }
                retriever.getFrameAtTime(positionMs.roundToLong() * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
        frameBitmap = bmp
        isLoading = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        durationMs = 0L
        positionMs = 0f
        frameBitmap = null
        videoUri = uri
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        if (videoUri == null) {
            ImageUploadArea(
                title = "Select a video file",
                subtitle = "Extract and save crisp frame thumbnails at any timestamp",
                isLoading = isLoading,
                icon = Icons.Outlined.VideoLibrary,
                testTag = "video_thumb_picker",
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            )
        } else {
            ImageSettingsCard(title = "Frame Preview") {
                ImagePreviewFrame(minHeight = 200.dp, maxHeight = 320.dp) {
                    val bmp = frameBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Extracted video frame",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (isLoading) {
                        ImageProcessingPill("Extracting frame…", modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("TIMESTAMP", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                    Text(
                        "${FileInspectorLogic.formatDurationMs(positionMs.roundToLong())} / ${FileInspectorLogic.formatDurationMs(durationMs)}",
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    )
                }
                Slider(
                    value = positionMs,
                    onValueChange = { positionMs = it },
                    valueRange = 0f..durationMs.coerceAtLeast(1000L).toFloat(),
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroButton(
                        text = "Change Video",
                        variant = AeroButtonVariant.SECONDARY,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        modifier = Modifier.weight(1f),
                    )
                    AeroButton(
                        text = "Save Frame PNG",
                        icon = Icons.Outlined.Save,
                        variant = AeroButtonVariant.ACCENT,
                        enabled = frameBitmap != null,
                        onClick = { saveLauncher.launch("aerokit_frame_${positionMs.roundToLong() / 1000L}s.png") },
                        modifier = Modifier.weight(1f).testTag("video_thumb_save_button"),
                    )
                }
            }
        }
    }
}
