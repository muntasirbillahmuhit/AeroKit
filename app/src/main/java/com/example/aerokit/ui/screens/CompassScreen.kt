package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CompassScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val darkTheme = LocalAeroDarkTheme.current

    var isHeld by rememberSaveable { mutableStateOf(false) }
    var lockedHeadingDeg by rememberSaveable { mutableStateOf<Float?>(null) }

    var compassAvailable by remember { mutableStateOf(true) }
    var compassSourceName by remember { mutableStateOf("Initializing...") }
    var accuracyStatus by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }

    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var hasCompassReading by remember { mutableStateOf(false) }
    var magneticFluxUt by remember { mutableFloatStateOf(0f) }
    var hasMagFieldReading by remember { mutableStateOf(false) }

    val heldState by rememberUpdatedState(isHeld)

    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            compassAvailable = false
            return@DisposableEffect onDispose {}
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val geomagRotationSensor = if (rotationSensor == null) {
            sensorManager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        } else {
            null
        }
        val activeRotationSensor = rotationSensor ?: geomagRotationSensor
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val useRotationVector = activeRotationSensor != null
        val canFallbackCompass = accelSensor != null && magSensor != null
        compassAvailable = useRotationVector || canFallbackCompass
        compassSourceName = when {
            rotationSensor != null -> "Rotation Vector"
            geomagRotationSensor != null -> "Geomagnetic Rotation Vector"
            canFallbackCompass -> "Accelerometer + Magnetometer"
            else -> "Unavailable"
        }

        val accelReading = FloatArray(3)
        val magReading = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (heldState) return
                val surfaceRotation = resolveDisplayRotation(context)

                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR,
                    Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
                        if (event.values.size >= 3) {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            val rawDeg = extractAzimuthFromRotationMatrix(
                                rawRotationMatrix = rotationMatrix,
                                surfaceRotation = surfaceRotation,
                                remappedMatrix = remappedMatrix,
                                orientationAngles = orientationAngles
                            )
                            azimuthDeg = if (hasCompassReading) {
                                smoothAzimuthDegrees(azimuthDeg, rawDeg, alpha = 0.24f)
                            } else {
                                hasCompassReading = true
                                rawDeg
                            }
                        }
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        if (event.values.size >= 3) {
                            System.arraycopy(event.values, 0, magReading, 0, 3)
                            hasMag = true
                            magneticFluxUt = computeMagneticFluxMicroTesla(
                                magReading[0],
                                magReading[1],
                                magReading[2]
                            )
                            hasMagFieldReading = true
                            if (!useRotationVector && hasAccel) {
                                if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) {
                                    val rawDeg = extractAzimuthFromRotationMatrix(
                                        rawRotationMatrix = rotationMatrix,
                                        surfaceRotation = surfaceRotation,
                                        remappedMatrix = remappedMatrix,
                                        orientationAngles = orientationAngles
                                    )
                                    azimuthDeg = if (hasCompassReading) {
                                        smoothAzimuthDegrees(azimuthDeg, rawDeg, alpha = 0.20f)
                                    } else {
                                        hasCompassReading = true
                                        rawDeg
                                    }
                                }
                            }
                        }
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        if (event.values.size >= 3) {
                            System.arraycopy(event.values, 0, accelReading, 0, 3)
                            hasAccel = true
                            if (!useRotationVector && hasMag) {
                                if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) {
                                    val rawDeg = extractAzimuthFromRotationMatrix(
                                        rawRotationMatrix = rotationMatrix,
                                        surfaceRotation = surfaceRotation,
                                        remappedMatrix = remappedMatrix,
                                        orientationAngles = orientationAngles
                                    )
                                    azimuthDeg = if (hasCompassReading) {
                                        smoothAzimuthDegrees(azimuthDeg, rawDeg, alpha = 0.20f)
                                    } else {
                                        hasCompassReading = true
                                        rawDeg
                                    }
                                }
                            }
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (
                    sensor.type == Sensor.TYPE_MAGNETIC_FIELD ||
                    sensor.type == Sensor.TYPE_ROTATION_VECTOR ||
                    sensor.type == Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR
                ) {
                    accuracyStatus = accuracy
                }
            }
        }

        fun registerSensors() {
            if (activeRotationSensor != null) {
                sensorManager.registerListener(listener, activeRotationSensor, SensorManager.SENSOR_DELAY_UI)
            }
            if (!useRotationVector && magSensor != null) {
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            } else if (magSensor != null) {
                sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
            if (!useRotationVector && accelSensor != null) {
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

    val cardinal = azimuthToCardinal(azimuthDeg)
    val roundedDeg = azimuthDeg.roundToInt() % 360
    val textMeasurer = rememberTextMeasurer()

    val highColor = if (darkTheme) Color(0xFF34D399) else Color(0xFF059669)
    val warnColor = if (darkTheme) Color(0xFFFBBF24) else Color(0xFFD97706)
    val errColor = MaterialTheme.colorScheme.error

    val (accuracyLabel, accuracyColor) = when (accuracyStatus) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High Accuracy" to highColor
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium Accuracy" to warnColor
        else -> "Low — Wave Figure-8" to errColor
    }

    val fieldState = if (hasMagFieldReading) classifyMagneticField(magneticFluxUt) else null
    val deltaFromLock = lockedHeadingDeg?.let { signedHeadingDeltaDegrees(it, azimuthDeg) }

    ToolScreenScaffold(
        title = "Digital Compass",
        subtitle = "Orientation vector & magnetic heading",
        tool = AeroTool.COMPASS,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassChip(
                    label = if (isHeld) "Resume Live" else "Hold Reading",
                    selected = isHeld,
                    onClick = { isHeld = !isHeld },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compass_hold_toggle")
                )
                LiquidGlassChip(
                    label = if (lockedHeadingDeg == null) "Lock Bearing" else "Bearing Locked",
                    selected = lockedHeadingDeg != null,
                    onClick = {
                        lockedHeadingDeg = if (lockedHeadingDeg == null) azimuthDeg else null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compass_lock_bearing_chip")
                )
            }
        }

        item {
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
                            text = if (isHeld) "HEADING · HELD" else "MAGNETIC HEADING",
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

                    if (!compassAvailable) {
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
                            text = if (hasCompassReading) {
                                "${cardinalFullName(cardinal)} • $compassSourceName"
                            } else {
                                "Waiting for sensor event..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        CompassDialCanvas(
                            azimuthDeg = azimuthDeg,
                            lockedHeadingDeg = lockedHeadingDeg,
                            textMeasurer = textMeasurer,
                            modifier = Modifier.size(260.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val magDisplay = if (hasMagFieldReading) {
                                String.format(Locale.US, "%.1f µT", magneticFluxUt)
                            } else {
                                "— µT"
                            }
                            val magColor = when (fieldState) {
                                MagneticFieldState.INTERFERENCE -> errColor
                                MagneticFieldState.LOW -> warnColor
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            CompassReadoutTile(
                                label = fieldState?.label ?: "Magnetic Field",
                                value = magDisplay,
                                accent = magColor,
                                modifier = Modifier.weight(1f)
                            )
                            val targetLabel = if (lockedHeadingDeg != null) {
                                val lockedRounded = lockedHeadingDeg!!.roundToInt() % 360
                                "Target ${lockedRounded}°"
                            } else {
                                "Bearing Lock"
                            }
                            val deltaValue = when {
                                deltaFromLock == null -> "Unlocked"
                                abs(deltaFromLock) < 1.5f -> "On Target"
                                deltaFromLock > 0f -> String.format(Locale.US, "+%.0f° R", deltaFromLock)
                                else -> String.format(Locale.US, "%.0f° L", deltaFromLock)
                            }
                            CompassReadoutTile(
                                label = targetLabel,
                                value = deltaValue,
                                accent = if (deltaFromLock != null && abs(deltaFromLock) < 1.5f) {
                                    highColor
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                lockedHeadingDeg = if (lockedHeadingDeg == null) azimuthDeg else null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("compass_lock_bearing_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (lockedHeadingDeg == null) {
                                    "Lock Current Bearing"
                                } else {
                                    "Clear Bearing Lock (${lockedHeadingDeg!!.roundToInt() % 360}°)"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompassReadoutTile(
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompassDialCanvas(
    azimuthDeg: Float,
    lockedHeadingDeg: Float?,
    textMeasurer: TextMeasurer,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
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

            if (lockedHeadingDeg != null) {
                val lockRad = Math.toRadians(lockedHeadingDeg.toDouble() - 90.0)
                val lockOuter = Offset(
                    center.x + (radius * 0.97f * cos(lockRad)).toFloat(),
                    center.y + (radius * 0.97f * sin(lockRad)).toFloat()
                )
                val lockInner = Offset(
                    center.x + (radius * 0.72f * cos(lockRad)).toFloat(),
                    center.y + (radius * 0.72f * sin(lockRad)).toFloat()
                )
                drawLine(
                    color = tertiaryColor,
                    start = lockInner,
                    end = lockOuter,
                    strokeWidth = 5.5f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = tertiaryColor,
                    radius = 6f,
                    center = lockOuter
                )
            }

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

        drawLine(
            color = primaryColor,
            start = Offset(center.x, center.y - radius - 10f),
            end = Offset(center.x, center.y - radius + 14f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )

        drawCircle(color = primaryColor, radius = 7f, center = center)
        drawCircle(color = Color.White, radius = 3f, center = center)
    }
}
