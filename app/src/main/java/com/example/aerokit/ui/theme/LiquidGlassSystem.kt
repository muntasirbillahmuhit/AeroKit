package com.example.aerokit.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.components.AeroBottomBar
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroNavItem
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.aeroSheetContainerColor

/**
 * Monochrome industrial backdrop replacing the legacy blurred glass gradient orbs.
 * Features a pure matte background with a restrained low-contrast technical dot grid.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = LocalAeroDarkTheme.current,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = AeroThemeTokens.palette
    val dotColor = palette.divider.copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spacingPx = 28.dp.toPx()
            val dotRadius = 0.9.dp.toPx()
            var y = spacingPx * 0.5f
            while (y < size.height) {
                var x = spacingPx * 0.5f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    x += spacingPx
                }
                y += spacingPx
            }
        }
        content()
    }
}

/**
 * Compatibility bridge mapping legacy LiquidGlassCard calls to flat monochrome AeroCard.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    @Suppress("UNUSED_PARAMETER") elevated: Boolean = false,
    tintColor: Color? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val palette = AeroThemeTokens.palette
    val resolvedBg = when {
        tintColor != null -> tintColor.copy(alpha = 0.10f)
        else -> palette.surface
    }
    AeroCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        backgroundColor = resolvedBg,
        borderColor = if (selected) palette.accent else palette.divider,
        selected = selected,
        onClick = onClick,
        contentPadding = contentPadding
    ) {
        Box(content = content)
    }
}

@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null
) {
    AeroSearchBar(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = placeholder,
        modifier = modifier,
        inputTestTag = inputTestTag
    )
}

data class LiquidNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun LiquidGlassBottomBar(
    items: List<LiquidNavItem>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AeroBottomBar(
        items = items.map {
            AeroNavItem(
                route = it.route,
                label = it.label,
                selectedIcon = it.selectedIcon,
                unselectedIcon = it.unselectedIcon
            )
        },
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        modifier = modifier
    )
}

@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AeroChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    AeroDialog(
        onDismissRequest = onDismissRequest,
        content = content
    )
}

@Composable
fun liquidGlassSheetContainerColor(): Color = aeroSheetContainerColor()
