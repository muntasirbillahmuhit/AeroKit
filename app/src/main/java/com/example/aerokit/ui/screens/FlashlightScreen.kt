package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class FlashlightMode(val label: String) {
    STEADY("Steady"),
    STROBE("Strobe"),
    SOS("SOS")
}

enum class SosSpeed(val label: String, val unitMs: Long) {
    SLOW("Slow", 260L),
    STANDARD("Standard", 180L),
    FAST("Fast", 120L)
}

data class SignalStep(
    val isOn: Boolean,
    val durationMs: Long,
    val label: String,
    val letterIndex: Int // 0 = S, 1 = O, 2 = S, -1 = pause
)

const val STROBE_MIN_HZ = 1f
const val STROBE_MAX_HZ = 12f
private val STROBE_PRESETS_HZ = listOf(2f, 5f, 8f, 10f)

/**
 * Computes the half-period (ON or OFF duration in ms) for a symmetric strobe at [frequencyHz].
 */
fun strobeHalfPeriodMs(frequencyHz: Float): Long {
    val safeHz = if (frequencyHz.isFinite()) frequencyHz.coerceIn(STROBE_MIN_HZ, STROBE_MAX_HZ) else 5f
    return (500f / safeHz).roundToInt().toLong().coerceAtLeast(40L)
}

/**
 * Builds the international Morse SOS sequence (··· --- ···) using standard 1:3:7 timing ratios.
 */
fun buildSosSequence(unitMs: Long = 180L): List<SignalStep> {
    val unit = unitMs.coerceIn(60L, 600L)
    val dot = unit
    val dash = unit * 3L
    val symbolGap = unit
    val letterGap = unit * 3L
    val wordGap = unit * 7L

    val steps = mutableListOf<SignalStep>()
    // S: · · ·
    repeat(3) { i ->
        steps.add(SignalStep(isOn = true, durationMs = dot, label = "·", letterIndex = 0))
        if (i < 2) steps.add(SignalStep(isOn = false, durationMs = symbolGap, label = " ", letterIndex = 0))
    }
    steps.add(SignalStep(isOn = false, durationMs = letterGap, label = " ", letterIndex = -1))
    // O: - - -
    repeat(3) { i ->
        steps.add(SignalStep(isOn = true, durationMs = dash, label = "−", letterIndex = 1))
        if (i < 2) steps.add(SignalStep(isOn = false, durationMs = symbolGap, label = " ", letterIndex = 1))
    }
    steps.add(SignalStep(isOn = false, durationMs = letterGap, label = " ", letterIndex = -1))
    // S: · · ·
    repeat(3) { i ->
        steps.add(SignalStep(isOn = true, durationMs = dot, label = "·", letterIndex = 2))
        if (i < 2) steps.add(SignalStep(isOn = false, durationMs = symbolGap, label = " ", letterIndex = 2))
    }
    steps.add(SignalStep(isOn = false, durationMs = wordGap, label = "PAUSE", letterIndex = -1))
    return steps
}

private data class TorchHardwareInfo(
    val cameraId: String?,
    val maxStrengthLevel: Int,
    val defaultStrengthLevel: Int
)

private fun findTorchHardware(cameraManager: CameraManager?): TorchHardwareInfo {
    if (cameraManager == null) return TorchHardwareInfo(null, 1, 1)
    return try {
        val ids = cameraManager.cameraIdList
        var fallback: TorchHardwareInfo? = null
        for (id in ids) {
            val chars = cameraManager.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (!hasFlash) continue

            val (maxLevel, defaultLevel) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val max = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                val def = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1
                max.coerceAtLeast(1) to def.coerceIn(1, max.coerceAtLeast(1))
            } else {
                1 to 1
            }
            val info = TorchHardwareInfo(id, maxLevel, defaultLevel)
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                return info
            }
            if (fallback == null) {
                fallback = info
            }
        }
        fallback ?: TorchHardwareInfo(null, 1, 1)
    } catch (_: Exception) {
        TorchHardwareInfo(null, 1, 1)
    }
}

private fun applyTorchState(
    cameraManager: CameraManager?,
    hardware: TorchHardwareInfo,
    enabled: Boolean,
    strengthLevel: Int
): String? {
    val id = hardware.cameraId ?: return "Camera flash is unavailable on this device."
    if (cameraManager == null) return "Camera service is unavailable."
    return try {
        if (enabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            hardware.maxStrengthLevel > 1
        ) {
            val clamped = strengthLevel.coerceIn(1, hardware.maxStrengthLevel)
            cameraManager.turnOnTorchWithStrengthLevel(id, clamped)
        } else {
            cameraManager.setTorchMode(id, enabled)
        }
        null
    } catch (_: CameraAccessException) {
        "Camera flash is currently in use by another app or unavailable."
    } catch (_: SecurityException) {
        "Flashlight control denied by system policy."
    } catch (_: IllegalArgumentException) {
        "Flashlight hardware does not support this torch setting."
    }
}

@Composable
fun FlashlightScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette

    val cameraManager = remember(context) {
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val hardware = remember(cameraManager) { findTorchHardware(cameraManager) }
    val flashAvailable = hardware.cameraId != null

    var mode by rememberSaveable { mutableStateOf(FlashlightMode.STEADY) }
    var isPowerOn by rememberSaveable { mutableStateOf(false) }
    var strobeHz by rememberSaveable { mutableFloatStateOf(5f) }
    var sosSpeed by rememberSaveable { mutableStateOf(SosSpeed.STANDARD) }
    var strengthLevel by rememberSaveable { mutableIntStateOf(hardware.defaultStrengthLevel) }

    var physicalTorchOn by remember { mutableStateOf(false) }
    var torchUnavailableWarning by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var activeSosLetterIndex by remember { mutableIntStateOf(-1) }
    var activeSosStepSymbol by remember { mutableStateOf("") }
    var lastSteadyOnAtMs by remember { mutableLongStateOf(0L) }

    val latestStrength by rememberUpdatedState(strengthLevel)
    val latestMode by rememberUpdatedState(mode)
    val latestPowerOn by rememberUpdatedState(isPowerOn)
    val latestSteadyOnAtMs by rememberUpdatedState(lastSteadyOnAtMs)

    // Listen for system torch availability / external takeover and guarantee torch OFF on exit
    DisposableEffect(cameraManager, hardware.cameraId) {
        val targetId = hardware.cameraId
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == targetId) {
                    physicalTorchOn = enabled
                    torchUnavailableWarning = null
                    // If an external app/system turned off steady mode, sync power button
                    // (ignore stale OFF events from a just-stopped Strobe/SOS pulse)
                    val elapsedSinceSteadyOn = System.currentTimeMillis() - latestSteadyOnAtMs
                    if (!enabled && latestMode == FlashlightMode.STEADY && latestPowerOn && elapsedSinceSteadyOn > 600L) {
                        isPowerOn = false
                    }
                }
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == targetId) {
                    physicalTorchOn = false
                    torchUnavailableWarning = "Flash is temporarily unavailable (camera in use)."
                    if (latestPowerOn) {
                        isPowerOn = false
                    }
                }
            }
        }
        val handler = Handler(Looper.getMainLooper())
        if (cameraManager != null && targetId != null) {
            runCatching { cameraManager.registerTorchCallback(callback, handler) }
        }
        onDispose {
            if (cameraManager != null && targetId != null) {
                runCatching { cameraManager.unregisterTorchCallback(callback) }
                applyTorchState(cameraManager, hardware, enabled = false, strengthLevel = latestStrength)
            }
            physicalTorchOn = false
        }
    }

    // Drive Steady / Strobe / SOS output cleanly and deterministically
    LaunchedEffect(isPowerOn, mode, strobeHz, sosSpeed, strengthLevel, flashAvailable) {
        if (!flashAvailable) return@LaunchedEffect

        if (!isPowerOn) {
            activeSosLetterIndex = -1
            activeSosStepSymbol = ""
            statusError = applyTorchState(cameraManager, hardware, enabled = false, strengthLevel = strengthLevel)
            physicalTorchOn = false
            return@LaunchedEffect
        }

        when (mode) {
            FlashlightMode.STEADY -> {
                activeSosLetterIndex = -1
                activeSosStepSymbol = ""
                lastSteadyOnAtMs = System.currentTimeMillis()
                val err = applyTorchState(cameraManager, hardware, enabled = true, strengthLevel = strengthLevel)
                statusError = err
                if (err != null) {
                    isPowerOn = false
                } else {
                    physicalTorchOn = true
                }
            }

            FlashlightMode.STROBE -> {
                activeSosLetterIndex = -1
                activeSosStepSymbol = ""
                val halfPeriod = strobeHalfPeriodMs(strobeHz)
                var on = true
                try {
                    while (true) {
                        val err = applyTorchState(cameraManager, hardware, enabled = on, strengthLevel = strengthLevel)
                        if (err != null) {
                            statusError = err
                            isPowerOn = false
                            break
                        }
                        physicalTorchOn = on
                        delay(halfPeriod)
                        on = !on
                    }
                } catch (e: CancellationException) {
                    throw e
                }
            }

            FlashlightMode.SOS -> {
                val sequence = buildSosSequence(sosSpeed.unitMs)
                try {
                    while (true) {
                        for (step in sequence) {
                            activeSosLetterIndex = step.letterIndex
                            activeSosStepSymbol = step.label
                            val err = applyTorchState(
                                cameraManager,
                                hardware,
                                enabled = step.isOn,
                                strengthLevel = strengthLevel
                            )
                            if (err != null) {
                                statusError = err
                                isPowerOn = false
                                return@LaunchedEffect
                            }
                            physicalTorchOn = step.isOn
                            delay(step.durationMs)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                }
            }
        }
    }

    val statusBadge = when {
        !flashAvailable -> "UNAVAILABLE"
        !isPowerOn -> "OFF"
        mode == FlashlightMode.STEADY -> "ON · STEADY"
        mode == FlashlightMode.STROBE -> String.format(Locale.US, "STROBE · %.1f HZ", strobeHz)
        else -> "SOS · ACTIVE"
    }

    ToolScreenScaffold(
        title = "Flashlight",
        subtitle = "Camera LED torch, strobe & SOS beacon",
        tool = AeroTool.FLASHLIGHT,
        toolId = "flashlight",
        onBackClick = onBackClick
    ) {
        if (!flashAvailable) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Camera Flash Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = "This device does not expose a camera LED flash unit via Android CameraManager.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
            return@ToolScreenScaffold
        }

        // Mode Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlashlightMode.entries.forEach { entry ->
                    AeroChip(
                        label = entry.label,
                        selected = mode == entry,
                        onClick = {
                            AeroHaptics.click(context)
                            mode = entry
                            statusError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("flashlight_mode_${entry.name.lowercase(Locale.US)}")
                    )
                }
            }
        }

        // Hero Torch Dial Card
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                borderColor = if (isPowerOn) palette.accent else palette.divider,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LED TORCH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceSecondary)
                                .border(
                                    1.dp,
                                    if (isPowerOn) palette.accent else palette.divider,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = statusBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isPowerOn) palette.accent else palette.textPrimary
                            )
                        }
                    }

                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(188.dp)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = if (isPowerOn) "Turn off flashlight" else "Turn on flashlight"
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                role = Role.Switch
                            ) {
                                AeroHaptics.click(context)
                                statusError = null
                                isPowerOn = !isPowerOn
                            }
                            .testTag("flashlight_power_button")
                    ) {
                        TorchDialCanvas(
                            isArmed = isPowerOn,
                            isEmitting = physicalTorchOn,
                            modifier = Modifier.size(188.dp)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isPowerOn) "ON" else "OFF",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = AeroDotMatrixFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isPowerOn) palette.accent else palette.textPrimary
                            )
                            Text(
                                text = when {
                                    isPowerOn && mode == FlashlightMode.SOS -> {
                                        if (activeSosStepSymbol.isNotBlank() && activeSosStepSymbol != " ") {
                                            activeSosStepSymbol
                                        } else {
                                            "MORSE SOS"
                                        }
                                    }
                                    isPowerOn && mode == FlashlightMode.STROBE -> {
                                        "${strobeHalfPeriodMs(strobeHz)} ms"
                                    }
                                    isPowerOn -> "TAP TO STOP"
                                    else -> "TAP TO START"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }

                    AeroPrimaryButton(
                        onClick = {
                            AeroHaptics.click(context)
                            statusError = null
                            isPowerOn = !isPowerOn
                        },
                        useAccent = isPowerOn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("flashlight_toggle_cta")
                    ) {
                        Text(
                            if (isPowerOn) {
                                "Turn Off ${mode.label}"
                            } else {
                                "Start ${mode.label}"
                            }
                        )
                    }
                }
            }
        }

        // Error or hardware busy banner
        val notice = statusError ?: torchUnavailableWarning
        if (notice != null) {
            item {
                AeroInfoNoticeCard(text = notice, isError = true)
            }
        }

        // Strobe Controls
        if (mode == FlashlightMode.STROBE) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "STROBE FREQUENCY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f Hz · %d ms", strobeHz, strobeHalfPeriodMs(strobeHz)),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.accent
                            )
                        }

                        AeroSlider(
                            value = strobeHz,
                            onValueChange = { raw ->
                                strobeHz = (raw * 2f).roundToInt() / 2f
                            },
                            valueRange = STROBE_MIN_HZ..STROBE_MAX_HZ,
                            useAccent = true,
                            modifier = Modifier.testTag("flashlight_strobe_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            STROBE_PRESETS_HZ.forEach { preset ->
                                AeroChip(
                                    label = "${preset.toInt()} Hz",
                                    selected = strobeHz == preset,
                                    onClick = { strobeHz = preset },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text(
                            text = "Caution: Rapid strobe flashing may trigger discomfort or seizures in photosensitive individuals.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        // SOS Controls
        if (mode == FlashlightMode.SOS) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "MORSE SOS BEACON",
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
                            SosLetterTile("S", "· · ·", active = isPowerOn && activeSosLetterIndex == 0, modifier = Modifier.weight(1f))
                            SosLetterTile("O", "− − −", active = isPowerOn && activeSosLetterIndex == 1, modifier = Modifier.weight(1f))
                            SosLetterTile("S", "· · ·", active = isPowerOn && activeSosLetterIndex == 2, modifier = Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SosSpeed.entries.forEach { speed ->
                                AeroChip(
                                    label = speed.label,
                                    selected = sosSpeed == speed,
                                    onClick = { sosSpeed = speed },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("flashlight_sos_speed_${speed.name.lowercase(Locale.US)}")
                                )
                            }
                        }

                        Text(
                            text = "Standard 1:3:7 Morse timing (${sosSpeed.unitMs} ms dot, ${sosSpeed.unitMs * 3L} ms dash, ${sosSpeed.unitMs * 7L} ms pause).",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        // Brightness control when supported (Android 13+ with multi-level LED)
        if (hardware.maxStrengthLevel > 1) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TORCH BRIGHTNESS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = "LEVEL $strengthLevel / ${hardware.maxStrengthLevel}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary
                            )
                        }
                        AeroSlider(
                            value = strengthLevel.toFloat(),
                            onValueChange = { raw ->
                                strengthLevel = raw.roundToInt().coerceIn(1, hardware.maxStrengthLevel)
                            },
                            valueRange = 1f..hardware.maxStrengthLevel.toFloat(),
                            useAccent = true,
                            modifier = Modifier.testTag("flashlight_brightness_slider")
                        )
                    }
                }
            }
        }

        // Hardware Info Card
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "HARDWARE STATUS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    DashboardKeyValueRow(
                        label = "Camera Torch ID",
                        value = hardware.cameraId ?: "None",
                        monospace = true
                    )
                    AeroDivider()
                    DashboardKeyValueRow(
                        label = "Brightness Control",
                        value = if (hardware.maxStrengthLevel > 1) {
                            "Variable (${hardware.maxStrengthLevel} levels)"
                        } else {
                            "On / Off"
                        },
                        monospace = true
                    )
                    AeroDivider()
                    DashboardKeyValueRow(
                        label = "LED Output",
                        value = if (physicalTorchOn) "Active" else "Off",
                        monospace = true
                    )
                }
            }
        }
    }
}

@Composable
private fun SosLetterTile(
    letter: String,
    pattern: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (active) palette.accent.copy(alpha = 0.14f) else palette.surfaceSecondary)
            .border(1.dp, if (active) palette.accent else palette.divider, shape)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = AeroDotMatrixFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (active) palette.accent else palette.textPrimary
        )
        Text(
            text = pattern,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (active) palette.accent else palette.textSecondary
        )
    }
}

@Composable
private fun TorchDialCanvas(
    isArmed: Boolean,
    isEmitting: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val trackColor = palette.divider
    val activeColor = palette.accent
    val fillColor = if (isEmitting) {
        palette.accent.copy(alpha = 0.12f)
    } else {
        palette.surfaceSecondary
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = minOf(size.width, size.height) * 0.48f
        val innerR = outerR - 14.dp.toPx()

        drawCircle(
            color = fillColor,
            radius = innerR,
            center = center
        )
        drawCircle(
            color = if (isArmed) activeColor else trackColor,
            radius = innerR,
            center = center,
            style = Stroke(width = if (isArmed) 3.dp.toPx() else 1.5.dp.toPx())
        )

        val ticks = 24
        for (i in 0 until ticks) {
            val angleDeg = i * (360f / ticks) - 90f
            val rad = Math.toRadians(angleDeg.toDouble())
            val startR = innerR + 5.dp.toPx()
            val endR = if (i % 3 == 0) outerR else outerR - 4.dp.toPx()
            drawLine(
                color = when {
                    isEmitting -> activeColor
                    isArmed && i % 2 == 0 -> activeColor.copy(alpha = 0.55f)
                    else -> trackColor
                },
                start = Offset(
                    center.x + (startR * cos(rad)).toFloat(),
                    center.y + (startR * sin(rad)).toFloat()
                ),
                end = Offset(
                    center.x + (endR * cos(rad)).toFloat(),
                    center.y + (endR * sin(rad)).toFloat()
                ),
                strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Butt
            )
        }
    }
}
