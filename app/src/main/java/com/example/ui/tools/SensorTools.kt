package com.example.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.*

private fun cardinalDirection(deg: Float): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val norm = ((deg % 360f) + 360f) % 360f
    return dirs[(norm / 45f).roundToInt() % 8]
}

@Composable
fun CompassTool(vm: AeroViewModel, initialTab: String? = null) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("compass")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "calibrate") 1 else 0) }
    var heading by remember { mutableStateOf<Float?>(null) }
    var fieldStrengthUt by remember { mutableStateOf<Float?>(null) }
    var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_NO_CONTACT) }
    var hasMagSensor by remember { mutableStateOf(true) }
    var targetBearing by remember { mutableStateOf<Int?>(null) }
    var manualAngle by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val dm = ctx.getSystemService(DisplayManager::class.java)
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        hasMagSensor = mag != null
        val grav = FloatArray(3)
        val geomag = FloatArray(3)
        var hasGrav = false
        var hasMag = false

        val rMat = FloatArray(9)
        val outR = FloatArray(9)
        val orient = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomag, 0, 3)
                        hasMag = true
                        fieldStrengthUt = sqrt(
                            geomag[0] * geomag[0] + geomag[1] * geomag[1] + geomag[2] * geomag[2],
                        )
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, grav, 0, 3)
                        hasGrav = true
                    }
                }
                val hasRotation = if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rMat, event.values)
                    true
                } else if (rotSensor == null && hasGrav && hasMag) {
                    SensorManager.getRotationMatrix(rMat, null, grav, geomag)
                } else {
                    false
                }
                if (hasRotation) {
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
            }
            override fun onAccuracyChanged(sensor: Sensor?, acc: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                    accuracy = acc
                }
            }
        }

        if (rotSensor != null) sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        mag?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val displayHeading = heading ?: manualAngle
    val bearingDelta = targetBearing?.let { ((((it - displayHeading) % 360f) + 540f) % 360f) - 180f }
    val (accLabel, accHint) = when (accuracy) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "HIGH" to "Magnetometer is well calibrated."
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "MEDIUM" to "Usable heading. Perform a slow figure-8 wave for best accuracy."
        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "LOW" to "Interference detected. Move away from magnets or metal and wave in a figure-8."
        else -> "UNRELIABLE" to "Sensor needs calibration or lacks magnetic lock. Rotate device along all 3 axes."
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        SegmentedOptionBar(
            options = listOf("Heading", "Calibration"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.testTag("compass_mode_tabs"),
        )

        if (activeTab == 0) {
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
        } else {
            if (!hasMagSensor) {
                AeroEmptyState(
                    icon = Icons.Outlined.ScreenRotation,
                    title = "Magnetometer unavailable",
                    message = "This device does not expose a magnetic field sensor required for compass calibration.",
                )
            } else {
                AeroCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f - 10.dp.toPx()
                                val center = Offset(size.width / 2f, size.height / 2f)
                                drawCircle(color = c.surface2, radius = r, center = center)
                                drawCircle(color = c.divider, radius = r, center = center, style = Stroke(width = 2.dp.toPx()))
                                val rad = Math.toRadians(((heading ?: 0f) - 90f).toDouble())
                                val tip = Offset(
                                    center.x + (r - 12.dp.toPx()) * cos(rad).toFloat(),
                                    center.y + (r - 12.dp.toPx()) * sin(rad).toFloat(),
                                )
                                drawLine(color = c.accent, start = center, end = tip, strokeWidth = 4.dp.toPx())
                                drawCircle(color = c.ink, radius = 6.dp.toPx(), center = center)
                            }
                            Text(
                                text = heading?.let { cardinalDirection(it) } ?: "—",
                                color = c.ink,
                                fontFamily = AeroDot,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                modifier = Modifier.padding(top = 62.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ImageMetricTile("Heading", heading?.let { "%.1f°".format(it) } ?: "—", modifier = Modifier.weight(1f))
                            ImageMetricTile("Field Strength", fieldStrengthUt?.let { "%.1f µT".format(it) } ?: "—", modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        ImageMetricTile(
                            label = "Calibration Accuracy",
                            value = accLabel,
                            valueColor = if (accuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH) c.ink else c.accent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = accHint,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                ToolInfoBanner(
                    text = "Calibration steps: (1) Step away from laptops, speakers, or magnetic phone cases. (2) Hold your phone flat and tilt smoothly in a wide figure-8 motion 3–4 times. (3) Typical Earth magnetic field strength is ~25–65 µT; significantly higher values indicate interference.",
                    icon = Icons.Outlined.ScreenRotation,
                )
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

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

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

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)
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
