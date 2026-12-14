package com.example.aerokit.ui.components

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    onValueChangeFinished: (() -> Unit)? = null
) {
    val palette = AeroThemeTokens.palette
    val activeColor = if (useAccent) palette.accent else palette.textPrimary

    Slider(
        value = value,
        onValueChange = onValueChange,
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
