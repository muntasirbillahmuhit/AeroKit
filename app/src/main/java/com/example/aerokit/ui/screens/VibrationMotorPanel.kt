package com.example.aerokit.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class VibrationPatternPreset(
    val id: String,
    val name: String,
    val description: String,
    val timings: LongArray,
    val amplitudes: IntArray
)

data class VibratorCapabilities(
    val hasVibrator: Boolean,
    val actuatorCount: Int,
    val hasAmplitudeControl: Boolean,
    val supportedPrimitives: List<Pair<String, Boolean>>
)

enum class MotorPulsePreset(val label: String, val durationMs: Long) {
    SHORT("Short", 60L),
    MEDIUM("Medium", 220L),
    LONG("Long", 600L)
}

val DIAGNOSTIC_PATTERNS: List<VibrationPatternPreset> = listOf(
    VibrationPatternPreset(
        id = "heartbeat",
        name = "Heartbeat",
        description = "Double-pulse lub-dub motor cadence",
        timings = longArrayOf(0, 75, 95, 130, 420),
        amplitudes = intArrayOf(0, 210, 0, 255, 0)
    ),
    VibrationPatternPreset(
        id = "sos_morse",
        name = "SOS Morse",
        description = "··· --- ··· distress cadence",
        timings = longArrayOf(0, 100, 90, 100, 90, 100, 240, 280, 90, 280, 90, 280, 240, 100, 90, 100, 90, 100),
        amplitudes = intArrayOf(0, 220, 0, 220, 0, 220, 0, 255, 0, 255, 0, 255, 0, 220, 0, 220, 0, 220)
    ),
    VibrationPatternPreset(
        id = "ramp_up",
        name = "Intensity Ramp",
        description = "Stepwise 25% → 50% → 75% → 100% torque test",
        timings = longArrayOf(0, 120, 40, 120, 40, 120, 40, 160),
        amplitudes = intArrayOf(0, 64, 0, 128, 0, 192, 0, 255)
    ),
    VibrationPatternPreset(
        id = "double_click",
        name = "Double Click",
        description = "Crisp UI confirmation double-tap",
        timings = longArrayOf(0, 35, 65, 45),
        amplitudes = intArrayOf(0, 200, 0, 255)
    ),
    VibrationPatternPreset(
        id = "alarm_buzz",
        name = "Alarm Buzz",
        description = "High-power sustained pulse series",
        timings = longArrayOf(0, 260, 140, 260, 140, 260),
        amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
    )
)

fun buildCustomSequenceWaveform(
    steps: List<Boolean>,
    stepDurationMs: Long,
    amplitude: Int
): Pair<LongArray, IntArray> {
    if (steps.isEmpty()) return longArrayOf(0L) to intArrayOf(0)
    val safeDur = stepDurationMs.coerceIn(20L, 1000L)
    val safeAmp = amplitude.coerceIn(1, 255)

    val timings = LongArray(steps.size + 1)
    val amplitudes = IntArray(steps.size + 1)
    timings[0] = 0L
    amplitudes[0] = 0
    steps.forEachIndexed { idx, active ->
        timings[idx + 1] = safeDur
        amplitudes[idx + 1] = if (active) safeAmp else 0
    }
    return timings to amplitudes
}

fun formatWaveformSummary(timings: LongArray): String {
    val total = timings.sum()
    return "$total ms · ${timings.size} segments"
}

@Suppress("DEPRECATION")
fun resolveVibrator(context: Context): Pair<Vibrator?, Int> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        val count = manager?.vibratorIds?.size ?: 0
        manager?.defaultVibrator to count
    } else {
        val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        val count = if (vib?.hasVibrator() == true) 1 else 0
        vib to count
    }
}

fun inspectVibratorCapabilities(vibrator: Vibrator?, actuatorCount: Int): VibratorCapabilities {
    if (vibrator == null || !vibrator.hasVibrator()) {
        return VibratorCapabilities(
            hasVibrator = false,
            actuatorCount = 0,
            hasAmplitudeControl = false,
            supportedPrimitives = emptyList()
        )
    }

    val hasAmplitude = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()

    val primitives = mutableListOf<Pair<String, Boolean>>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val rChecks = listOf(
            "Click" to VibrationEffect.Composition.PRIMITIVE_CLICK,
            "Tick" to VibrationEffect.Composition.PRIMITIVE_TICK,
            "Quick Rise" to VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
            "Quick Fall" to VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
        )
        rChecks.forEach { (label, id) ->
            val ok = try {
                vibrator.areAllPrimitivesSupported(id)
            } catch (_: Exception) {
                false
            }
            primitives.add(label to ok)
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val sChecks = listOf(
            "Thud" to VibrationEffect.Composition.PRIMITIVE_THUD,
            "Spin" to VibrationEffect.Composition.PRIMITIVE_SPIN,
            "Low Tick" to VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        )
        sChecks.forEach { (label, id) ->
            val ok = try {
                vibrator.areAllPrimitivesSupported(id)
            } catch (_: Exception) {
                false
            }
            primitives.add(label to ok)
        }
    }

    return VibratorCapabilities(
        hasVibrator = true,
        actuatorCount = actuatorCount.coerceAtLeast(1),
        hasAmplitudeControl = hasAmplitude,
        supportedPrimitives = primitives
    )
}

@Suppress("DEPRECATION")
@Composable
fun MotorTesterContent() {
    val context = LocalContext.current
    val view = LocalView.current
    val composeHaptics = LocalHapticFeedback.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current

    val (vibrator, actuatorCount) = remember(context) { resolveVibrator(context) }
    val capabilities = remember(vibrator, actuatorCount) {
        inspectVibratorCapabilities(vibrator, actuatorCount)
    }

    var selectedPresetId by rememberSaveable { mutableStateOf(DIAGNOSTIC_PATTERNS.first().id) }
    var pulseAmplitude by rememberSaveable { mutableFloatStateOf(210f) }
    var loopPattern by rememberSaveable { mutableStateOf(false) }
    var activeStatusLabel by remember { mutableStateOf("Motor Idle") }
    var isMotorActive by remember { mutableStateOf(false) }
    var showSystemHaptics by rememberSaveable { mutableStateOf(false) }

    var activeTimings by remember { mutableStateOf(DIAGNOSTIC_PATTERNS.first().timings) }
    var activeAmplitudes by remember { mutableStateOf(DIAGNOSTIC_PATTERNS.first().amplitudes) }

    var customSteps by remember {
        mutableStateOf(listOf(true, false, true, false, true, true, false, false))
    }
    var stepDurationMs by rememberSaveable { mutableFloatStateOf(80f) }

    LaunchedEffect(isMotorActive, loopPattern, activeTimings) {
        if (isMotorActive && !loopPattern) {
            val duration = activeTimings.sum().coerceAtLeast(80L)
            delay(duration + 50L)
            isMotorActive = false
            activeStatusLabel = "Completed"
        }
    }

    DisposableEffect(vibrator) {
        onDispose {
            try {
                vibrator?.cancel()
            } catch (_: Exception) {}
        }
    }

    fun stopMotor() {
        try {
            vibrator?.cancel()
        } catch (_: Exception) {}
        isMotorActive = false
        activeStatusLabel = "Stopped"
    }

    fun triggerOneShot(label: String, durationMs: Long, amplitude: Int) {
        if (vibrator == null || !capabilities.hasVibrator) return
        try {
            vibrator.cancel()
            val safeDuration = durationMs.coerceAtLeast(10L)
            val resolvedAmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && capabilities.hasAmplitudeControl) {
                amplitude.coerceIn(1, 255)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                VibrationEffect.DEFAULT_AMPLITUDE
            } else {
                amplitude.coerceIn(1, 255)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(safeDuration, resolvedAmp))
            } else {
                vibrator.vibrate(safeDuration)
            }
            activeTimings = longArrayOf(0L, safeDuration)
            activeAmplitudes = intArrayOf(0, amplitude.coerceIn(1, 255))
            isMotorActive = true
            activeStatusLabel = "$label (${safeDuration} ms)"
        } catch (_: Exception) {}
    }

    fun triggerWaveform(name: String, timings: LongArray, amplitudes: IntArray, repeat: Boolean) {
        if (vibrator == null || !capabilities.hasVibrator) return
        try {
            vibrator.cancel()
            val repeatIndex = if (repeat) 0 else -1
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (capabilities.hasAmplitudeControl) {
                    VibrationEffect.createWaveform(timings, amplitudes, repeatIndex)
                } else {
                    VibrationEffect.createWaveform(timings, repeatIndex)
                }
                vibrator.vibrate(effect)
            } else {
                vibrator.vibrate(timings, repeatIndex)
            }
            activeTimings = timings
            activeAmplitudes = amplitudes
            isMotorActive = true
            activeStatusLabel = if (repeat) "$name (Loop)" else name
        } catch (_: Exception) {}
    }

    fun triggerHardwarePrimitive(label: String) {
        if (vibrator == null || !capabilities.hasVibrator || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val primitiveId = when (label) {
            "Click" -> VibrationEffect.Composition.PRIMITIVE_CLICK
            "Tick" -> VibrationEffect.Composition.PRIMITIVE_TICK
            "Quick Rise" -> VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
            "Quick Fall" -> VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
            "Thud" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) VibrationEffect.Composition.PRIMITIVE_THUD else return
            "Spin" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) VibrationEffect.Composition.PRIMITIVE_SPIN else return
            "Low Tick" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else return
            else -> return
        }
        try {
            val comp = VibrationEffect.startComposition().addPrimitive(primitiveId, 1.0f).compose()
            vibrator.vibrate(comp)
            activeTimings = longArrayOf(0L, 45L)
            activeAmplitudes = intArrayOf(0, 220)
            isMotorActive = true
            activeStatusLabel = "Primitive: $label"
        } catch (_: Exception) {}
    }

    val statusColor by animateColorAsState(
        targetValue = if (isMotorActive) palette.accent else palette.textPrimary,
        label = "motor_status_color"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Motor Diagnostics & Timeline Card
        AeroCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BUILT-IN VIBRATION MOTOR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = statusColor
                        )
                        Text(
                            text = "Actuator output test · independent of accelerometer",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = if (capabilities.hasVibrator) activeStatusLabel else "No Motor",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (!capabilities.hasVibrator) {
                    Text(
                        text = "No hardware vibration motor is available on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accent
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Actuators: ${capabilities.actuatorCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                        Text(
                            text = if (capabilities.hasAmplitudeControl) "Amplitude: 1–255" else "Amplitude: Fixed On/Off",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                    }

                    MotorPatternTimelineCanvas(
                        timings = activeTimings,
                        amplitudes = activeAmplitudes,
                        isPlaying = isMotorActive,
                        loopPattern = loopPattern,
                        accentColor = if (isMotorActive) palette.accent else Color.White
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = {
                                triggerWaveform(
                                    name = "Sustained Test",
                                    timings = activeTimings,
                                    amplitudes = activeAmplitudes,
                                    repeat = true
                                )
                            },
                            useAccent = isMotorActive,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("haptic_start_button")
                        ) {
                            Text("Start Vibration")
                        }
                        AeroSecondaryButton(
                            onClick = { stopMotor() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("haptic_stop_button")
                        ) {
                            Text("Stop", color = palette.accent)
                        }
                    }
                }
            }
        }

        if (capabilities.hasVibrator) {
            // 2. Quick Pulse Controls (Short / Medium / Long)
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "PULSE TEST",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotorPulsePreset.entries.forEach { preset ->
                            AeroSecondaryButton(
                                onClick = {
                                    triggerOneShot(
                                        label = "${preset.label} Pulse",
                                        durationMs = preset.durationMs,
                                        amplitude = pulseAmplitude.roundToInt()
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("motor_pulse_${preset.name.lowercase()}")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "${preset.durationMs} ms",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (capabilities.hasAmplitudeControl) "Output Amplitude" else "Output Amplitude (Fixed by hardware)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${pulseAmplitude.roundToInt()} / 255",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                    }
                    AeroSlider(
                        value = pulseAmplitude,
                        onValueChange = { pulseAmplitude = it },
                        valueRange = 1f..255f,
                        enabled = capabilities.hasAmplitudeControl,
                        useAccent = true,
                        enableHaptics = false,
                        modifier = Modifier.testTag("haptic_amplitude_slider")
                    )
                }
            }

            // 3. Pattern Presets + Custom 8-Step Pattern
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PATTERNS & CUSTOM SEQUENCE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Loop", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = loopPattern,
                                onCheckedChange = { loopPattern = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent,
                                    uncheckedThumbColor = palette.textSecondary,
                                    uncheckedTrackColor = palette.surfaceSecondary,
                                    uncheckedBorderColor = palette.divider
                                ),
                                modifier = Modifier.testTag("motor_loop_switch")
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DIAGNOSTIC_PATTERNS, key = { it.id }) { preset ->
                            AeroChip(
                                label = preset.name,
                                selected = selectedPresetId == preset.id,
                                enableHaptics = false,
                                onClick = {
                                    selectedPresetId = preset.id
                                    triggerWaveform(preset.name, preset.timings, preset.amplitudes, loopPattern)
                                },
                                modifier = Modifier.testTag("haptic_preset_${preset.id}")
                            )
                        }
                    }

                    AeroDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Custom 8-Step Pattern",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${stepDurationMs.roundToInt()} ms/step",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customSteps.forEachIndexed { index, active ->
                            val stepBg = if (active) palette.textPrimary else palette.surfaceSecondary
                            val stepText = if (active) {
                                if (darkTheme) Color(0xFF101010) else Color.White
                            } else {
                                palette.textSecondary
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(stepBg)
                                    .border(
                                        1.dp,
                                        if (active) palette.textPrimary else palette.divider,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        val updated = customSteps.toMutableList().also { it[index] = !active }
                                        customSteps = updated
                                        val (t, a) = buildCustomSequenceWaveform(
                                            steps = updated,
                                            stepDurationMs = stepDurationMs.toLong(),
                                            amplitude = pulseAmplitude.roundToInt()
                                        )
                                        activeTimings = t
                                        activeAmplitudes = a
                                    }
                                    .testTag("haptic_step_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = stepText
                                )
                            }
                        }
                    }

                    AeroSlider(
                        value = stepDurationMs,
                        onValueChange = {
                            val snapped = (it / 10f).roundToInt() * 10f
                            stepDurationMs = snapped
                            val (t, a) = buildCustomSequenceWaveform(
                                steps = customSteps,
                                stepDurationMs = snapped.toLong(),
                                amplitude = pulseAmplitude.roundToInt()
                            )
                            activeTimings = t
                            activeAmplitudes = a
                        },
                        valueRange = 40f..250f,
                        enableHaptics = false
                    )

                    AeroPrimaryButton(
                        onClick = {
                            val (timings, amps) = buildCustomSequenceWaveform(
                                steps = customSteps,
                                stepDurationMs = stepDurationMs.toLong(),
                                amplitude = pulseAmplitude.roundToInt()
                            )
                            triggerWaveform("Custom Pattern", timings, amps, loopPattern)
                        },
                        enabled = customSteps.any { it },
                        enableHaptics = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("haptic_play_custom_button")
                    ) {
                        Text("Play Custom Pattern")
                    }
                }
            }
        }

        // 4. Collapsible System Haptics & Hardware Primitives
        AeroCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showSystemHaptics = !showSystemHaptics }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "System Haptics & Primitives",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Icon(
                        imageVector = AeroVectors.ChevronRight,
                        contentDescription = if (showSystemHaptics) "Collapse" else "Expand",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (showSystemHaptics) 90f else 0f)
                    )
                }

                AnimatedVisibility(visible = showSystemHaptics) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AeroChip(
                                label = "Long Press",
                                selected = false,
                                onClick = {
                                    composeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    activeStatusLabel = "System: LongPress"
                                },
                                modifier = Modifier.weight(1f)
                            )
                            AeroChip(
                                label = "Clock Tick",
                                selected = false,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    activeStatusLabel = "System: ClockTick"
                                },
                                modifier = Modifier.weight(1f)
                            )
                            AeroChip(
                                label = "Key Tap",
                                selected = false,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    activeStatusLabel = "System: KeyTap"
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (capabilities.supportedPrimitives.isNotEmpty()) {
                            AeroDivider()
                            for (row in capabilities.supportedPrimitives.chunked(2)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    row.forEach { (name, supported) ->
                                        AeroSecondaryButton(
                                            onClick = { triggerHardwarePrimitive(name) },
                                            enabled = supported,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (supported) "$name ✓" else "$name (N/A)")
                                        }
                                    }
                                    if (row.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
