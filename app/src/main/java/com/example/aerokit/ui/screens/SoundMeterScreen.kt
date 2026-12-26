package com.example.aerokit.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.util.findHostActivity
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class NoiseClassification(
    val label: String,
    val example: String,
    val color: Color
)

private val NOISE_GREEN = Color(0xFF15803D)
private val NOISE_TEAL = Color(0xFF0E7490)
private val NOISE_AMBER = Color(0xFFD97706)
private val NOISE_ORANGE = Color(0xFFEA580C)
private val NOISE_RED = Color(0xFFE53935)

fun computeRmsAmplitude(samples: ShortArray, count: Int): Double {
    if (count <= 0 || samples.isEmpty()) return 0.0
    val safeCount = count.coerceAtMost(samples.size)
    var sumSquares = 0.0
    for (i in 0 until safeCount) {
        val normalized = samples[i] / 32768.0
        sumSquares += normalized * normalized
    }
    return sqrt(sumSquares / safeCount)
}

/**
 * Converts normalized PCM RMS amplitude [0.0..1.0] to an estimated dB SPL readout [0..120].
 * Uses 0 dBFS ~= 94 dB SPL reference plus optional user calibration offset.
 */
fun rmsToDecibels(
    rms: Double,
    calibrationOffsetDb: Float = 0f,
    referenceFullScaleDb: Float = 94f
): Float {
    val safeRms = max(rms, 1e-5)
    val dbfs = 20.0 * log10(safeRms)
    return (referenceFullScaleDb + dbfs.toFloat() + calibrationOffsetDb).coerceIn(0f, 120f)
}

fun smoothDecibels(previousDb: Float, targetDb: Float, alpha: Float = 0.28f): Float {
    val safeAlpha = alpha.coerceIn(0.01f, 1f)
    return (previousDb + safeAlpha * (targetDb - previousDb)).coerceIn(0f, 120f)
}

fun classifyNoiseEnvironment(db: Float): NoiseClassification = when {
    db < 30f -> NoiseClassification("Very Quiet", "Whisper / Rustling leaves", NOISE_GREEN)
    db < 50f -> NoiseClassification("Quiet Room", "Library / Soft ambient hum", NOISE_TEAL)
    db < 70f -> NoiseClassification("Moderate", "Normal conversation / Office", NOISE_AMBER)
    db < 85f -> NoiseClassification("Loud", "Busy street / Vacuum cleaner", NOISE_ORANGE)
    else -> NoiseClassification("Very Loud", "Heavy traffic / Hearing risk", NOISE_RED)
}

@SuppressLint("MissingPermission")
@Composable
fun SoundMeterScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    var isListening by rememberSaveable { mutableStateOf(true) }
    var calibrationOffsetDb by rememberSaveable { mutableFloatStateOf(0f) }
    var audioError by remember { mutableStateOf<String?>(null) }

    var rawCurrentDb by remember { mutableFloatStateOf(0f) }
    var rawMinDb by remember { mutableStateOf<Float?>(null) }
    var rawMaxDb by remember { mutableStateOf<Float?>(null) }
    var rawSumDb by remember { mutableDoubleStateOf(0.0) }
    var sampleCount by remember { mutableIntStateOf(0) }
    var rawHistory by remember { mutableStateOf<List<Float>>(emptyList()) }
    var retryCounter by remember { mutableIntStateOf(0) }

    val activity = remember(context) { context.findHostActivity() }
    val permissionNavigator = com.example.aerokit.ui.components.LocalPermissionNavigator.current
    val hasMicHardware = remember(context) {
        com.example.aerokit.permissions.SmartPermissionManager.isHardwareAvailable(
            context,
            com.example.aerokit.permissions.SmartPermissionManager.soundMeterRequirement
        )
    }
    var micSnapshot by remember {
        mutableStateOf(
            com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                context = context,
                requirement = com.example.aerokit.permissions.SmartPermissionManager.soundMeterRequirement,
                activity = activity
            )
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val updated = com.example.aerokit.permissions.SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = com.example.aerokit.permissions.SmartPermissionManager.soundMeterRequirement,
            results = mapOf(Manifest.permission.RECORD_AUDIO to granted),
            activity = activity
        )
        micSnapshot = updated
        hasMicPermission = updated.isGrantedOrNotRequired
        if (granted) {
            audioError = null
            isListening = true
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val updated = com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                        context = context,
                        requirement = com.example.aerokit.permissions.SmartPermissionManager.soundMeterRequirement,
                        activity = activity
                    )
                    micSnapshot = updated
                    hasMicPermission = updated.isGrantedOrNotRequired
                    isLifecycleResumed = true
                }
                Lifecycle.Event.ON_PAUSE -> isLifecycleResumed = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(hasMicPermission, isListening, isLifecycleResumed, retryCounter) {
        if (!hasMicPermission || !isListening || !isLifecycleResumed) return@LaunchedEffect

        val initialDb = rawCurrentDb
        val initialHasFirst = sampleCount > 0
        withContext(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            try {
                val sampleRates = intArrayOf(44100, 16000)
                var chosenRate = 44100
                var minBuf = AudioRecord.ERROR_BAD_VALUE

                for (rate in sampleRates) {
                    val buf = AudioRecord.getMinBufferSize(
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    if (buf > 0) {
                        chosenRate = rate
                        minBuf = buf
                        break
                    }
                }

                if (minBuf <= 0) {
                    withContext(Dispatchers.Main) {
                        audioError = "Microphone audio input is unavailable on this device."
                    }
                    return@withContext
                }

                val bufferSize = maxOf(minBuf * 2, chosenRate / 10 * 2)
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    chosenRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    withContext(Dispatchers.Main) {
                        audioError = "Could not initialize device microphone."
                    }
                    return@withContext
                }

                withContext(Dispatchers.Main) {
                    audioError = null
                }

                recorder.startRecording()
                val readChunkSize = (chosenRate / 12).coerceAtLeast(512)
                val shortBuffer = ShortArray(readChunkSize)
                var smoothed = initialDb
                var hasFirst = initialHasFirst
                var lastUiEmitMs = 0L

                while (isActive) {
                    val read = recorder.read(shortBuffer, 0, shortBuffer.size)
                    if (read > 0) {
                        val rms = computeRmsAmplitude(shortBuffer, read)
                        val instantDb = rmsToDecibels(rms)
                        smoothed = if (hasFirst) smoothDecibels(smoothed, instantDb, 0.30f) else instantDb
                        hasFirst = true

                        val nowMs = android.os.SystemClock.elapsedRealtime()
                        if (lastUiEmitMs == 0L || (nowMs - lastUiEmitMs) >= 75L) {
                            lastUiEmitMs = nowMs
                            withContext(Dispatchers.Main) {
                                rawCurrentDb = smoothed
                                rawMinDb = minOf(rawMinDb ?: smoothed, smoothed)
                                rawMaxDb = maxOf(rawMaxDb ?: smoothed, smoothed)
                                rawSumDb += smoothed.toDouble()
                                sampleCount += 1
                                rawHistory = (rawHistory + smoothed).takeLast(64)
                            }
                        }
                    } else if (read < 0) {
                        withContext(Dispatchers.Main) {
                            audioError = "Microphone stream interrupted (code $read)."
                        }
                        break
                    }
                }
            } catch (_: SecurityException) {
                withContext(Dispatchers.Main) {
                    hasMicPermission = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    audioError = "Unable to capture audio: ${e.message ?: "Microphone busy"}"
                }
            } finally {
                try {
                    if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                } catch (_: Exception) {}
                try {
                    recorder?.release()
                } catch (_: Exception) {}
            }
        }
    }

    val displayedCurrent = (rawCurrentDb + calibrationOffsetDb).coerceIn(0f, 120f)
    val displayedMin = rawMinDb?.let { (it + calibrationOffsetDb).coerceIn(0f, 120f) }
    val displayedMax = rawMaxDb?.let { (it + calibrationOffsetDb).coerceIn(0f, 120f) }
    val displayedAvg = if (sampleCount > 0) {
        ((rawSumDb / sampleCount).toFloat() + calibrationOffsetDb).coerceIn(0f, 120f)
    } else null

    val classification = classifyNoiseEnvironment(displayedCurrent)
    val isHighNoise = displayedCurrent >= 85f
    val meterAccent = if (isHighNoise) palette.accent else palette.textPrimary
    val animatedGaugeDb by animateFloatAsState(
        targetValue = if (hasMicPermission && sampleCount > 0) displayedCurrent else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "db_gauge_sweep"
    )

    fun resetSessionStats() {
        rawMinDb = if (sampleCount > 0) rawCurrentDb else null
        rawMaxDb = if (sampleCount > 0) rawCurrentDb else null
        rawSumDb = if (sampleCount > 0) rawCurrentDb.toDouble() else 0.0
        sampleCount = if (sampleCount > 0) 1 else 0
        rawHistory = if (sampleCount > 0) listOf(rawCurrentDb) else emptyList()
    }

    ToolScreenScaffold(
        title = "Sound Meter",
        subtitle = "Real-time microphone decibel monitor",
        tool = AeroTool.SOUND_METER,
        onBackClick = onBackClick
    ) {
        if (!hasMicHardware) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Microphone Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "This device does not report an available microphone for live decibel measurements.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else if (!hasMicPermission) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Microphone Permission Needed",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "AeroKit uses your device microphone locally to sample ambient audio pressure in real time. Audio is never recorded to storage or sent off-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        val openSettingsInstead = micSnapshot.isPermanentlyDenied
                        AeroPrimaryButton(
                            onClick = {
                                if (permissionNavigator != null) {
                                    permissionNavigator.requestRequirement(
                                        com.example.aerokit.permissions.SmartPermissionManager.soundMeterRequirement
                                    ) {
                                        audioError = null
                                        hasMicPermission = true
                                        isListening = true
                                    }
                                } else if (openSettingsInstead) {
                                    com.example.aerokit.permissions.SmartPermissionManager.openAppSettings(context)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            useAccent = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grant_mic_permission_button")
                        ) {
                            Text(if (openSettingsInstead) "Open Microphone Settings" else "Enable Microphone")
                        }
                    }
                }
            }
        } else {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = if (isHighNoise) palette.accent else palette.divider,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AMBIENT LEVEL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceSecondary)
                                    .border(1.dp, if (isHighNoise) palette.accent else palette.divider, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (isListening && audioError == null) {
                                        classification.label.uppercase()
                                    } else if (audioError != null) {
                                        "UNAVAILABLE"
                                    } else {
                                        "PAUSED"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isHighNoise || audioError != null) palette.accent else palette.textPrimary
                                )
                            }
                        }

                        if (audioError != null) {
                            Text(
                                text = audioError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.accent,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            AeroSecondaryButton(
                                onClick = {
                                    audioError = null
                                    retryCounter += 1
                                }
                            ) {
                                Text("Retry Microphone")
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                            ) {
                                DecibelArcGauge(
                                    dbValue = animatedGaugeDb,
                                    isHighNoise = isHighNoise,
                                    modifier = Modifier.size(210.dp)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (sampleCount > 0) String.format(Locale.US, "%.1f", displayedCurrent) else "--.-",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AeroMonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = meterAccent,
                                        modifier = Modifier.testTag("sound_meter_db_readout")
                                    )
                                    Text(
                                        text = if (calibrationOffsetDb != 0f) "dB SPL (calibrated)" else "est. dB (uncalibrated)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = classification.example,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = { isListening = !isListening },
                                useAccent = isListening,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_meter_toggle_button")
                            ) {
                                Text(if (isListening) "Pause" else "Resume")
                            }
                            AeroSecondaryButton(
                                onClick = { resetSessionStats() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_meter_reset_button")
                            ) {
                                Text("Reset Stats")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroStatBox(
                        label = "Min",
                        value = displayedMin?.let { String.format(Locale.US, "%.1f dB", it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Avg",
                        value = displayedAvg?.let { String.format(Locale.US, "%.1f dB", it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Peak",
                        value = displayedMax?.let { String.format(Locale.US, "%.1f dB", it) } ?: "—",
                        highlightAccent = (displayedMax ?: 0f) >= 85f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                val adjustedHistory = remember(rawHistory, calibrationOffsetDb) {
                    rawHistory.map { (it + calibrationOffsetDb).coerceIn(0f, 120f) }
                }
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LIVE TIMELINE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = "85 dB DANGER THRESHOLD",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.accent
                            )
                        }
                        DecibelTimelineChart(
                            samples = adjustedHistory,
                            lineColor = if (isHighNoise) palette.accent else palette.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        )
                    }
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CALIBRATION OFFSET",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%+.1f dB", calibrationOffsetDb),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                    }
                    AeroSlider(
                        value = calibrationOffsetDb,
                        onValueChange = { raw ->
                            calibrationOffsetDb = (raw * 2f).roundToInt() / 2f
                        },
                        valueRange = -15f..15f,
                        useAccent = calibrationOffsetDb != 0f,
                        modifier = Modifier.testTag("sound_meter_calibration_slider")
                    )
                    Text(
                        text = "Phone microphones are not factory-calibrated SPL instruments. Default values estimate relative loudness around 94 dBFS; match against a reference meter to calibrate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    if (calibrationOffsetDb != 0f) {
                        TextButton(
                            onClick = { calibrationOffsetDb = 0f },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Reset Calibration", color = palette.accent)
                        }
                    }
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DECIBEL REFERENCE GUIDE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    ReferenceScaleRow("20 dB", "Whisper, quiet leaves", isDanger = false)
                    AeroDivider()
                    ReferenceScaleRow("40 dB", "Library, quiet home", isDanger = false)
                    AeroDivider()
                    ReferenceScaleRow("60 dB", "Normal conversation", isDanger = false)
                    AeroDivider()
                    ReferenceScaleRow("80 dB", "Busy city traffic", isDanger = false)
                    AeroDivider()
                    ReferenceScaleRow("100+ dB", "Power tools, live concert", isDanger = true)
                }
            }
        }
    }
}

@Composable
private fun ReferenceScaleRow(level: String, description: String, isDanger: Boolean) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = level,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = AeroMonoFontFamily
            ),
            color = if (isDanger) palette.accent else palette.textPrimary
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun DecibelArcGauge(
    dbValue: Float,
    isHighNoise: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val trackColor = palette.divider
    val tickColor = palette.textSecondary.copy(alpha = 0.65f)
    val sweepColor = if (isHighNoise) palette.accent else palette.textPrimary
    val dangerColor = palette.accent
    val surfaceColor = palette.surface

    Canvas(modifier = modifier) {
        val strokeWidth = 14.dp.toPx()
        val inset = strokeWidth / 2f + 10.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)

        val startAngle = 140f
        val maxSweep = 260f
        val fraction = (dbValue / 120f).coerceIn(0f, 1f)

        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = maxSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        if (fraction > 0.005f) {
            drawArc(
                color = sweepColor,
                startAngle = startAngle,
                sweepAngle = maxSweep * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
        }

        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = arcSize.width / 2f - strokeWidth * 0.85f
        val innerR = outerR - 8.dp.toPx()
        for (tickDb in 0..120 step 20) {
            val angleDeg = startAngle + (tickDb / 120f) * maxSweep
            val rad = Math.toRadians(angleDeg.toDouble())
            drawLine(
                color = if (tickDb >= 80) dangerColor else tickColor,
                start = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat()
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Butt
            )
        }

        val tipRad = Math.toRadians((startAngle + maxSweep * fraction).toDouble())
        val tipRadius = arcSize.width / 2f
        val tipCenter = Offset(
            center.x + (tipRadius * cos(tipRad)).toFloat(),
            center.y + (tipRadius * sin(tipRad)).toFloat()
        )
        drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = tipCenter)
        drawCircle(color = dangerColor, radius = 3.5.dp.toPx(), center = tipCenter)
    }
}

@Composable
private fun DecibelTimelineChart(
    samples: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val gridColor = palette.divider
    val dangerColor = palette.accent

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val warnY = h * (1f - (85f / 120f))
        drawLine(
            color = dangerColor.copy(alpha = 0.7f),
            start = Offset(0f, warnY),
            end = Offset(w, warnY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )

        val midY = h * (1f - (50f / 120f))
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )

        if (samples.size < 2) return@Canvas

        val linePath = Path()
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        samples.forEachIndexed { idx, db ->
            val x = idx * stepX
            val y = h * (1f - (db / 120f).coerceIn(0f, 1f))
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
        )
    }
}
