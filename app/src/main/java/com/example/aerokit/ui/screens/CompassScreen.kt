package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CompassScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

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

    val (accuracyLabel, accuracyColor) = when (accuracyStatus) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "HIGH ACCURACY" to palette.instrumentOk
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "MEDIUM ACCURACY" to palette.instrumentWarn
        else -> "LOW — FIGURE-8" to palette.accent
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
                AeroChip(
                    label = if (isHeld) "Resume Live" else "Hold Reading",
                    selected = isHeld,
                    onClick = { isHeld = !isHeld },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compass_hold_toggle")
                )
                AeroChip(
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
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = if (isHeld) palette.accent else palette.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, accuracyColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = accuracyLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accuracyColor
                            )
                        }
                    }

                    if (!compassAvailable) {
                        Text(
                            text = "Compass magnetometer or rotation vector sensor is unavailable on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.accent,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        Text(
                            text = "${roundedDeg}° $cardinal",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = AeroMonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("compass_heading_readout")
                        )
                        Text(
                            text = if (hasCompassReading) {
                                "${cardinalFullName(cardinal)} · $compassSourceName"
                            } else {
                                "Waiting for sensor event..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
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
                                MagneticFieldState.INTERFERENCE -> palette.accent
                                MagneticFieldState.LOW -> palette.instrumentWarn
                                else -> palette.textPrimary
                            }
                            CompassReadoutTile(
                                label = fieldState?.label ?: "Magnetic Field",
                                value = magDisplay,
                                accent = magColor,
                                modifier = Modifier.weight(1f)
                            )
                            val currentLock = lockedHeadingDeg
                            val targetLabel = if (currentLock != null) {
                                val lockedRounded = currentLock.roundToInt() % 360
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
                                    palette.instrumentOk
                                } else {
                                    palette.textPrimary
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val activeLock = lockedHeadingDeg
                        if (activeLock == null) {
                            AeroPrimaryButton(
                                onClick = { lockedHeadingDeg = azimuthDeg },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("compass_lock_bearing_button")
                            ) {
                                Text("Lock Current Bearing")
                            }
                        } else {
                            AeroSecondaryButton(
                                onClick = { lockedHeadingDeg = null },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("compass_lock_bearing_button")
                            ) {
                                Text("Clear Bearing Lock (${activeLock.roundToInt() % 360}°)")
                            }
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
    val palette = AeroThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = palette.textSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AeroMonoFontFamily,
                    fontFeatureSettings = "tnum"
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
    val palette = AeroThemeTokens.palette
    val onSurface = palette.textPrimary
    val onVariant = palette.textSecondary
    val divider = palette.divider
    val northRed = palette.accent
    val surfaceColor = palette.surface

    val labelStyleMajor = remember(onSurface) {
        TextStyle(
            fontSize = 14.sp,
            fontFamily = AeroMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = onSurface
        )
    }
    val labelStyleNorth = remember(northRed) {
        TextStyle(
            fontSize = 15.sp,
            fontFamily = AeroMonoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            color = northRed
        )
    }
    val labelStyleMinor = remember(onVariant) {
        TextStyle(
            fontSize = 10.sp,
            fontFamily = AeroMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = onVariant
        )
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.45f

        drawCircle(
            color = divider,
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = divider.copy(alpha = 0.6f),
            radius = radius * 0.68f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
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
                    deg == 0 -> 3.dp.toPx()
                    isMajor -> 2.dp.toPx()
                    isMid -> 1.4.dp.toPx()
                    else -> 0.9.dp.toPx()
                }
                val tickColor = when {
                    deg == 0 -> northRed
                    isMajor -> onSurface
                    else -> onVariant.copy(alpha = 0.55f)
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
                    cap = StrokeCap.Butt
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
                    color = onSurface,
                    start = lockInner,
                    end = lockOuter,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Butt
                )
                drawCircle(
                    color = northRed,
                    radius = 5.dp.toPx(),
                    center = lockOuter
                )
            }

            val northTip = Offset(center.x, center.y - radius * 0.43f)
            val northPath = Path().apply {
                moveTo(northTip.x, northTip.y)
                lineTo(center.x - 8.dp.toPx(), center.y - 4.dp.toPx())
                lineTo(center.x + 8.dp.toPx(), center.y - 4.dp.toPx())
                close()
            }
            drawPath(path = northPath, color = northRed)

            val southPath = Path().apply {
                moveTo(center.x, center.y + radius * 0.43f)
                lineTo(center.x - 8.dp.toPx(), center.y + 4.dp.toPx())
                lineTo(center.x + 8.dp.toPx(), center.y + 4.dp.toPx())
                close()
            }
            drawPath(path = southPath, color = onVariant.copy(alpha = 0.55f))
        }

        // Fixed lubber line at top
        drawLine(
            color = northRed,
            start = Offset(center.x, center.y - radius - 8.dp.toPx()),
            end = Offset(center.x, center.y - radius + 12.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Butt
        )

        drawCircle(color = onSurface, radius = 6.dp.toPx(), center = center)
        drawCircle(color = surfaceColor, radius = 2.5.dp.toPx(), center = center)
    }
}
