package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val CARDINAL_POINTS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
private val COMPASS_CARDINAL_ANGLES = listOf(
    0 to "N", 45 to "NE", 90 to "E", 135 to "SE",
    180 to "S", 225 to "SW", 270 to "W", 315 to "NW"
)

fun azimuthToCardinal(degrees: Float): String {
    val normalized = ((degrees % 360f) + 360f) % 360f
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return CARDINAL_POINTS[index]
}

fun cardinalFullName(code: String): String = when (code) {
    "N" -> "North"
    "NE" -> "North-East"
    "E" -> "East"
    "SE" -> "South-East"
    "S" -> "South"
    "SW" -> "South-West"
    "W" -> "West"
    "NW" -> "North-West"
    else -> code
}

fun smoothAzimuthDegrees(current: Float, target: Float, alpha: Float = 0.22f): Float {
    val curNorm = ((current % 360f) + 360f) % 360f
    val tgtNorm = ((target % 360f) + 360f) % 360f
    val delta = ((tgtNorm - curNorm + 540f) % 360f) - 180f
    return ((curNorm + alpha * delta) % 360f + 360f) % 360f
}

/**
 * Returns (pitchDegrees, rollDegrees) in [-90, 90] from a device gravity/acceleration vector.
 * When flat face-up (gx = 0, gy = 0, gz = 9.81), returns (0f, 0f).
 */
fun computePitchRollDegrees(gx: Float, gy: Float, gz: Float): Pair<Float, Float> {
    val pitch = Math.toDegrees(
        atan2(gy.toDouble(), hypot(gx.toDouble(), gz.toDouble()))
    ).toFloat()
    val roll = Math.toDegrees(
        atan2(gx.toDouble(), hypot(gy.toDouble(), gz.toDouble()))
    ).toFloat()
    return pitch to roll
}

@Composable
fun CompassLevelScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Both, 1 = Compass, 2 = Level

    var compassAvailable by remember { mutableStateOf(true) }
    var levelAvailable by remember { mutableStateOf(true) }
    var compassSourceName by remember { mutableStateOf("Initializing...") }
    var accuracyStatus by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }

    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var hasCompassReading by remember { mutableStateOf(false) }

    var rawPitchDeg by remember { mutableFloatStateOf(0f) }
    var rawRollDeg by remember { mutableFloatStateOf(0f) }
    var pitchOffsetDeg by rememberSaveable { mutableFloatStateOf(0f) }
    var rollOffsetDeg by rememberSaveable { mutableFloatStateOf(0f) }

    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            compassAvailable = false
            levelAvailable = false
            return@DisposableEffect onDispose {}
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)

        val useRotationVector = rotationSensor != null
        val canFallbackCompass = accelSensor != null && magSensor != null
        compassAvailable = useRotationVector || canFallbackCompass
        compassSourceName = when {
            useRotationVector -> "Rotation Vector"
            canFallbackCompass -> "Accelerometer + Magnetometer"
            else -> "Unavailable"
        }

        val levelSensor = gravitySensor ?: accelSensor
        levelAvailable = levelSensor != null

        val accelReading = FloatArray(3)
        val magReading = FloatArray(3)
        val filteredGravity = FloatArray(3)
        var hasAccel = false
        var hasMag = false
        var hasGravityInit = false

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
                        azimuthDeg = if (hasCompassReading) {
                            smoothAzimuthDegrees(azimuthDeg, rawDeg, alpha = 0.24f)
                        } else {
                            hasCompassReading = true
                            rawDeg
                        }
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magReading, 0, 3)
                        hasMag = true
                        if (!useRotationVector && hasAccel) {
                            if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) {
                                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                                val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
                                azimuthDeg = if (hasCompassReading) {
                                    smoothAzimuthDegrees(azimuthDeg, rawDeg, alpha = 0.2f)
                                } else {
                                    hasCompassReading = true
                                    rawDeg
                                }
                            }
                        }
                    }

                    Sensor.TYPE_GRAVITY -> {
                        val (p, r) = computePitchRollDegrees(event.values[0], event.values[1], event.values[2])
                        rawPitchDeg = rawPitchDeg * 0.65f + p * 0.35f
                        rawRollDeg = rawRollDeg * 0.65f + r * 0.35f
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelReading, 0, 3)
                        hasAccel = true

                        if (!useRotationVector && hasMag) {
                            if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) {
                                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                                val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
                                azimuthDeg = if (hasCompassReading) {
                                    smoothAzimuthDegrees(azimuthDeg, rawDeg, alpha = 0.2f)
                                } else {
                                    hasCompassReading = true
                                    rawDeg
                                }
                            }
                        }

                        if (gravitySensor == null) {
                            if (!hasGravityInit) {
                                System.arraycopy(event.values, 0, filteredGravity, 0, 3)
                                hasGravityInit = true
                            } else {
                                val alpha = 0.18f
                                filteredGravity[0] = filteredGravity[0] + alpha * (event.values[0] - filteredGravity[0])
                                filteredGravity[1] = filteredGravity[1] + alpha * (event.values[1] - filteredGravity[1])
                                filteredGravity[2] = filteredGravity[2] + alpha * (event.values[2] - filteredGravity[2])
                            }
                            val (p, r) = computePitchRollDegrees(
                                filteredGravity[0],
                                filteredGravity[1],
                                filteredGravity[2]
                            )
                            rawPitchDeg = p
                            rawRollDeg = r
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD || sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    accuracyStatus = accuracy
                }
            }
        }

        fun registerSensors() {
            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            }
            if (!useRotationVector && magSensor != null) {
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            } else if (magSensor != null) {
                // Also listen for magnetometer accuracy updates when available
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
            if (gravitySensor != null) {
                sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_UI)
            }
            if (accelSensor != null && (gravitySensor == null || !useRotationVector)) {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregisterSensors() {
            sensorManager.unregisterListener(listener)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensors()
                Lifecycle.Event.ON_PAUSE -> unregisterSensors()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensors()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterSensors()
        }
    }

    val calPitch = (rawPitchDeg - pitchOffsetDeg).coerceIn(-90f, 90f)
    val calRoll = (rawRollDeg - rollOffsetDeg).coerceIn(-90f, 90f)
    val totalTilt = hypot(calPitch.toDouble(), calRoll.toDouble()).toFloat().coerceIn(0f, 90f)
    val isLevel = abs(calPitch) <= 1.0f && abs(calRoll) <= 1.0f

    ToolScreenScaffold(
        title = "Compass & Bubble Level",
        subtitle = "Hardware orientation & spirit level sensors",
        tool = AeroTool.COMPASS_LEVEL,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassChip(
                    label = "Both",
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compass_mode_both")
                )
                LiquidGlassChip(
                    label = "Compass",
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compass_mode_compass")
                )
                LiquidGlassChip(
                    label = "Level",
                    selected = selectedMode == 2,
                    onClick = { selectedMode = 2 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compass_mode_level")
                )
            }
        }

        if (selectedMode == 0 || selectedMode == 1) {
            item {
                CompassSectionCard(
                    available = compassAvailable,
                    azimuthDeg = azimuthDeg,
                    hasReading = hasCompassReading,
                    accuracyStatus = accuracyStatus,
                    sourceName = compassSourceName
                )
            }
        }

        if (selectedMode == 0 || selectedMode == 2) {
            item {
                BubbleLevelSectionCard(
                    available = levelAvailable,
                    pitchDeg = calPitch,
                    rollDeg = calRoll,
                    totalTiltDeg = totalTilt,
                    isLevel = isLevel,
                    hasCustomCalibration = pitchOffsetDeg != 0f || rollOffsetDeg != 0f,
                    onCalibrateZero = {
                        pitchOffsetDeg = rawPitchDeg
                        rollOffsetDeg = rawRollDeg
                    },
                    onResetCalibration = {
                        pitchOffsetDeg = 0f
                        rollOffsetDeg = 0f
                    }
                )
            }
        }
    }
}

@Composable
private fun CompassSectionCard(
    available: Boolean,
    azimuthDeg: Float,
    hasReading: Boolean,
    accuracyStatus: Int,
    sourceName: String
) {
    val cardinal = azimuthToCardinal(azimuthDeg)
    val roundedDeg = azimuthDeg.roundToInt() % 360
    val textMeasurer = rememberTextMeasurer()

    val (accuracyLabel, accuracyColor) = when (accuracyStatus) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High Accuracy" to Color(0xFF10B981)
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium Accuracy" to Color(0xFFF59E0B)
        else -> "Low — Wave Figure-8" to Color(0xFFEF4444)
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 26.dp,
        elevated = true,
        contentPadding = PaddingValues(18.dp)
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
                    text = "DIGITAL COMPASS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accuracyColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = accuracyLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accuracyColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!available) {
                Text(
                    text = "Compass magnetometer or rotation vector sensor is unavailable on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                Text(
                    text = "${roundedDeg}° $cardinal",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("compass_heading_readout")
                )
                Text(
                    text = if (hasReading) {
                        "${cardinalFullName(cardinal)} • $sourceName"
                    } else {
                        "Waiting for sensor event..."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CompassDialCanvas(
                    azimuthDeg = azimuthDeg,
                    textMeasurer = textMeasurer,
                    modifier = Modifier.size(248.dp)
                )
            }
        }
    }
}

@Composable
private fun CompassDialCanvas(
    azimuthDeg: Float,
    textMeasurer: TextMeasurer,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = MaterialTheme.colorScheme.outlineVariant
    val northRed = Color(0xFFEF4444)

    val labelStyleMajor = remember(onSurface) {
        TextStyle(
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface
        )
    }
    val labelStyleNorth = remember {
        TextStyle(
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = northRed
        )
    }
    val labelStyleMinor = remember(onVariant) {
        TextStyle(
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = onVariant
        )
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.45f

        // Outer glass dial ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = outline.copy(alpha = 0.55f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = outline.copy(alpha = 0.28f),
            radius = radius * 0.68f,
            center = center,
            style = Stroke(width = 1.5f)
        )

        // Rotating compass rose
        rotate(degrees = -azimuthDeg, pivot = center) {
            for (deg in 0 until 360 step 5) {
                val rad = Math.toRadians(deg.toDouble() - 90.0)
                val isMajor = deg % 30 == 0
                val isMid = deg % 15 == 0
                val innerR = when {
                    isMajor -> radius * 0.80f
                    isMid -> radius * 0.86f
                    else -> radius * 0.91f
                }
                val outerR = radius * 0.96f
                val stroke = when {
                    deg == 0 -> 4.5f
                    isMajor -> 3f
                    isMid -> 2f
                    else -> 1.2f
                }
                val tickColor = when {
                    deg == 0 -> northRed
                    isMajor -> onSurface.copy(alpha = 0.85f)
                    else -> onVariant.copy(alpha = 0.45f)
                }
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
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }

            // Cardinal & intercardinal labels
            COMPASS_CARDINAL_ANGLES.forEach { (deg, text) ->
                val rad = Math.toRadians(deg.toDouble() - 90.0)
                val labelRadius = radius * 0.62f
                val style = when (text) {
                    "N" -> labelStyleNorth
                    "E", "S", "W" -> labelStyleMajor
                    else -> labelStyleMinor
                }
                val layout = textMeasurer.measure(text, style = style)
                val lx = center.x + (labelRadius * cos(rad)).toFloat() - layout.size.width / 2f
                val ly = center.y + (labelRadius * sin(rad)).toFloat() - layout.size.height / 2f
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(lx, ly)
                )
            }

            // North pointer triangle inside rose
            val northTip = Offset(center.x, center.y - radius * 0.43f)
            val northPath = Path().apply {
                moveTo(northTip.x, northTip.y)
                lineTo(center.x - 10f, center.y - 6f)
                lineTo(center.x + 10f, center.y - 6f)
                close()
            }
            drawPath(path = northPath, color = northRed.copy(alpha = 0.88f))

            val southPath = Path().apply {
                moveTo(center.x, center.y + radius * 0.43f)
                lineTo(center.x - 10f, center.y + 6f)
                lineTo(center.x + 10f, center.y + 6f)
                close()
            }
            drawPath(path = southPath, color = onVariant.copy(alpha = 0.45f))
        }

        // Fixed top lubber line showing current phone heading
        drawLine(
            color = primaryColor,
            start = Offset(center.x, center.y - radius - 10f),
            end = Offset(center.x, center.y - radius + 14f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )

        // Center hub
        drawCircle(color = primaryColor, radius = 7f, center = center)
        drawCircle(color = Color.White, radius = 3f, center = center)
    }
}

@Composable
private fun BubbleLevelSectionCard(
    available: Boolean,
    pitchDeg: Float,
    rollDeg: Float,
    totalTiltDeg: Float,
    isLevel: Boolean,
    hasCustomCalibration: Boolean,
    onCalibrateZero: () -> Unit,
    onResetCalibration: () -> Unit
) {
    val levelAccent by animateColorAsState(
        targetValue = if (isLevel) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
        label = "level_accent"
    )

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 26.dp,
        elevated = true,
        tintColor = if (isLevel) Color(0xFF10B981) else null,
        contentPadding = PaddingValues(18.dp)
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
                    text = "2D BUBBLE LEVEL",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = levelAccent
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = levelAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (isLevel) "LEVEL" else String.format("%.1f° TILT", totalTiltDeg),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = levelAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!available) {
                Text(
                    text = "Gravity / accelerometer sensor is unavailable on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                BubbleLevelCanvas(
                    pitchDeg = pitchDeg,
                    rollDeg = rollDeg,
                    isLevel = isLevel,
                    levelAccent = levelAccent,
                    modifier = Modifier.size(216.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AxisReadoutTile(
                        label = "Pitch (Y)",
                        value = String.format("%+.1f°", pitchDeg),
                        accent = levelAccent,
                        modifier = Modifier.weight(1f)
                    )
                    AxisReadoutTile(
                        label = "Roll (X)",
                        value = String.format("%+.1f°", rollDeg),
                        accent = levelAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCalibrateZero,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("level_calibrate_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Zero / Calibrate")
                    }
                    if (hasCustomCalibration) {
                        OutlinedButton(
                            onClick = onResetCalibration,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("level_reset_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset Zero")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AxisReadoutTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = accent
            )
        }
    }
}

@Composable
private fun BubbleLevelCanvas(
    pitchDeg: Float,
    rollDeg: Float,
    isLevel: Boolean,
    levelAccent: Color,
    modifier: Modifier = Modifier
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val vialRadius = minOf(size.width, size.height) * 0.45f
        val bubbleRadius = vialRadius * 0.19f
        val maxTravel = vialRadius - bubbleRadius - 6f

        // Vial liquid backdrop
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    levelAccent.copy(alpha = if (isLevel) 0.22f else 0.10f),
                    levelAccent.copy(alpha = 0.03f)
                ),
                center = center,
                radius = vialRadius
            ),
            radius = vialRadius,
            center = center
        )

        // Concentric target rings
        drawCircle(
            color = outline.copy(alpha = 0.6f),
            radius = vialRadius,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = outline.copy(alpha = 0.35f),
            radius = vialRadius * 0.62f,
            center = center,
            style = Stroke(width = 1.5f)
        )
        drawCircle(
            color = if (isLevel) levelAccent else outline.copy(alpha = 0.55f),
            radius = bubbleRadius + 4f,
            center = center,
            style = Stroke(width = if (isLevel) 3f else 1.8f)
        )

        // Crosshairs
        drawLine(
            color = onVariant.copy(alpha = 0.3f),
            start = Offset(center.x - vialRadius, center.y),
            end = Offset(center.x + vialRadius, center.y),
            strokeWidth = 1.5f
        )
        drawLine(
            color = onVariant.copy(alpha = 0.3f),
            start = Offset(center.x, center.y - vialRadius),
            end = Offset(center.x, center.y + vialRadius),
            strokeWidth = 1.5f
        )

        // Map tilt (-45° .. +45°) onto vial travel radius (bubble floats toward the raised side)
        val normX = (-rollDeg / 45f).coerceIn(-1f, 1f)
        val normY = (pitchDeg / 45f).coerceIn(-1f, 1f)
        var dx = normX * maxTravel
        var dy = normY * maxTravel
        val dist = hypot(dx, dy)
        if (dist > maxTravel && dist > 0f) {
            dx = (dx / dist) * maxTravel
            dy = (dy / dist) * maxTravel
        }

        val bubbleCenter = Offset(center.x + dx, center.y + dy)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    levelAccent.copy(alpha = 0.85f),
                    levelAccent.copy(alpha = 0.45f)
                ),
                center = Offset(bubbleCenter.x - bubbleRadius * 0.25f, bubbleCenter.y - bubbleRadius * 0.25f),
                radius = bubbleRadius * 1.2f
            ),
            radius = bubbleRadius,
            center = bubbleCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.6f),
            radius = bubbleRadius,
            center = bubbleCenter,
            style = Stroke(width = 1.5f)
        )
    }
}
