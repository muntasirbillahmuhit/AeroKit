package com.example.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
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

private fun cardinalDirection(deg: Float): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val norm = ((deg % 360f) + 360f) % 360f
    return dirs[(norm / 45f).roundToInt() % 8]
}

@Composable
fun CompassTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("compass")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var heading by remember { mutableStateOf<Float?>(null) }
    var targetBearing by remember { mutableStateOf<Int?>(null) }
    var manualAngle by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val dm = ctx.getSystemService(DisplayManager::class.java)
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val grav = FloatArray(3)
        val geomag = FloatArray(3)
        var hasGrav = false
        var hasMag = false

        val rMat = FloatArray(9)
        val outR = FloatArray(9)
        val orient = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rMat, event.values)
                } else {
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        System.arraycopy(event.values, 0, grav, 0, 3); hasGrav = true
                    } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                        System.arraycopy(event.values, 0, geomag, 0, 3); hasMag = true
                    }
                    if (!hasGrav || !hasMag) return
                    if (!SensorManager.getRotationMatrix(rMat, null, grav, geomag)) return
                }
                val rotation = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                when (rotation) {
                    Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(rMat, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, outR)
                    Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(rMat, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, outR)
                    Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(rMat, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, outR)
                    else -> System.arraycopy(rMat, 0, outR, 0, 9)
                }
                SensorManager.getOrientation(outR, orient)
                val deg = ((Math.toDegrees(orient[0].toDouble()).toFloat() % 360f) + 360f) % 360f
                heading = deg
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (rotSensor != null) sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        else {
            accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            mag?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }
        onDispose { sm.unregisterListener(listener) }
    }

    val displayHeading = heading ?: manualAngle
    val bearingDelta = targetBearing?.let { ((((it - displayHeading) % 360f) + 540f) % 360f) - 180f }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(250.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension / 2f - 10.dp.toPx()
                        drawCircle(c.divider, r, Offset(cx, cy), style = Stroke(2.dp.toPx()))
                        drawCircle(c.divider.copy(alpha = 0.5f), r - 12.dp.toPx(), Offset(cx, cy), style = Stroke(1.dp.toPx()))
                        rotate(-displayHeading, Offset(cx, cy)) {
                            for (i in 0 until 72) {
                                val deg = i * 5f
                                val rad = Math.toRadians((deg - 90f).toDouble())
                                val isMajor = deg % 30f == 0f
                                val rIn = r - (if (isMajor) 20.dp.toPx() else 10.dp.toPx())
                                val rOut = r - 2.dp.toPx()
                                drawLine(
                                    color = if (deg == 0f) c.accent else c.muted,
                                    start = Offset(cx + rIn * cos(rad).toFloat(), cy + rIn * sin(rad).toFloat()),
                                    end = Offset(cx + rOut * cos(rad).toFloat(), cy + rOut * sin(rad).toFloat()),
                                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.dp.toPx(),
                                )
                            }
                            targetBearing?.let { tb ->
                                rotate(tb.toFloat(), Offset(cx, cy)) {
                                    val tri = Path().apply {
                                        moveTo(cx, cy - r + 2.dp.toPx())
                                        lineTo(cx - 7.dp.toPx(), cy - r + 16.dp.toPx())
                                        lineTo(cx + 7.dp.toPx(), cy - r + 16.dp.toPx())
                                        close()
                                    }
                                    drawPath(tri, c.ok)
                                }
                            }
                        }
                        // Fixed top indicator
                        drawLine(c.accent, Offset(cx, 0f), Offset(cx, 20.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${displayHeading.roundToInt()}°", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 42.sp)
                        Text(cardinalDirection(displayHeading), color = c.accent, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                AeroButton(
                    text = if (targetBearing == null) "Lock Bearing" else "Unlock ($targetBearing°)",
                    icon = if (targetBearing == null) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = { targetBearing = if (targetBearing == null) displayHeading.roundToInt() else null },
                )
                bearingDelta?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Target delta: ${if (it > 0) "+${it.roundToInt()}° R" else "${it.roundToInt()}° L"}",
                        color = c.muted, fontFamily = AeroMono, fontSize = 12.sp,
                    )
                }
            }
        }

        if (heading == null) {
            AeroCard {
                Text("Waiting for magnetometer / rotation vector sensor. Use manual protractor preview below if your device lacks one.", color = c.muted, fontFamily = AeroSans, fontSize = 12.5.sp)
                Spacer(Modifier.height(8.dp))
                Slider(value = manualAngle, onValueChange = { manualAngle = it }, valueRange = 0f..359f, colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent))
            }
        }
    }
}

@Composable
fun BubbleLevelTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("bubble_level")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var pitch by remember { mutableFloatStateOf(0f) }
    var roll by remember { mutableFloatStateOf(0f) }
    var hold by remember { mutableStateOf(false) }

    DisposableEffect(hold) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (hold) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                roll = Math.toDegrees(atan2(-x.toDouble(), sqrt((y * y + z * z).toDouble()))).toFloat()
                pitch = Math.toDegrees(atan2(y.toDouble(), sqrt((x * x + z * z).toDouble()))).toFloat()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val isLevel = abs(pitch) < 1.2f && abs(roll) < 1.2f

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(230.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension / 2f - 12.dp.toPx()
                        drawCircle(c.surface2, r, Offset(cx, cy))
                        drawCircle(if (isLevel) c.ok else c.divider, r, Offset(cx, cy), style = Stroke(2.dp.toPx()))
                        drawCircle(c.divider, r * 0.5f, Offset(cx, cy), style = Stroke(1.dp.toPx()))
                        drawLine(c.divider, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 1.dp.toPx())
                        drawLine(c.divider, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 1.dp.toPx())
                        val bx = (cx + (roll / 45f).coerceIn(-0.85f, 0.85f) * r)
                        val by = (cy - (pitch / 45f).coerceIn(-0.85f, 0.85f) * r)
                        drawCircle(if (isLevel) c.ok else c.accent, 18.dp.toPx(), Offset(bx, by))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Pitch", String.format(Locale.US, "%.1f°", pitch), Modifier.weight(1f))
                    StatTile("Roll", String.format(Locale.US, "%.1f°", roll), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                AeroButton(if (hold) "Resume Live" else "Hold Reading", icon = if (hold) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, variant = AeroButtonVariant.SECONDARY, onClick = { hold = !hold })
            }
        }
    }
}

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
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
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
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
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
    val tool = remember { ToolRegistry.toolById("magnetometer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    var z by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var supported by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sensor == null) supported = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                x = event.values[0]; y = event.values[1]; z = event.values[2]
                hasReading = true
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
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
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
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

@SuppressLint("MissingPermission")
@Composable
fun AltimeterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("altimeter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var pressureHpa by remember { mutableStateOf<Float?>(null) }
    var gpsAltM by remember { mutableStateOf<Double?>(null) }
    var hasLocPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }

    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocPerm = granted
    }

    DisposableEffect(hasLocPerm) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val baro = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) { pressureHpa = event.values[0] }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        baro?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }

        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val locListener = LocationListener { loc: Location -> if (loc.hasAltitude()) gpsAltM = loc.altitude }
        if (hasLocPerm && lm != null) {
            runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 1f, locListener) }
        }
        onDispose {
            sm.unregisterListener(listener)
            if (hasLocPerm && lm != null) runCatching { lm.removeUpdates(locListener) }
        }
    }

    val altM = pressureHpa?.let { SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, it).toDouble() } ?: gpsAltM

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })
        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(altM?.let { "${it.roundToInt()} m" } ?: "—", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 52.sp)
                Text(if (pressureHpa != null) "BAROMETRIC ELEVATION" else if (gpsAltM != null) "GPS ELEVATION" else "WAITING FOR BAROMETER / GPS", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Pressure", pressureHpa?.let { "%.1f hPa".format(it) } ?: "N/A", Modifier.weight(1f))
                    StatTile("Feet", altM?.let { "${(it * 3.28084).roundToInt()} ft" } ?: "—", Modifier.weight(1f))
                }
                if (!hasLocPerm) {
                    Spacer(Modifier.height(12.dp))
                    AeroButton("Enable GPS Elevation", icon = Icons.Outlined.MyLocation, variant = AeroButtonVariant.SECONDARY, onClick = {
                        locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    })
                }
            }
        }
    }
}

@Composable
fun FlashlightTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("flashlight")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var mode by remember { mutableStateOf("torch") } // torch, screen, strobe, sos
    var on by remember { mutableStateOf(false) }
    var strobeHz by remember { mutableFloatStateOf(4f) }

    val cm = remember { ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    val camId = remember {
        runCatching {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun setLed(enabled: Boolean) {
        if (camId != null) runCatching { cm.setTorchMode(camId, enabled) }
    }

    DisposableEffect(Unit) { onDispose { setLed(false) } }

    LaunchedEffect(on, mode, strobeHz) {
        if (!on) { setLed(false); return@LaunchedEffect }
        when (mode) {
            "torch" -> setLed(true)
            "screen" -> setLed(false)
            "strobe" -> {
                val periodMs = (500f / strobeHz.coerceAtLeast(1f)).toLong().coerceAtLeast(60L)
                while (isActive && on) {
                    setLed(true); delay(periodMs)
                    setLed(false); delay(periodMs)
                }
            }
            "sos" -> {
                val pattern = listOf(180L, 180L, 180L, 180L, 180L, 420L, 520L, 180L, 520L, 180L, 520L, 420L, 180L, 180L, 180L, 180L, 180L, 900L)
                while (isActive && on) {
                    pattern.forEachIndexed { idx, dur ->
                        if (!isActive || !on) return@LaunchedEffect
                        setLed(idx % 2 == 0)
                        delay(dur)
                    }
                }
            }
        }
    }

    if (on && mode == "screen") {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(Color.White).padding(24.dp),
        ) {
            AeroButton("Turn Off Screen Light", variant = AeroButtonVariant.PRIMARY, onClick = { on = false })
        }
        return
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroChip("Torch", mode == "torch", { mode = "torch" })
                AeroChip("Screen", mode == "screen", { mode = "screen" })
                AeroChip("Strobe", mode == "strobe", { mode = "strobe" })
                AeroChip("SOS", mode == "sos", { mode = "sos" })
            }
            Spacer(Modifier.height(18.dp))
            AeroButton(
                text = if (on) "TURN OFF" else "TURN ON",
                icon = if (on) Icons.Outlined.FlashlightOff else Icons.Outlined.FlashlightOn,
                variant = if (on) AeroButtonVariant.PRIMARY else AeroButtonVariant.ACCENT,
                onClick = {
                    if (mode != "screen" && camId == null) {
                        vm.showToast("No camera flash LED available — switching to Screen Light", ToastTone.DEFAULT)
                        mode = "screen"
                    }
                    on = !on
                    vm.haptic(14L)
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            )
            if (mode == "strobe") {
                Spacer(Modifier.height(14.dp))
                Text("STROBE SPEED: ${strobeHz.roundToInt()} HZ", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                Slider(value = strobeHz, onValueChange = { strobeHz = it }, valueRange = 1f..10f, colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent))
            }
        }
    }
}

@Composable
fun VibrationMeterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("haptic_tester")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var accelMag by remember { mutableFloatStateOf(0f) }
    var peakMag by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var sensorAvailable by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensorAvailable = sensor != null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
                val total = abs(sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH)
                accelMag = total
                hasReading = true
                if (total > peakMag) peakMag = total
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    @Suppress("DEPRECATION")
    fun pulse(pattern: LongArray) {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        else v?.vibrate(pattern, -1)
    }

    val gaugeSegments = listOf(c.ok, c.warn, c.accent)
    // Align needle transitions directly with Low / Moderate / High vibration thresholds
    val gaugeProgress = when {
        !sensorAvailable || !hasReading -> 0f
        accelMag < 0.8f -> (accelMag / 0.8f).coerceIn(0f, 1f) * (1f / 3f)
        accelMag <= 3.0f -> (1f / 3f) + (((accelMag - 0.8f) / 2.2f).coerceIn(0f, 1f) * (1f / 3f))
        else -> (2f / 3f) + (((accelMag - 3.0f) / 12.0f).coerceIn(0f, 1f) * (1f / 3f))
    }
    val (statusLabel, statusColor) = when {
        !sensorAvailable -> "Accelerometer unavailable" to c.muted
        !hasReading -> "Waiting for sensor" to c.muted
        accelMag < 0.8f -> "Low Vibration" to c.ok
        accelMag <= 3.0f -> "Moderate Vibration" to c.warn
        else -> "High Vibration" to c.accent
    }
    val readoutColor = when {
        !sensorAvailable || !hasReading -> c.muted
        accelMag > 3.0f -> c.accent
        else -> c.ink
    }

    StandardToolScreen(maxContentWidth = 560.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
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
                    minLabel = "0 m/s²",
                    maxLabel = "15+ m/s²",
                    isActive = sensorAvailable && hasReading,
                    showNeedle = true,
                    showProgressArcWithNeedle = true,
                    accessibilityLabel = if (sensorAvailable && hasReading) {
                        "Vibration ${String.format(Locale.US, "%.2f", accelMag)} meters per second squared, $statusLabel"
                    } else {
                        statusLabel
                    },
                )
                Spacer(Modifier.height(14.dp))
                AeroMeterReadout(
                    valueText = if (sensorAvailable && hasReading) String.format(Locale.US, "%.2f", accelMag) else "—",
                    unitText = "M/S²",
                    valueColor = readoutColor,
                )
                Spacer(Modifier.height(12.dp))
                AeroMeterConditionBadge(
                    label = statusLabel,
                    dotColor = statusColor,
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
                    Column {
                        Text(
                            text = "PEAK ACCELERATION",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (peakMag > 0f) String.format(Locale.US, "%.2f m/s²", peakMag) else "—",
                            color = if (peakMag > 3.0f) c.accent else c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                        )
                    }
                    AeroButton(
                        text = "Reset Peak",
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        enabled = peakMag > 0f,
                        onClick = { peakMag = 0f },
                        modifier = Modifier.testTag("vibration_reset_peak_button"),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Text(
                    text = "HOW TO USE",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AeroGuideRow("Place the device on a stable surface.")
                    AeroGuideRow("Avoid touching or moving the device during measurement.")
                    AeroGuideRow("Monitor real-time vibration levels.")
                }
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AeroReferenceRow(
                        dotColor = c.ok,
                        label = "Low Vibration",
                        range = "< 0.8 m/s²",
                        highlighted = sensorAvailable && hasReading && accelMag < 0.8f,
                    )
                    AeroReferenceRow(
                        dotColor = c.warn,
                        label = "Moderate Vibration",
                        range = "0.8 – 3.0 m/s²",
                        highlighted = sensorAvailable && hasReading && accelMag in 0.8f..3.0f,
                    )
                    AeroReferenceRow(
                        dotColor = c.accent,
                        label = "High Vibration",
                        range = "> 3.0 m/s²",
                        highlighted = sensorAvailable && hasReading && accelMag > 3.0f,
                    )
                }
            }
        }

        AeroCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
            AeroSectionHeader("Test Haptic Patterns")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton(
                    text = "Tap",
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = { pulse(longArrayOf(0, 25)) },
                    modifier = Modifier.weight(1f).testTag("haptic_tap_button"),
                )
                AeroButton(
                    text = "Double",
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = { pulse(longArrayOf(0, 40, 60, 40)) },
                    modifier = Modifier.weight(1f).testTag("haptic_double_button"),
                )
                AeroButton(
                    text = "SOS",
                    variant = AeroButtonVariant.ACCENT,
                    compact = true,
                    onClick = { pulse(longArrayOf(0, 60, 60, 60, 60, 180, 60, 180)) },
                    modifier = Modifier.weight(1f).testTag("haptic_sos_button"),
                )
            }
        }
    }
}
