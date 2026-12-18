package com.example.aerokit.ui.components

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun AeroSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    useAccent: Boolean = false,
    enableHaptics: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val activeColor = if (useAccent) palette.accent else palette.textPrimary
    var lastDetent by remember(valueRange, steps) {
        mutableIntStateOf(AeroHaptics.computeSliderDetentIndex(value, valueRange, steps))
    }

    Slider(
        value = value,
        onValueChange = { nextValue ->
            if (enableHaptics) {
                val nextDetent = AeroHaptics.computeSliderDetentIndex(nextValue, valueRange, steps)
                if (nextDetent != lastDetent) {
                    lastDetent = nextDetent
                    AeroHaptics.tick(context)
                }
            }
            onValueChange(nextValue)
        },
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = SliderDefaults.colors(
            thumbColor = activeColor,
            activeTrackColor = activeColor,
            inactiveTrackColor = palette.divider,
            activeTickColor = palette.surface,
            inactiveTickColor = palette.textSecondary
        )
    )
}
