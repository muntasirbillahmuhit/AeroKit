package com.example.ui.tools

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun ProximityTesterTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("proximity_tester")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = AeroTheme.colors

    val sensorManager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val sensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) }

    var distanceCm by remember { mutableStateOf<Float?>(null) }
    var eventCount by remember { mutableIntStateOf(0) }
    var nearTransitions by remember { mutableIntStateOf(0) }
    var wasNear by remember { mutableStateOf<Boolean?>(null) }

    DisposableEffect(sensorManager, sensor) {
        if (sensorManager == null || sensor == null) return@DisposableEffect onDispose {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val value = event.values.firstOrNull() ?: return
                distanceCm = value
                eventCount++
                val isNear = value < sensor.maximumRange
                if (wasNear != isNear) {
                    if (isNear) nearTransitions++
                    wasNear = isNear
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        if (sensor == null) {
            AeroEmptyState(
                icon = Icons.Outlined.Radar,
                title = "Proximity sensor unavailable",
                message = "This device does not expose a hardware TYPE_PROXIMITY sensor.",
            )
        } else {
            val isNear = distanceCm != null && distanceCm!! < sensor.maximumRange
            AeroCard {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(60.dp))
                            .background(if (isNear) c.accent.copy(alpha = 0.16f) else c.surface2)
                            .border(2.dp, if (isNear) c.accent else c.divider, RoundedCornerShape(60.dp)),
                    ) {
                        Text(
                            text = when {
                                distanceCm == null -> "WAIT"
                                isNear -> "NEAR"
                                else -> "FAR"
                            },
                            color = if (isNear) c.accent else c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            modifier = Modifier.testTag("proximity_state_label"),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = distanceCm?.let { "%.2f cm".format(it) } ?: "Waiting for sensor event…",
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Move your hand near the top bezel sensor to test near/far transitions.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.5.sp,
                    )
                }
            }

            AeroCard {
                AeroSectionHeader(title = "Sensor Specifications")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Max Range", "%.1f cm".format(sensor.maximumRange), modifier = Modifier.weight(1f))
                    ImageMetricTile("Resolution", "%.2f cm".format(sensor.resolution), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Events", "$eventCount", modifier = Modifier.weight(1f))
                    ImageMetricTile("Near Triggers", "$nearTransitions", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Hardware", "${sensor.vendor} · ${sensor.name}", modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun CompassCalibratorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("compass_calibrator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = AeroTheme.colors

    val sensorManager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val magSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) }
    val accelSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }

    var headingDeg by remember { mutableStateOf<Float?>(null) }
    var fieldStrengthUt by remember { mutableStateOf<Float?>(null) }
    var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_NO_CONTACT) }

    DisposableEffect(sensorManager, magSensor, accelSensor) {
        if (sensorManager == null || magSensor == null) return@DisposableEffect onDispose {}
        val gravity = FloatArray(3)
        val geomag = FloatArray(3)
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasAccel = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomag, 0, 3)
                        hasMag = true
                        fieldStrengthUt = sqrt(
                            geomag[0] * geomag[0] + geomag[1] * geomag[1] + geomag[2] * geomag[2],
                        )
                    }
                }
                if (hasAccel && hasMag && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomag)) {
                    SensorManager.getOrientation(rotMatrix, orientation)
                    val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    headingDeg = deg
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, acc: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    accuracy = acc
                }
            }
        }
        sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        if (accelSensor != null) {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val (accLabel, accHint) = when (accuracy) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "HIGH" to "Magnetometer is well calibrated."
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "MEDIUM" to "Usable heading. Perform a slow figure-8 wave for best accuracy."
        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "LOW" to "Interference detected. Move away from magnets or metal and wave in a figure-8."
        else -> "UNRELIABLE" to "Sensor needs calibration or lacks magnetic lock. Rotate device along all 3 axes."
    }

    val cardinal = headingDeg?.let { h ->
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        dirs[((h + 22.5f) / 45f).toInt() % 8]
    } ?: "—"

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        if (magSensor == null) {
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
                            val rad = Math.toRadians(((headingDeg ?: 0f) - 90f).toDouble())
                            val tip = Offset(
                                center.x + (r - 12.dp.toPx()) * cos(rad).toFloat(),
                                center.y + (r - 12.dp.toPx()) * sin(rad).toFloat(),
                            )
                            drawLine(color = c.accent, start = center, end = tip, strokeWidth = 4.dp.toPx())
                            drawCircle(color = c.ink, radius = 6.dp.toPx(), center = center)
                        }
                        Text(
                            text = cardinal,
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            modifier = Modifier.padding(top = 62.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ImageMetricTile("Heading", headingDeg?.let { "%.1f°".format(it) } ?: "—", modifier = Modifier.weight(1f))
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
