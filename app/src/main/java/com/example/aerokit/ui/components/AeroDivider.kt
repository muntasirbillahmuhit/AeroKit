package com.example.aerokit.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun AeroDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
    color: Color = AeroThemeTokens.palette.divider
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = thickness,
        color = color
    )
}

@Composable
fun AeroDottedDivider(
    modifier: Modifier = Modifier,
    color: Color = AeroThemeTokens.palette.divider,
    dotRadius: Dp = 1.dp,
    gap: Dp = 6.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(dotRadius * 2)
    ) {
        val r = dotRadius.toPx()
        val step = (dotRadius * 2 + gap).toPx()
        var x = r
        val cy = size.height / 2f
        while (x <= size.width - r) {
            drawCircle(color = color, radius = r, center = Offset(x, cy))
            x += step
        }
    }
}
