package com.example.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.sensor.MagneticVibrationController
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.*

@SuppressLint("MissingPermission")
@Composable
fun SoundMeterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("sound_meter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var listening by remember { mutableStateOf(false) }
    var hasMeasured by remember { mutableStateOf(false) }
    var db by remember { mutableDoubleStateOf(0.0) }
    var peakDb by remember { mutableDoubleStateOf(0.0) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
        if (granted) listening = true else vm.showToast("Microphone permission denied", ToastTone.ERROR)
    }

    LaunchedEffect(listening, hasPerm) {
        if (!listening || !hasPerm) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val sampleRate = 44100
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(2048)
            val recorder = runCatching {
                AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf)
            }.getOrNull() ?: return@withContext
            val buffer = ShortArray(minBuf)
            runCatching { recorder.startRecording() }.onFailure { recorder.release(); return@withContext }
            try {
                while (isActive && listening) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) sum += buffer[i].toDouble() * buffer[i].toDouble()
                        val rms = sqrt(sum / read)
                        val calcDb = if (rms > 1.0) (20.0 * log10(rms / 32768.0) + 90.0).coerceIn(15.0, 120.0) else 20.0
                        db = calcDb
                        hasMeasured = true
                        if (calcDb > peakDb) peakDb = calcDb
                    }
                    delay(100L)
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
            }
        }
    }

    val gaugeSegments = listOf(c.muted, c.ok, c.warn, c.accent)
    val gaugeProgress = if (hasMeasured) ((db - 15.0) / 105.0).toFloat().coerceIn(0f, 1f) else 0f
    val (levelLabel, levelColor) = when {
        !hasMeasured && listening -> "Starting microphone" to c.muted
        !hasMeasured -> "Ready to measure" to c.muted
        db < 40.0 -> (if (listening) "Quiet" else "Paused · Quiet") to c.muted
        db < 65.0 -> (if (listening) "Moderate" else "Paused · Moderate") to c.ok
        db < 85.0 -> (if (listening) "Loud" else "Paused · Loud") to c.warn
        else -> (if (listening) "Very loud" else "Paused · Very loud") to c.accent
    }
    val readoutColor = when {
        !hasMeasured -> c.muted
        db >= 85.0 -> c.accent
        else -> c.ink
    }

    StandardToolScreen(maxContentWidth = 560.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        AeroCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AeroSemicircularGauge(
                    progress = gaugeProgress,
                    segmentColors = gaugeSegments,
                    minLabel = "15 dB",
                    maxLabel = "120 dB",
                    isActive = hasMeasured,
                    showNeedle = false,
                    accessibilityLabel = if (hasMeasured) "Sound level ${db.roundToInt()} decibels, $levelLabel" else "Sound meter idle",
                    centerContent = {
                        AeroMeterReadout(
                            valueText = if (hasMeasured) "${db.roundToInt()}" else "—",
                            unitText = "dB",
                            valueColor = readoutColor,
                        )
                    },
                )
                Spacer(Modifier.height(14.dp))
                AeroMeterConditionBadge(
                    label = levelLabel,
                    dotColor = if (listening && hasMeasured) levelColor else levelColor.copy(alpha = 0.65f),
                )
                Spacer(Modifier.height(22.dp))
                AeroButton(
                    text = if (listening) "Stop Recording" else "Start Recording",
                    icon = if (listening) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    variant = if (listening) AeroButtonVariant.ACCENT else AeroButtonVariant.PRIMARY,
                    onClick = {
                        if (listening) listening = false
                        else if (hasPerm) listening = true
                        else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sound_meter_toggle_button"),
                )
            }
        }

        AeroCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = "PEAK LEVEL",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.9.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (peakDb > 0.0) "${peakDb.roundToInt()} dB" else "—",
                            color = if (peakDb >= 85.0) c.accent else c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                        )
                    }
                    AeroButton(
                        text = "Reset Peak",
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        enabled = peakDb > 0.0,
                        onClick = { peakDb = 0.0 },
                        modifier = Modifier.testTag("sound_meter_reset_peak_button"),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Text(
                    text = "Approximate ambient sound pressure level from the device microphone (uncalibrated).",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
fun LightMeterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("light_meter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var lux by remember { mutableStateOf<Float?>(null) }
    var peak by remember { mutableFloatStateOf(0f) }
    var sensorAvailable by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
        sensorAvailable = sensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                lux = event.values[0]
                if (event.values[0] > peak) peak = event.values[0]
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val currentLux = lux
    val condition = when {
        !sensorAvailable -> "Light sensor unavailable"
        currentLux == null -> "Waiting for light sensor"
        currentLux < 10f -> "Dark"
        currentLux < 100f -> "Dim indoor"
        currentLux < 500f -> "Office / room light"
        currentLux < 10000f -> "Bright indoor / overcast"
        else -> "Direct sunlight"
    }

    // Perceptual piecewise mapping aligned with the 4 gauge segments
    val gaugeProgress = when {
        currentLux == null -> 0f
        currentLux < 10f -> (currentLux / 10f).coerceIn(0f, 1f) * 0.25f
        currentLux < 500f -> 0.25f + (((currentLux - 10f) / 490f).coerceIn(0f, 1f) * 0.25f)
        currentLux < 10000f -> 0.50f + (((currentLux - 500f) / 9500f).coerceIn(0f, 1f) * 0.25f)
        else -> 0.75f + (((currentLux - 10000f) / 90000f).coerceIn(0f, 1f) * 0.25f)
    }

    val gaugeSegments = listOf(c.muted, c.ok, c.warn, c.accent)
    val conditionColor = when {
        currentLux == null || currentLux < 10f -> c.muted
        currentLux < 500f -> c.ok
        currentLux < 10000f -> c.warn
        else -> c.accent
    }

    StandardToolScreen(maxContentWidth = 560.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        AeroCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AeroSemicircularGauge(
                    progress = gaugeProgress,
                    segmentColors = gaugeSegments,
                    minLabel = "0 lx",
                    maxLabel = "10k+ lx",
                    isActive = currentLux != null,
                    showNeedle = true,
                    accessibilityLabel = if (currentLux != null) "Illuminance ${currentLux.roundToInt()} lux, $condition" else condition,
                )
                Spacer(Modifier.height(14.dp))
                AeroMeterReadout(
                    valueText = currentLux?.roundToInt()?.toString() ?: "—",
                    unitText = "LUX",
                    valueColor = if (currentLux == null) c.muted else c.ink,
                )
                Spacer(Modifier.height(12.dp))
                AeroMeterConditionBadge(
                    label = condition,
                    dotColor = conditionColor,
                )
            }
        }

        AeroCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "PEAK ILLUMINANCE",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.9.sp,
                    )
                    Text(
                        text = if (peak > 0f) "${peak.roundToInt()} lx" else "—",
                        color = c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Text(
                    text = "LIGHT LEVEL REFERENCE",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AeroReferenceRow(
                        dotColor = c.muted,
                        label = "Dark",
                        range = "< 10 lux",
                        highlighted = currentLux != null && currentLux < 10f,
                    )
                    AeroReferenceRow(
                        dotColor = c.ok,
                        label = "Dim / Office indoor",
                        range = "10 – 499 lux",
                        highlighted = currentLux != null && currentLux >= 10f && currentLux < 500f,
                    )
                    AeroReferenceRow(
                        dotColor = c.warn,
                        label = "Bright / Overcast",
                        range = "500 – 9,999 lux",
                        highlighted = currentLux != null && currentLux >= 500f && currentLux < 10000f,
                    )
                    AeroReferenceRow(
                        dotColor = c.accent,
                        label = "Direct sunlight",
                        range = "10,000+ lux",
                        highlighted = currentLux != null && currentLux >= 10000f,
                    )
                }
            }
        }
    }
}

@Composable
fun MagnetometerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tool = remember { ToolRegistry.toolById("magnetometer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val themePrefs by vm.themePrefs.collectAsStateWithLifecycle()

    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    var z by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var supported by remember { mutableStateOf(true) }

    val vibrationController = remember(ctx) { MagneticVibrationController(ctx) }
    LaunchedEffect(themePrefs.hapticFeedback) {
        vibrationController.setEnabled(themePrefs.hapticFeedback)
    }

    DisposableEffect(lifecycleOwner, vibrationController) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sensor == null) supported = false

        var registered = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val rx = event.values[0]
                val ry = event.values[1]
                val rz = event.values[2]
                x = rx; y = ry; z = rz
                hasReading = true
                vibrationController.onMagneticFieldReading(rx, ry, rz)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        fun startListening() {
            if (registered || sensor == null) return
            vibrationController.start()
            registered = sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }

        fun stopListening() {
            if (registered) {
                sm.unregisterListener(listener)
                registered = false
            }
            vibrationController.stop()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startListening()
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                -> stopListening()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startListening()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopListening()
            vibrationController.release()
        }
    }

    val mag = sqrt(x * x + y * y + z * z)
    val gaugeSegments = listOf(c.ok, c.warn, c.accent)
    // Align needle transitions directly with the 3 detection status zones
    val gaugeProgress = when {
        !supported || !hasReading -> 0f
        mag <= 65f -> (mag / 65f).coerceIn(0f, 1f) * (1f / 3f)
        mag <= 120f -> (1f / 3f) + (((mag - 65f) / 55f).coerceIn(0f, 1f) * (1f / 3f))
        else -> (2f / 3f) + (((mag - 120f) / 80f).coerceIn(0f, 1f) * (1f / 3f))
    }
    val (statusLabel, statusColor) = when {
        !supported -> "No hardware magnetometer" to c.muted
        !hasReading -> "Waiting for sensor" to c.muted
        mag <= 65f -> "No Metal" to c.ok
        mag <= 120f -> "Metal Detected" to c.warn
        else -> "High Magnetic Field" to c.accent
    }
    val readoutColor = when {
        !supported || !hasReading -> c.muted
        mag > 120f -> c.accent
        else -> c.ink
    }

    StandardToolScreen(maxContentWidth = 560.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        AeroCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AeroSemicircularGauge(
                    progress = gaugeProgress,
                    segmentColors = gaugeSegments,
                    minLabel = "0 µT",
                    maxLabel = "200+ µT",
                    isActive = supported && hasReading,
                    showNeedle = true,
                    showProgressArcWithNeedle = true,
                    accessibilityLabel = if (supported && hasReading) {
                        "Magnetic field ${String.format(Locale.US, "%.1f", mag)} microtesla, $statusLabel"
                    } else {
                        statusLabel
                    },
                )
                Spacer(Modifier.height(14.dp))
                AeroMeterReadout(
                    valueText = if (supported && hasReading) String.format(Locale.US, "%.1f", mag) else "—",
                    unitText = "µT",
                    valueColor = readoutColor,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (supported && hasReading) String.format(Locale.US, "%.0f mG", mag * 10f) else "— mG",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(12.dp))
                AeroMeterConditionBadge(
                    label = statusLabel,
                    dotColor = statusColor,
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("X (µT)", String.format(Locale.US, "%.1f", x), Modifier.weight(1f))
                    StatTile("Y (µT)", String.format(Locale.US, "%.1f", y), Modifier.weight(1f))
                    StatTile("Z (µT)", String.format(Locale.US, "%.1f", z), Modifier.weight(1f))
                }
            }
        }

        AeroCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "HOW TO USE",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AeroGuideRow("Move your device slowly near objects.")
                    AeroGuideRow("Higher values indicate magnetic field changes.")
                    AeroGuideRow("Values above 120 µT indicate a high magnetic field.")
                }
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Text(
                    text = "DETECTION THRESHOLDS",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AeroReferenceRow(
                        dotColor = c.ok,
                        label = "No Metal",
                        range = "≤ 65 µT",
                        highlighted = supported && hasReading && mag <= 65f,
                    )
                    AeroReferenceRow(
                        dotColor = c.warn,
                        label = "Metal Detected",
                        range = "66 – 120 µT",
                        highlighted = supported && hasReading && mag > 65f && mag <= 120f,
                    )
                    AeroReferenceRow(
                        dotColor = c.accent,
                        label = "High Magnetic Field",
                        range = "> 120 µT",
                        highlighted = supported && hasReading && mag > 120f,
                    )
                }
            }
        }
    }
}

