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

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("${db.roundToInt()} dB", color = if (db > 80) c.accent else c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 54.sp)
                Text("APPROXIMATE AMBIENT SPL", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)) {
                    val frac = ((db - 20.0) / 90.0).toFloat().coerceIn(0f, 1f)
                    Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if (db > 80) c.accent else c.ok))
                }
                Spacer(Modifier.height(14.dp))
                StatTile("Peak Level", "${peakDb.roundToInt()} dB", Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroButton(
                        text = if (listening) "Stop Mic" else "Start Sound Meter",
                        icon = if (listening) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = {
                            if (listening) listening = false
                            else if (hasPerm) listening = true
                            else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AeroButton("Reset Peak", variant = AeroButtonVariant.SECONDARY, onClick = { peakDb = 0.0 })
                }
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

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_LIGHT)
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

    val condition = when {
        lux == null -> "Waiting for light sensor"
        lux!! < 10f -> "Dark"
        lux!! < 100f -> "Dim indoor"
        lux!! < 500f -> "Office / room light"
        lux!! < 10000f -> "Bright indoor / overcast"
        else -> "Direct sunlight"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })
        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                Text(lux?.let { "${it.roundToInt()} lx" } ?: "—", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 52.sp)
                Text(condition.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.5.sp)
                Spacer(Modifier.height(14.dp))
                StatTile("Peak Illuminance", "${peak.roundToInt()} lx", Modifier.fillMaxWidth())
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
    var supported by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sensor == null) supported = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                x = event.values[0]; y = event.values[1]; z = event.values[2]
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val mag = sqrt(x * x + y * y + z * z)
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })
        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(if (supported) String.format(Locale.US, "%.1f µT", mag) else "N/A", color = if (mag > 120f) c.accent else c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 46.sp)
                Text(if (supported) String.format(Locale.US, "%.0f mG", mag * 10f) else "No hardware magnetometer", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("X (µT)", "%.1f".format(x), Modifier.weight(1f))
                    StatTile("Y (µT)", "%.1f".format(y), Modifier.weight(1f))
                    StatTile("Z (µT)", "%.1f".format(z), Modifier.weight(1f))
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

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
                val total = abs(sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH)
                accelMag = total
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

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(String.format(Locale.US, "%.2f m/s²", accelMag), color = if (accelMag > 3f) c.accent else c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 44.sp)
                Text("NET ACCELERATION", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Spacer(Modifier.height(12.dp))
                Box(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)) {
                    Box(modifier = Modifier.fillMaxWidth((accelMag / 15f).coerceIn(0f, 1f)).fillMaxHeight().background(c.accent))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Peak", "%.2f m/s²".format(peakMag), Modifier.weight(1f))
                    AeroButton("Reset Peak", variant = AeroButtonVariant.SECONDARY, onClick = { peakMag = 0f }, modifier = Modifier.weight(1f))
                }
            }
        }

        AeroCard {
            AeroSectionHeader("Test Haptic Patterns")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton("Tap", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { pulse(longArrayOf(0, 25)) }, modifier = Modifier.weight(1f))
                AeroButton("Double", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { pulse(longArrayOf(0, 40, 60, 40)) }, modifier = Modifier.weight(1f))
                AeroButton("SOS", variant = AeroButtonVariant.ACCENT, compact = true, onClick = { pulse(longArrayOf(0, 60, 60, 60, 60, 180, 60, 180)) }, modifier = Modifier.weight(1f))
            }
        }
    }
}
