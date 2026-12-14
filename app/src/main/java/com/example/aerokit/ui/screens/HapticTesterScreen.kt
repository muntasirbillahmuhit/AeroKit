package com.example.aerokit.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.delay
import java.util.Locale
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
    val resonantFrequencyHz: Float?,
    val qFactor: Float?,
    val supportedPrimitives: List<Pair<String, Boolean>>
)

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
private fun resolveVibrator(context: Context): Pair<Vibrator?, Int> {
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

private fun inspectCapabilities(vibrator: Vibrator?, actuatorCount: Int): VibratorCapabilities {
    if (vibrator == null || !vibrator.hasVibrator()) {
        return VibratorCapabilities(
            hasVibrator = false,
            actuatorCount = 0,
            hasAmplitudeControl = false,
            resonantFrequencyHz = null,
            qFactor = null,
            supportedPrimitives = emptyList()
        )
    }

    val hasAmplitude = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()

    var resonantHz: Float? = null
    var qFactor: Float? = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val freq = vibrator.resonantFrequency
        if (!freq.isNaN() && freq > 0f) resonantHz = freq
        val q = vibrator.qFactor
        if (!q.isNaN() && q > 0f) qFactor = q
    }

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
        resonantFrequencyHz = resonantHz,
        qFactor = qFactor,
        supportedPrimitives = primitives
    )
}

@Suppress("DEPRECATION")
@Composable
fun HapticTesterScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val composeHaptics = LocalHapticFeedback.current

    val (vibrator, actuatorCount) = remember(context) { resolveVibrator(context) }
    val capabilities = remember(vibrator, actuatorCount) { inspectCapabilities(vibrator, actuatorCount) }

    var pulseDurationMs by rememberSaveable { mutableFloatStateOf(160f) }
    var pulseAmplitude by rememberSaveable { mutableFloatStateOf(200f) }
    var loopPattern by rememberSaveable { mutableStateOf(false) }
    var activeStatusLabel by remember { mutableStateOf("Motor Idle") }
    var isMotorActive by remember { mutableStateOf(false) }

    var activeTimings by remember { mutableStateOf(DIAGNOSTIC_PATTERNS.first().timings) }
    var activeAmplitudes by remember { mutableStateOf(DIAGNOSTIC_PATTERNS.first().amplitudes) }

    // 8-step custom sequencer
    var customSteps by remember {
        mutableStateOf(listOf(true, false, true, false, true, true, false, false))
    }
    var stepDurationMs by rememberSaveable { mutableFloatStateOf(80f) }

    LaunchedEffect(isMotorActive, loopPattern, activeTimings) {
        if (isMotorActive && !loopPattern) {
            val duration = activeTimings.sum().coerceAtLeast(100L)
            delay(duration + 60L)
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

    fun triggerOneShot(durationMs: Long, amplitude: Int) {
        if (vibrator == null || !capabilities.hasVibrator) return
        try {
            vibrator.cancel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val resolvedAmp = if (capabilities.hasAmplitudeControl) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs.coerceAtLeast(10L), resolvedAmp))
            } else {
                vibrator.vibrate(durationMs.coerceAtLeast(10L))
            }
            activeTimings = longArrayOf(0L, durationMs)
            activeAmplitudes = intArrayOf(0, amplitude.coerceIn(1, 255))
            isMotorActive = true
            activeStatusLabel = "One-Shot ${durationMs} ms"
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
            activeStatusLabel = if (repeat) "$name (Looping)" else name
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
        targetValue = if (isMotorActive) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
        label = "motor_status_color"
    )

    ToolScreenScaffold(
        title = "Haptic & Vibration Tester",
        subtitle = "Vibration motor & waveform diagnostics",
        tool = AeroTool.HAPTIC_TESTER,
        onBackClick = onBackClick
    ) {
        // Hardware Capability Summary Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                tintColor = statusColor,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MOTOR DIAGNOSTICS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (capabilities.hasVibrator) activeStatusLabel else "No Motor",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (!capabilities.hasVibrator) {
                        Text(
                            text = "No hardware vibration motor was reported by this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        CapabilityRow("Hardware Motor", "Detected (${capabilities.actuatorCount} actuator)")
                        CapabilityRow(
                            "Amplitude Control",
                            if (capabilities.hasAmplitudeControl) "Supported (1–255)" else "Fixed / On-Off only"
                        )
                        capabilities.resonantFrequencyHz?.let { hz ->
                            CapabilityRow("Resonant Frequency", String.format(Locale.US, "%.1f Hz", hz))
                        }
                        capabilities.qFactor?.let { q ->
                            CapabilityRow("Q-Factor", String.format(Locale.US, "%.2f", q))
                        }

                        WaveformEnvelopeCanvas(
                            timings = activeTimings,
                            amplitudes = activeAmplitudes,
                            accentColor = statusColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                        )
                    }
                }
            }
        }

        if (capabilities.hasVibrator) {
            // One-Shot Impulse Tester
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "ONE-SHOT PULSE TESTER",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Pulse Duration", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${pulseDurationMs.roundToInt()} ms",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Slider(
                            value = pulseDurationMs,
                            onValueChange = { pulseDurationMs = (it / 10f).roundToInt() * 10f },
                            valueRange = 20f..1000f,
                            modifier = Modifier.testTag("haptic_duration_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (capabilities.hasAmplitudeControl) "Amplitude" else "Amplitude (Fixed by hardware)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (capabilities.hasAmplitudeControl) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                "${pulseAmplitude.roundToInt()} / 255",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Slider(
                            value = pulseAmplitude,
                            onValueChange = { pulseAmplitude = it },
                            valueRange = 1f..255f,
                            enabled = capabilities.hasAmplitudeControl,
                            modifier = Modifier.testTag("haptic_amplitude_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    triggerOneShot(pulseDurationMs.toLong(), pulseAmplitude.roundToInt())
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("haptic_pulse_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Trigger Pulse")
                            }
                            OutlinedButton(
                                onClick = { stopMotor() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("haptic_stop_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Stop Motor")
                            }
                        }
                    }
                }
            }

            // Diagnostic Pattern Presets
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "DIAGNOSTIC PATTERNS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Loop", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(
                                    checked = loopPattern,
                                    onCheckedChange = { loopPattern = it }
                                )
                            }
                        }

                        DIAGNOSTIC_PATTERNS.forEach { preset ->
                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("haptic_preset_${preset.id}"),
                                cornerRadius = 16.dp,
                                onClick = {
                                    triggerWaveform(preset.name, preset.timings, preset.amplitudes, loopPattern)
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${preset.description} · ${formatWaveformSummary(preset.timings)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Play",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Custom 8-Step Pattern Sequencer
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CUSTOM 8-STEP SEQUENCER",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${stepDurationMs.roundToInt()} ms/step",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            customSteps.forEachIndexed { index, active ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            customSteps = customSteps.toMutableList().also { it[index] = !active }
                                        }
                                        .testTag("haptic_step_$index"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (active) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Slider(
                            value = stepDurationMs,
                            onValueChange = { stepDurationMs = (it / 10f).roundToInt() * 10f },
                            valueRange = 40f..250f
                        )

                        Button(
                            onClick = {
                                val (timings, amps) = buildCustomSequenceWaveform(
                                    steps = customSteps,
                                    stepDurationMs = stepDurationMs.toLong(),
                                    amplitude = pulseAmplitude.roundToInt()
                                )
                                triggerWaveform("Custom Sequence", timings, amps, loopPattern)
                            },
                            enabled = customSteps.any { it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("haptic_play_custom_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Play Custom Sequence")
                        }
                    }
                }
            }
        }

        // System Haptic Feedback & Hardware Primitives
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "SYSTEM HAPTICS & PRIMITIVES",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassChip(
                            label = "Long Press",
                            selected = false,
                            onClick = {
                                composeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                activeStatusLabel = "System: LongPress"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassChip(
                            label = "Clock Tick",
                            selected = false,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                activeStatusLabel = "System: ClockTick"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassChip(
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        Text(
                            text = "Hardware Haptic Primitives",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        for (row in capabilities.supportedPrimitives.chunked(2)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { (name, supported) ->
                                    OutlinedButton(
                                        onClick = { triggerHardwarePrimitive(name) },
                                        enabled = supported,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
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

@Composable
private fun CapabilityRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WaveformEnvelopeCanvas(
    timings: LongArray,
    amplitudes: IntArray,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    Canvas(modifier = modifier) {
        val total = timings.sum().coerceAtLeast(1L).toFloat()
        val w = size.width
        val h = size.height
        var cursorX = 0f

        drawLine(trackColor, Offset(0f, h - 2f), Offset(w, h - 2f), strokeWidth = 2f)

        timings.forEachIndexed { index, duration ->
            val segW = ((duration / total) * w).coerceAtLeast(2f)
            val amp = amplitudes.getOrElse(index) { if (index % 2 == 1) 200 else 0 }
            val frac = (amp / 255f).coerceIn(0f, 1f)
            if (frac > 0f) {
                val barH = (h - 8f) * frac
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.85f),
                    topLeft = Offset(cursorX, h - 4f - barH),
                    size = Size((segW - 2f).coerceAtLeast(2f), barH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            cursorX += segW
        }
    }
}
