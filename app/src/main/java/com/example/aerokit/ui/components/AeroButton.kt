package com.example.aerokit.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.ui.theme.LocalAeroReducedMotion

@Composable
fun AeroPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useAccent: Boolean = false,
    enableHaptics: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
    val containerColor = if (useAccent) palette.accent else palette.textPrimary
    val contentColor = if (useAccent) Color.White else if (darkTheme) Color(0xFF101010) else Color.White

    Button(
        onClick = {
            if (enableHaptics) AeroHaptics.click(context)
            onClick()
        },
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = palette.surfaceSecondary,
            disabledContentColor = palette.textSecondary
        ),
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun AeroSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    enableHaptics: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    OutlinedButton(
        onClick = {
            if (enableHaptics) AeroHaptics.click(context)
            onClick()
        },
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.divider),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.surface,
            contentColor = palette.textPrimary,
            disabledContainerColor = palette.surfaceSecondary,
            disabledContentColor = palette.textSecondary
        ),
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun AeroChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enableHaptics: Boolean = true
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
    val reducedMotion = LocalAeroReducedMotion.current
    val shape = RoundedCornerShape(12.dp)

    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.textPrimary else palette.surface,
        animationSpec = if (reducedMotion) snap() else tween(140),
        label = "aero_chip_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            if (darkTheme) Color(0xFF101010) else Color.White
        } else {
            palette.textPrimary
        },
        animationSpec = if (reducedMotion) snap() else tween(140),
        label = "aero_chip_text"
    )
    val borderColor = if (selected) palette.textPrimary else palette.divider

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable {
                if (enableHaptics) AeroHaptics.tick(context)
                onClick()
            }
            .minimumInteractiveComponentSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
