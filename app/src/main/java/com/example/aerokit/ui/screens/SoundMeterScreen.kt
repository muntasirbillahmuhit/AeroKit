package com.example.aerokit.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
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

private val NOISE_GREEN = Color(0xFF10B981)
private val NOISE_TEAL = Color(0xFF06B6D4)
private val NOISE_AMBER = Color(0xFFF59E0B)
private val NOISE_ORANGE = Color(0xFFF97316)
private val NOISE_RED = Color(0xFFEF4444)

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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            audioError = null
            isListening = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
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

        // Proceed even if FEATURE_MICROPHONE is absent in case an external/virtual audio input exists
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
                var smoothed = rawCurrentDb
                var hasFirst = sampleCount > 0

                while (isActive) {
                    val read = recorder.read(shortBuffer, 0, shortBuffer.size)
                    if (read > 0) {
                        val rms = computeRmsAmplitude(shortBuffer, read)
                        val instantDb = rmsToDecibels(rms)
                        smoothed = if (hasFirst) smoothDecibels(smoothed, instantDb, 0.30f) else instantDb
                        hasFirst = true

                        withContext(Dispatchers.Main) {
                            rawCurrentDb = smoothed
                            rawMinDb = minOf(rawMinDb ?: smoothed, smoothed)
                            rawMaxDb = maxOf(rawMaxDb ?: smoothed, smoothed)
                            rawSumDb += smoothed.toDouble()
                            sampleCount += 1
                            rawHistory = (rawHistory + smoothed).takeLast(64)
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
    val animatedAccent by animateColorAsState(
        targetValue = if (hasMicPermission && audioError == null) classification.color else MaterialTheme.colorScheme.primary,
        label = "db_accent"
    )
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
        if (!hasMicPermission) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    elevated = true,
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
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "AeroKit uses your device microphone locally to sample ambient audio pressure in real time. Audio is never recorded to storage or sent off-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grant_mic_permission_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Enable Microphone")
                        }
                    }
                }
            }
        } else {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    elevated = true,
                    tintColor = animatedAccent,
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
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = animatedAccent
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = animatedAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (isListening && audioError == null) {
                                        classification.label
                                    } else if (audioError != null) {
                                        "Unavailable"
                                    } else {
                                        "Paused"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = animatedAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (audioError != null) {
                            Text(
                                text = audioError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            OutlinedButton(
                                onClick = {
                                    audioError = null
                                    retryCounter += 1
                                },
                                shape = RoundedCornerShape(14.dp)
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
                                    accentColor = animatedAccent,
                                    modifier = Modifier.size(210.dp)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (sampleCount > 0) String.format("%.1f", displayedCurrent) else "--.-",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("sound_meter_db_readout")
                                    )
                                    Text(
                                        text = "dB SPL (est.)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = classification.example,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { isListening = !isListening },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_meter_toggle_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (isListening) "Pause" else "Resume")
                            }
                            OutlinedButton(
                                onClick = { resetSessionStats() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_meter_reset_button"),
                                shape = RoundedCornerShape(14.dp)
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
                    StatMiniCard(
                        label = "Min",
                        value = displayedMin?.let { String.format("%.1f dB", it) } ?: "—",
                        accent = NOISE_TEAL,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        label = "Avg",
                        value = displayedAvg?.let { String.format("%.1f dB", it) } ?: "—",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        label = "Peak",
                        value = displayedMax?.let { String.format("%.1f dB", it) } ?: "—",
                        accent = NOISE_RED,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                val adjustedHistory = remember(rawHistory, calibrationOffsetDb) {
                    rawHistory.map { (it + calibrationOffsetDb).coerceIn(0f, 120f) }
                }
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LIVE TIMELINE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "85 dB danger threshold",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DecibelTimelineChart(
                            samples = adjustedHistory,
                            accentColor = animatedAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        )
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CALIBRATION OFFSET",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = String.format("%+.1f dB", calibrationOffsetDb),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Slider(
                        value = calibrationOffsetDb,
                        onValueChange = { raw ->
                            calibrationOffsetDb = (raw * 2f).roundToInt() / 2f
                        },
                        valueRange = -15f..15f,
                        modifier = Modifier.testTag("sound_meter_calibration_slider")
                    )
                    if (calibrationOffsetDb != 0f) {
                        TextButton(
                            onClick = { calibrationOffsetDb = 0f },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Reset Calibration")
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "DECIBEL REFERENCE GUIDE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    ReferenceScaleRow("20 dB", "Whisper, quiet leaves", NOISE_GREEN)
                    ReferenceScaleRow("40 dB", "Library, quiet home", NOISE_TEAL)
                    ReferenceScaleRow("60 dB", "Normal conversation", NOISE_AMBER)
                    ReferenceScaleRow("80 dB", "Busy city traffic", NOISE_ORANGE)
                    ReferenceScaleRow("100+ dB", "Power tools, live concert", NOISE_RED)
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = accent
            )
        }
    }
}

@Composable
private fun ReferenceScaleRow(level: String, description: String, color: Color) {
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
                fontFamily = FontFamily.Monospace
            ),
            color = color
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DecibelArcGauge(
    dbValue: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Canvas(modifier = modifier) {
        val strokeWidth = 18.dp.toPx()
        val inset = strokeWidth / 2f + 10.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)

        val startAngle = 140f
        val maxSweep = 260f
        val fraction = (dbValue / 120f).coerceIn(0f, 1f)

        // Track arc
        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = maxSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Active sweep arc
        if (fraction > 0.005f) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(NOISE_GREEN, NOISE_TEAL, NOISE_AMBER, NOISE_ORANGE, NOISE_RED)
                ),
                startAngle = startAngle,
                sweepAngle = maxSweep * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        // Tick marks every 20 dB
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = arcSize.width / 2f - strokeWidth * 0.85f
        val innerR = outerR - 8.dp.toPx()
        for (tickDb in 0..120 step 20) {
            val angleDeg = startAngle + (tickDb / 120f) * maxSweep
            val rad = Math.toRadians(angleDeg.toDouble())
            drawLine(
                color = tickColor,
                start = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat()
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Indicator dot on active arc tip
        val tipRad = Math.toRadians((startAngle + maxSweep * fraction).toDouble())
        val tipRadius = arcSize.width / 2f
        val tipCenter = Offset(
            center.x + (tipRadius * cos(tipRad)).toFloat(),
            center.y + (tipRadius * sin(tipRad)).toFloat()
        )
        drawCircle(color = Color.White, radius = 6.dp.toPx(), center = tipCenter)
        drawCircle(color = accentColor, radius = 3.5.dp.toPx(), center = tipCenter)
    }
}

@Composable
private fun DecibelTimelineChart(
    samples: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 85 dB safety reference dashed line
        val warnY = h * (1f - (85f / 120f))
        drawLine(
            color = NOISE_RED.copy(alpha = 0.45f),
            start = Offset(0f, warnY),
            end = Offset(w, warnY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )

        // Mid reference line at 50 dB
        val midY = h * (1f - (50f / 120f))
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )

        if (samples.size < 2) return@Canvas

        val linePath = Path()
        val fillPath = Path()
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        samples.forEachIndexed { idx, db ->
            val x = idx * stepX
            val y = h * (1f - (db / 120f).coerceIn(0f, 1f))
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samples.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.32f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
