package com.example.ui.tools

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.media.*
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@Composable
fun VideoToAudioTool(
    vm: AeroViewModel,
    extractorVm: VideoToAudioViewModel = viewModel(),
) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = AeroTheme.reducedMotion
    val tool = remember { ToolRegistry.toolById("video_to_audio")!! }
    val state by extractorVm.uiState.collectAsStateWithLifecycle()

    val isInspecting = state.phase == VideoExtractionPhase.INSPECTING
    val isProcessing = state.phase == VideoExtractionPhase.PROCESSING
    val selectedVideo = state.selectedVideo
    val output = state.output

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            extractorVm.selectVideo(uri)
        }
    }

    val pendingSaveMime = output?.format?.mimeType ?: AeroMimeTypes.AUDIO_MP4
    val safSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(pendingSaveMime),
    ) { uri ->
        if (uri != null) {
            extractorVm.saveToSafUri(uri) { ok, message ->
                vm.showToast(message, if (ok) ToastTone.OK else ToastTone.ERROR)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                extractorVm.pausePreviewIfPlaying()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchVideoPicker() {
        if (isProcessing) return
        runCatching {
            videoPicker.launch(arrayOf(AeroMimeTypes.VIDEO_ANY))
        }.onFailure {
            vm.showToast("No document picker available on this device", ToastTone.ERROR)
        }
    }

    fun shareOutput(result: ExtractionOutput) {
        runCatching {
            val uri = result.savedUri ?: FileProvider.getUriForFile(
                ctx,
                "${ctx.packageName}.fileprovider",
                result.file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = result.format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "Share audio"))
        }.onFailure {
            vm.showToast("Unable to share extracted audio", ToastTone.ERROR)
        }
    }

    fun openOutput(result: ExtractionOutput) {
        runCatching {
            val uri = result.savedUri ?: FileProvider.getUriForFile(
                ctx,
                "${ctx.packageName}.fileprovider",
                result.file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, result.format.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "Open audio"))
        }.onFailure {
            vm.showToast("No compatible audio player found", ToastTone.ERROR)
        }
    }

    fun saveOutput(result: ExtractionOutput) {
        if (result.savedUri != null || state.isSaving) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            extractorVm.saveToMediaStore { ok, message ->
                vm.showToast(message, if (ok) ToastTone.OK else ToastTone.ERROR)
            }
        } else {
            runCatching {
                safSaveLauncher.launch(result.fileName)
            }.onFailure {
                vm.showToast("Unable to open save dialog", ToastTone.ERROR)
            }
        }
    }

    val evaluations = remember(selectedVideo) {
        selectedVideo?.evaluations ?: AudioOutputFormat.entries.map { fmt ->
            FormatEvaluation(
                format = fmt,
                availability = if (fmt == AudioOutputFormat.M4A || fmt == AudioOutputFormat.AAC) {
                    FormatAvailability.LOSSLESS_COPY
                } else {
                    FormatAvailability.UNSUPPORTED
                },
                isAvailable = fmt == AudioOutputFormat.M4A || fmt == AudioOutputFormat.AAC,
                modeBadge = when (fmt) {
                    AudioOutputFormat.M4A -> "RECOMMENDED"
                    AudioOutputFormat.AAC -> "STREAM"
                    AudioOutputFormat.MP3 -> "COPY ONLY"
                    AudioOutputFormat.THREE_GP -> "AMR / AAC"
                },
                detail = fmt.baseDescription,
            )
        }
    }
    val selectedEval = evaluations.firstOrNull { it.format == state.selectedFormat }
    val canExtract = selectedVideo != null &&
        selectedVideo.audioTrack != null &&
        selectedEval?.isAvailable == true &&
        !isInspecting &&
        !isProcessing

    StandardToolScreen(maxContentWidth = 640.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            toolId = tool.id,
            onBack = { vm.goBack() },
            bottomSpacing = 2.dp,
        )

        // 1. Video Selection Section
        if (selectedVideo == null) {
            ImageUploadArea(
                title = "Select Video",
                subtitle = "MP4, MKV, MOV, WebM, 3GP, AVI · Processed locally",
                isLoading = isInspecting,
                onClick = { launchVideoPicker() },
                icon = Icons.Outlined.VideoLibrary,
                iconContentDescription = "Select video file",
                loadingText = "Reading video info…",
                testTag = "video_select_area",
            )
        } else {
            SelectedVideoCard(
                video = selectedVideo,
                enabled = !isProcessing && !isInspecting,
                onReplace = { launchVideoPicker() },
                onRemove = { extractorVm.removeVideo() },
            )
        }

        // 2. Output Format Section
        ImageSettingsCard(title = "Output Format") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val rows = AudioOutputFormat.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        pair.forEach { fmt ->
                            val eval = evaluations.firstOrNull { it.format == fmt }
                            val isSelected = state.selectedFormat == fmt
                            val selectable = when {
                                isProcessing || isInspecting -> false
                                selectedVideo == null -> true
                                else -> eval?.isAvailable == true
                            }
                            FormatOptionTile(
                                format = fmt,
                                evaluation = eval,
                                selected = isSelected,
                                hasVideo = selectedVideo != null,
                                enabled = selectable,
                                onClick = { extractorVm.selectFormat(fmt) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Short honest compatibility description for currently selected format
                if (selectedEval != null) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                selectedVideo != null && !selectedEval.isAvailable -> Icons.Outlined.WarningAmber
                                selectedEval.availability == FormatAvailability.LOSSLESS_COPY -> Icons.Outlined.CheckCircleOutline
                                else -> Icons.Outlined.Info
                            },
                            contentDescription = null,
                            tint = when {
                                selectedVideo != null && !selectedEval.isAvailable -> c.accent
                                selectedEval.availability == FormatAvailability.LOSSLESS_COPY && selectedVideo != null -> c.ok
                                else -> c.muted
                            },
                            modifier = Modifier.padding(top = 1.dp).size(16.dp),
                        )
                        Text(
                            text = selectedEval.detail,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 3. Extract Audio Action Button (hidden while processing or showing completed result)
        if (!isProcessing && state.phase != VideoExtractionPhase.SUCCESS) {
            AeroButton(
                text = when {
                    isInspecting -> "Analyzing Video…"
                    selectedVideo == null -> "Extract Audio"
                    selectedEval?.availability == FormatAvailability.TRANSCODE_AAC -> "Extract & Re-encode (${state.selectedFormat.label})"
                    else -> "Extract Audio (${state.selectedFormat.label})"
                },
                icon = Icons.Outlined.Audiotrack,
                variant = AeroButtonVariant.ACCENT,
                enabled = canExtract,
                onClick = {
                    vm.haptic(12L)
                    extractorVm.startExtraction()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("extract_audio_button"),
            )
        }

        // 4. Processing Experience
        if (isProcessing) {
            ExtractionProcessingCard(
                fileName = selectedVideo?.displayName.orEmpty(),
                statusMessage = state.statusMessage,
                progressFraction = state.progressFraction,
                reducedMotion = reducedMotion,
                onCancel = { extractorVm.cancelExtraction() },
            )
        }

        // 5. Error / Cancelled Banner
        if (state.phase == VideoExtractionPhase.CANCELLED ||
            (state.phase == VideoExtractionPhase.ERROR && !state.errorMessage.isNullOrBlank())
        ) {
            val isCancelled = state.phase == VideoExtractionPhase.CANCELLED
            AeroCard(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.testTag(if (isCancelled) "extraction_cancelled_card" else "extraction_error_card"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (isCancelled) Icons.Outlined.Cancel else Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = if (isCancelled) c.muted else c.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isCancelled) "Extraction Cancelled" else "Extraction Unavailable",
                                color = c.ink,
                                fontFamily = AeroSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = state.errorMessage ?: state.statusMessage,
                                color = c.muted,
                                fontFamily = AeroSans,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (selectedVideo != null && selectedVideo.audioTrack != null) {
                            AeroButton(
                                text = "Try Again",
                                icon = Icons.Outlined.Refresh,
                                variant = AeroButtonVariant.SECONDARY,
                                compact = true,
                                enabled = canExtract,
                                onClick = { extractorVm.startExtraction() },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        AeroButton(
                            text = "Choose Video",
                            icon = Icons.Outlined.VideoLibrary,
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = { launchVideoPicker() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 6. Output Result Card
        if (state.phase == VideoExtractionPhase.SUCCESS && output != null) {
            ExtractionResultCard(
                output = output,
                preview = state.preview,
                isSaving = state.isSaving,
                onTogglePreview = {
                    extractorVm.togglePreview { msg -> vm.showToast(msg, ToastTone.ERROR) }
                },
                onSeekPreview = { pos -> extractorVm.seekPreview(pos) },
                onShare = { shareOutput(output) },
                onSave = { saveOutput(output) },
                onOpen = { openOutput(output) },
                onExtractAnother = { extractorVm.resetForAnotherVideo() },
            )
        }

        // 7. Compact Note Section
        ToolInfoBanner(
            icon = Icons.Outlined.Info,
            text = "Audio extraction preserves the original audio stream whenever possible without re-encoding. " +
                "Output quality depends on the source video's audio track. M4A and AAC offer broad compatibility across Android and desktop players. " +
                "MP3 is copied directly only when the source already contains MP3 audio, because Android has no built-in MP3 encoder.",
        )

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SelectedVideoCard(
    video: SelectedVideoInfo,
    enabled: Boolean,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = AeroTheme.colors
    AeroCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 88.dp, height = 66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface2)
                    .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
            ) {
                if (video.thumbnail != null) {
                    Image(
                        bitmap = video.thumbnail.asImageBitmap(),
                        contentDescription = "Thumbnail for ${video.displayName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.VideoFile,
                        contentDescription = null,
                        tint = c.muted,
                        modifier = Modifier.size(26.dp),
                    )
                }
                if (video.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = VideoToAudioLogic.formatDuration(video.durationMs),
                            color = Color.White,
                            fontFamily = AeroMono,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = video.displayName,
                    color = c.ink,
                    fontFamily = AeroSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    if (video.durationMs > 0L) add(VideoToAudioLogic.formatDuration(video.durationMs))
                    if (video.fileSizeBytes > 0L) add(formatBytes(video.fileSizeBytes))
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                val track = video.audioTrack
                Text(
                    text = if (track != null) {
                        val ch = if (track.channelCount == 1) "Mono" else if (track.channelCount == 2) "Stereo" else "${track.channelCount}ch"
                        val khz = if (track.sampleRateHz > 0) " · ${track.sampleRateHz / 1000.0} kHz".replace(".0 ", " ") else ""
                        "Audio: ${track.shortCodecLabel} · $ch$khz"
                    } else {
                        "No audio track detected"
                    },
                    color = if (track != null) c.ok else c.accent,
                    fontFamily = AeroMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = c.divider)
        Spacer(Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroButton(
                text = "Replace",
                icon = Icons.Outlined.SwapHoriz,
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                enabled = enabled,
                onClick = onReplace,
                modifier = Modifier.weight(1f).testTag("video_replace_button"),
            )
            AeroButton(
                text = "Remove",
                icon = Icons.Outlined.Close,
                variant = AeroButtonVariant.GHOST,
                compact = true,
                enabled = enabled,
                onClick = onRemove,
                modifier = Modifier.weight(1f).testTag("video_remove_button"),
            )
        }
    }
}

@Composable
private fun FormatOptionTile(
    format: AudioOutputFormat,
    evaluation: FormatEvaluation?,
    selected: Boolean,
    hasVideo: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val unavailable = hasVideo && evaluation?.isAvailable == false

    val bg by animateColorAsState(
        targetValue = when {
            selected -> c.accent.copy(alpha = 0.10f)
            unavailable -> c.surface2.copy(alpha = 0.55f)
            else -> c.surface2
        },
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "fmt_bg_${format.id}",
    )
    val border by animateColorAsState(
        targetValue = if (selected) c.accent else c.divider,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "fmt_border_${format.id}",
    )
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.96f, enabled = enabled)
            .minimumInteractiveComponentSize()
            .heightIn(min = 60.dp)
            .clip(shape)
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("format_option_${format.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = format.label,
                color = when {
                    selected -> c.accent
                    unavailable -> c.muted.copy(alpha = 0.65f)
                    else -> c.ink
                },
                fontFamily = AeroDot,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                maxLines = 1,
            )
            Text(
                text = evaluation?.modeBadge ?: "",
                color = when {
                    unavailable -> c.muted.copy(alpha = 0.6f)
                    hasVideo && evaluation?.availability == FormatAvailability.LOSSLESS_COPY -> c.ok
                    selected -> c.accent
                    else -> c.muted
                },
                fontFamily = AeroMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 8.5.sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
            )
        }
        Text(
            text = ".${format.extension}",
            color = c.muted.copy(alpha = if (unavailable) 0.55f else 1f),
            fontFamily = AeroMono,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExtractionProcessingCard(
    fileName: String,
    statusMessage: String,
    progressFraction: Float,
    reducedMotion: Boolean,
    onCancel: () -> Unit,
) {
    val c = AeroTheme.colors
    val clamped = progressFraction.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) snap() else tween(260, easing = FastOutSlowInEasing),
        label = "video_to_audio_progress",
    )
    AeroCard(
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("extraction_processing_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    CircularProgressIndicator(
                        color = c.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = statusMessage.ifBlank { "Extracting audio…" },
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(animatedProgress * 100f).toInt()}%",
                    color = c.accent,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = c.accent,
                trackColor = c.surface2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )

            if (fileName.isNotBlank()) {
                Text(
                    text = fileName,
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AeroButton(
                text = "Cancel",
                icon = Icons.Outlined.Stop,
                variant = AeroButtonVariant.DANGER,
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().testTag("cancel_extraction_button"),
            )
        }
    }
}

@Composable
private fun ExtractionResultCard(
    output: ExtractionOutput,
    preview: AudioPreviewState,
    isSaving: Boolean,
    onTogglePreview: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onOpen: () -> Unit,
    onExtractAnother: () -> Unit,
) {
    val c = AeroTheme.colors
    val modeLabel = if (output.mode == FormatAvailability.LOSSLESS_COPY) {
        "Lossless stream copy"
    } else {
        "Re-encoded to ${output.format.label}"
    }

    AeroCard(
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("extraction_result_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.ok.copy(alpha = 0.14f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = null,
                        tint = c.ok,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Ready",
                        color = c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                    Text(
                        text = modeLabel,
                        color = c.ok,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2)
                    .padding(12.dp),
            ) {
                Text(
                    text = output.fileName,
                    color = c.ink,
                    fontFamily = AeroSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ImageMetricTile(
                        label = "Format",
                        value = output.format.label,
                        modifier = Modifier.weight(1f),
                    )
                    ImageMetricTile(
                        label = "Size",
                        value = formatBytes(output.fileSizeBytes),
                        modifier = Modifier.weight(1f),
                    )
                    ImageMetricTile(
                        label = "Length",
                        value = VideoToAudioLogic.formatDuration(output.durationMs),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Inline Play/Pause Preview Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2)
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            ) {
                IconButton(
                    onClick = onTogglePreview,
                    modifier = Modifier.testTag("preview_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (preview.isPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                        contentDescription = if (preview.isPlaying) "Pause preview" else "Play preview",
                        tint = if (preview.isPlaying) c.accent else c.ink,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    val dur = preview.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = preview.positionMs.coerceIn(0L, dur).toFloat(),
                        onValueChange = { onSeekPreview(it.toLong()) },
                        valueRange = 0f..dur.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.divider,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = VideoToAudioLogic.formatDuration(preview.positionMs),
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 9.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = VideoToAudioLogic.formatDuration(preview.durationMs),
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 9.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }

            if (output.savedLocationLabel != null) {
                Text(
                    text = "Saved to ${output.savedLocationLabel}",
                    color = c.ok,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                )
            }

            // Share / Save / Open Actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AeroButton(
                    text = if (isSaving) "Saving…" else if (output.savedUri != null) "Saved" else "Save",
                    icon = if (output.savedUri != null) Icons.Outlined.Check else Icons.Outlined.SaveAlt,
                    variant = if (output.savedUri != null) AeroButtonVariant.SECONDARY else AeroButtonVariant.ACCENT,
                    compact = true,
                    enabled = !isSaving && output.savedUri == null,
                    onClick = onSave,
                    modifier = Modifier.weight(1f).testTag("save_audio_button"),
                )
                AeroButton(
                    text = "Share",
                    icon = Icons.Outlined.Share,
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = onShare,
                    modifier = Modifier.weight(1f).testTag("share_audio_button"),
                )
                AeroButton(
                    text = "Open",
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = onOpen,
                    modifier = Modifier.weight(1f).testTag("open_audio_button"),
                )
            }

            AeroButton(
                text = "Extract Another Video",
                icon = Icons.Outlined.VideoLibrary,
                variant = AeroButtonVariant.GHOST,
                onClick = onExtractAnother,
                modifier = Modifier.fillMaxWidth().testTag("extract_another_button"),
            )
        }
    }
}
