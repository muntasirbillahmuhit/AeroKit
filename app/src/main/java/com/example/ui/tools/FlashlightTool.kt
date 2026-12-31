package com.example.ui.tools

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.*

private enum class FlashModeOption {
    REAR,
    SCREEN,
    REAR_STROBE,
    SCREEN_STROBE,
    SOS,
}

@Composable
fun FlashlightTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val tool = remember { ToolRegistry.toolById("flashlight")!! }

    var mode by remember { mutableStateOf(FlashModeOption.REAR) }
    var on by remember { mutableStateOf(false) }
    var strobeHz by remember { mutableFloatStateOf(4f) }
    var screenFlashLit by remember { mutableStateOf(true) }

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

    fun setMaxBrightness(max: Boolean) {
        val window = (ctx as? android.app.Activity)?.window ?: return
        val lp = window.attributes
        lp.screenBrightness = if (max) 1.0f else android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = lp
    }

    fun turnEverythingOff() {
        on = false
        setLed(false)
        setMaxBrightness(false)
        screenFlashLit = true
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                turnEverythingOff()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            turnEverythingOff()
        }
    }

    LaunchedEffect(on, mode, strobeHz) {
        if (!on) {
            setLed(false)
            setMaxBrightness(false)
            screenFlashLit = true
            return@LaunchedEffect
        }
        when (mode) {
            FlashModeOption.REAR -> {
                setMaxBrightness(false)
                setLed(true)
            }
            FlashModeOption.SCREEN -> {
                setLed(false)
                screenFlashLit = true
                setMaxBrightness(true)
            }
            FlashModeOption.REAR_STROBE -> {
                setMaxBrightness(false)
                val periodMs = (500f / strobeHz.coerceIn(1f, 10f)).toLong().coerceAtLeast(50L)
                while (isActive && on) {
                    setLed(true); delay(periodMs)
                    setLed(false); delay(periodMs)
                }
            }
            FlashModeOption.SCREEN_STROBE -> {
                setLed(false)
                setMaxBrightness(true)
                val periodMs = (500f / strobeHz.coerceIn(1f, 10f)).toLong().coerceAtLeast(50L)
                while (isActive && on) {
                    screenFlashLit = true; delay(periodMs)
                    screenFlashLit = false; delay(periodMs)
                }
            }
            FlashModeOption.SOS -> {
                setMaxBrightness(false)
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

    if (on && (mode == FlashModeOption.SCREEN || mode == FlashModeOption.SCREEN_STROBE)) {
        androidx.activity.compose.BackHandler { turnEverythingOff() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(if (screenFlashLit) Color.White else Color.Black)
                .clickable { turnEverythingOff() }
                .padding(24.dp),
        ) {
            AeroButton(
                text = "Turn Off",
                icon = Icons.Outlined.FlashlightOff,
                variant = AeroButtonVariant.PRIMARY,
                onClick = { turnEverythingOff() },
                modifier = Modifier.testTag("flashlight_screen_off_button"),
            )
        }
        return
    }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = {
                turnEverythingOff()
                vm.goBack()
            },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        // Hero Round ON/OFF Button
        ImageSettingsCard(contentPadding = PaddingValues(vertical = 28.dp, horizontal = 20.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val powerInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(148.dp)
                        .pressScale(powerInteraction, pressedScale = 0.94f)
                        .clip(CircleShape)
                        .background(if (on) c.accent else c.surface2)
                        .border(2.dp, if (on) c.accent else c.divider, CircleShape)
                        .clickable(
                            interactionSource = powerInteraction,
                            indication = ripple(),
                            onClick = {
                                val needsLed = mode == FlashModeOption.REAR || mode == FlashModeOption.REAR_STROBE || mode == FlashModeOption.SOS
                                if (!on && needsLed && camId == null) {
                                    vm.showToast("No camera flash LED available — switching to Screen", ToastTone.DEFAULT)
                                    mode = if (mode == FlashModeOption.REAR_STROBE) FlashModeOption.SCREEN_STROBE else FlashModeOption.SCREEN
                                }
                                on = !on
                                vm.haptic(14L)
                            },
                        )
                        .testTag("flashlight_power_button"),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (on) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                            contentDescription = if (on) "Turn flashlight off" else "Turn flashlight on",
                            tint = if (on) c.onAccent else c.ink,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (on) "ON" else "OFF",
                            color = if (on) c.onAccent else c.ink,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = 1.sp,
                        )
                    }
                }
            }
        }

        // Flash Mode Card
        ImageSettingsCard(title = "Flash Mode") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton(
                    text = "Rear",
                    icon = Icons.Outlined.FlashlightOn,
                    variant = if (mode == FlashModeOption.REAR) AeroButtonVariant.ACCENT else AeroButtonVariant.SECONDARY,
                    onClick = { mode = FlashModeOption.REAR },
                    modifier = Modifier.weight(1f).testTag("flash_mode_rear"),
                )
                AeroButton(
                    text = "Screen",
                    icon = Icons.Outlined.LightMode,
                    variant = if (mode == FlashModeOption.SCREEN) AeroButtonVariant.ACCENT else AeroButtonVariant.SECONDARY,
                    onClick = { mode = FlashModeOption.SCREEN },
                    modifier = Modifier.weight(1f).testTag("flash_mode_screen"),
                )
            }
        }

        // Strobe Mode Card (with extra SOS button)
        ImageSettingsCard(title = "Strobe Mode") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton(
                    text = "Rear Strobe",
                    variant = if (mode == FlashModeOption.REAR_STROBE) AeroButtonVariant.ACCENT else AeroButtonVariant.SECONDARY,
                    onClick = { mode = FlashModeOption.REAR_STROBE },
                    modifier = Modifier.weight(1f).testTag("flash_mode_rear_strobe"),
                )
                AeroButton(
                    text = "Screen Strobe",
                    variant = if (mode == FlashModeOption.SCREEN_STROBE) AeroButtonVariant.ACCENT else AeroButtonVariant.SECONDARY,
                    onClick = { mode = FlashModeOption.SCREEN_STROBE },
                    modifier = Modifier.weight(1f).testTag("flash_mode_screen_strobe"),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Slow", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                Text(
                    text = "${strobeHz.roundToInt()} Hz",
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                )
                Text("Fast", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
            }
            Slider(
                value = strobeHz,
                onValueChange = { strobeHz = it },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.surface2,
                ),
                modifier = Modifier.testTag("flashlight_strobe_slider"),
            )
            Spacer(Modifier.height(8.dp))
            AeroButton(
                text = "SOS Morse Signal",
                icon = Icons.Outlined.Sos,
                variant = if (mode == FlashModeOption.SOS) AeroButtonVariant.ACCENT else AeroButtonVariant.SECONDARY,
                onClick = { mode = FlashModeOption.SOS },
                modifier = Modifier.fillMaxWidth().testTag("flash_mode_sos"),
            )
        }

        // Photosensitive Epilepsy Warning Card
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.warn.copy(alpha = 0.12f))
                .border(1.dp, c.warn.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(14.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "Warning",
                tint = c.warn,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Warning: Flashing light may cause discomfort or trigger seizures in people with photosensitive epilepsy.",
                color = c.ink,
                fontFamily = AeroSans,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

