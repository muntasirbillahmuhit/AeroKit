package com.example.ui.tools

import com.example.data.AeroMimeTypes

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RecordRed = Color(0xFFDC2626)

private data class RecordingEntry(
    val file: File,
    val displayName: String,
    val dateLabel: String,
    val durationMs: Long,
)

private fun recordingsDir(ctx: Context): File = File(ctx.filesDir, "recordings").apply { mkdirs() }

private fun formatDurationMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|]")

private fun sanitizeRecordingName(raw: String): String {
    val cleaned = raw.trim().replace(INVALID_FILENAME_CHARS, "_").take(64)
    return cleaned.ifBlank { "Recording" }
}

private fun loadRecordings(ctx: Context): List<RecordingEntry> {
    val dir = recordingsDir(ctx)
    val fmt = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
    val files = dir.listFiles { f -> f.isFile && f.extension.equals("m4a", ignoreCase = true) }
        ?.sortedByDescending { it.lastModified() }
        .orEmpty()
    return files.map { file ->
        val duration = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)
        RecordingEntry(
            file = file,
            displayName = file.nameWithoutExtension,
            dateLabel = fmt.format(Date(file.lastModified())),
            durationMs = duration,
        )
    }
}

@Composable
fun VoiceRecorderTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val reducedMotion = AeroTheme.reducedMotion
    val tool = remember { ToolRegistry.toolById("voice_recorder")!! }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var recordings by remember { mutableStateOf<List<RecordingEntry>>(emptyList()) }

    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeFileRef by remember { mutableStateOf<File?>(null) }

    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingPath by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    var renameTarget by remember { mutableStateOf<RecordingEntry?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<RecordingEntry?>(null) }

    fun refreshRecordings() {
        scope.launch {
            recordings = withContext(Dispatchers.IO) { loadRecordings(ctx) }
        }
    }

    fun stopPlayback() {
        val p = playerRef
        playerRef = null
        playingPath = null
        isPlaying = false
        if (p != null) {
            runCatching { p.stop() }
            runCatching { p.release() }
        }
    }

    fun stopRecording(saveToast: Boolean = true) {
        val rec = recorderRef
        val outFile = activeFileRef
        recorderRef = null
        activeFileRef = null
        isRecording = false
        if (rec == null) return
        val ok = runCatching {
            rec.stop()
            true
        }.getOrElse {
            false
        }
        runCatching { rec.reset() }
        runCatching { rec.release() }
        if (ok && outFile != null && outFile.exists() && outFile.length() > 0L) {
            if (saveToast) vm.showToast("Recording saved", ToastTone.OK)
        } else {
            outFile?.delete()
            if (saveToast) vm.showToast("Recording too short", ToastTone.ERROR)
        }
        elapsedMs = 0L
        refreshRecordings()
    }

    fun startRecording() {
        stopPlayback()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(recordingsDir(ctx), "Recording_$stamp.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(ctx)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        runCatching {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(44_100)
            rec.setAudioEncodingBitRate(128_000)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            recorderRef = rec
            activeFileRef = outFile
            elapsedMs = 0L
            isRecording = true
            vm.haptic(14L)
        }.onFailure {
            runCatching { rec.reset() }
            runCatching { rec.release() }
            outFile.delete()
            vm.showToast("Unable to start microphone recording", ToastTone.ERROR)
        }
    }

    fun togglePlayback(entry: RecordingEntry) {
        if (isRecording) {
            vm.showToast("Stop recording before playback", ToastTone.DEFAULT)
            return
        }
        if (playingPath == entry.file.absolutePath) {
            val p = playerRef
            if (p != null) {
                if (isPlaying) {
                    runCatching { p.pause() }
                    isPlaying = false
                } else {
                    runCatching { p.start() }
                    isPlaying = true
                }
            }
            return
        }
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(entry.file.absolutePath)
                prepare()
                setOnCompletionListener {
                    playingPath = null
                    isPlaying = false
                    runCatching { release() }
                    playerRef = null
                }
                start()
            }
            playerRef = mp
            playingPath = entry.file.absolutePath
            isPlaying = true
        }.onFailure {
            stopPlayback()
            vm.showToast("Unable to play recording", ToastTone.ERROR)
        }
    }

    fun shareRecording(entry: RecordingEntry) {
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", entry.file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = AeroMimeTypes.AUDIO_MP4
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(intent, "Share recording"))
        }.onFailure {
            vm.showToast("Unable to share recording", ToastTone.ERROR)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
        if (granted) {
            startRecording()
        } else {
            vm.showToast("Microphone permission is required", ToastTone.ERROR)
        }
    }

    LaunchedEffect(Unit) { refreshRecordings() }

    LaunchedEffect(isRecording) {
        val started = System.currentTimeMillis()
        while (isRecording) {
            elapsedMs = System.currentTimeMillis() - started
            delay(200L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && recorderRef != null) {
                stopRecording(saveToast = false)
            } else if (event == Lifecycle.Event.ON_STOP) {
                stopPlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (recorderRef != null) stopRecording(saveToast = false)
            stopPlayback()
        }
    }

    val pulseScale = if (isRecording && !reducedMotion) {
        rememberInfiniteTransition(label = "rec_pulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "rec_scale",
        ).value
    } else 1f
    val btnColor by animateColorAsState(
        targetValue = if (isRecording) c.ink else RecordRed,
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "rec_btn_color",
    )

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        // Hero Timer & Record Button
        ImageSettingsCard(contentPadding = PaddingValues(vertical = 28.dp, horizontal = 20.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = formatDurationMmSs(elapsedMs),
                    color = if (isRecording) RecordRed else c.ink,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 52.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isRecording) "Recording…" else "Ready to record",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(22.dp))
                val interaction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(CircleShape)
                        .background(btnColor)
                        .clickable(
                            interactionSource = interaction,
                            indication = ripple(color = Color.White),
                            onClick = {
                                if (isRecording) {
                                    stopRecording()
                                } else if (hasAudioPerm) {
                                    startRecording()
                                } else {
                                    permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        )
                        .testTag("voice_recorder_toggle_button"),
                ) {
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.bg),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Start recording",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
            }
        }

        // Saved Recordings List
        ImageSettingsCard(title = "Saved Recordings", count = "${recordings.size}") {
            if (recordings.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = c.muted.copy(alpha = 0.6f),
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "No recordings yet",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 14.sp,
                    )
                }
            } else {
                recordings.forEachIndexed { idx, entry ->
                    key(entry.file.absolutePath) {
                        val active = playingPath == entry.file.absolutePath && isPlaying
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                IconButton(
                                    onClick = { togglePlayback(entry) },
                                    modifier = Modifier.testTag("recording_play_$idx"),
                                ) {
                                    Icon(
                                        imageVector = if (active) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                                        contentDescription = if (active) "Pause recording" else "Play recording",
                                        tint = if (active) c.accent else c.ink,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.displayName,
                                        color = c.ink,
                                        fontFamily = AeroSans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${entry.dateLabel} · ${formatDurationMmSs(entry.durationMs)}",
                                        color = c.muted,
                                        fontFamily = AeroMono,
                                        fontSize = 10.5.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                IconButton(onClick = {
                                    renameTarget = entry
                                    renameText = entry.displayName
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Rename recording", tint = c.muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { shareRecording(entry) }) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Share recording", tint = c.muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deleteTarget = entry }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete recording", tint = c.muted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (idx < recordings.lastIndex) HorizontalDivider(color = c.divider)
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = c.surface,
            title = { Text("Rename Recording", color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold) },
            text = {
                AeroTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = "Name",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val safe = sanitizeRecordingName(renameText)
                    val dest = File(target.file.parentFile, "$safe.m4a")
                    if (dest.absolutePath != target.file.absolutePath && dest.exists()) {
                        vm.showToast("A recording with that name exists", ToastTone.ERROR)
                    } else {
                        if (playingPath == target.file.absolutePath) stopPlayback()
                        val ok = target.file.renameTo(dest)
                        if (ok) {
                            vm.showToast("Recording renamed", ToastTone.OK)
                            refreshRecordings()
                        } else {
                            vm.showToast("Unable to rename recording", ToastTone.ERROR)
                        }
                    }
                    renameTarget = null
                }) {
                    Text("Save", color = c.accent, fontFamily = AeroMono, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = c.muted, fontFamily = AeroMono)
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = c.surface,
            title = { Text("Delete Recording", color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold) },
            text = {
                Text("Delete \"${target.displayName}\"? This cannot be undone.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (playingPath == target.file.absolutePath) stopPlayback()
                    if (target.file.delete()) {
                        vm.showToast("Recording deleted", ToastTone.OK)
                    } else {
                        vm.showToast("Unable to delete recording", ToastTone.ERROR)
                    }
                    deleteTarget = null
                    refreshRecordings()
                }) {
                    Text("Delete", color = RecordRed, fontFamily = AeroMono, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = c.muted, fontFamily = AeroMono)
                }
            },
        )
    }
}
