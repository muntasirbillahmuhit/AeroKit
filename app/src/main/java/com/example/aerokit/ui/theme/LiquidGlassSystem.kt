package com.example.aerokit.ui.theme

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroNavigationIcon
import com.example.aerokit.ui.icons.AeroVectors

/**
 * Ambient atmospheric backdrop so translucent Liquid Glass layers refract soft light
 * naturally on all Android versions. Uses native RenderEffect blur on Android 12+ and
 * smooth multi-stop radial gradients as a zero-overhead fallback on API 24-30.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = LocalAeroDarkTheme.current,
    content: @Composable BoxScope.() -> Unit
) {
    val dynamicEnabled = LocalAeroDynamicColor.current
    val scheme = MaterialTheme.colorScheme

    val targetTop = when {
        dynamicEnabled -> scheme.background
        darkTheme -> DarkBg
        else -> LightBg
    }
    val targetMid = when {
        dynamicEnabled -> scheme.surface
        darkTheme -> Color(0xFF0C1424)
        else -> Color(0xFFF3F7FD)
    }
    val targetBot = when {
        dynamicEnabled -> scheme.surfaceVariant
        darkTheme -> DarkBgBottom
        else -> LightBgBottom
    }

    val topColor by animateColorAsState(targetTop, tween(280), label = "backdrop_top")
    val midColor by animateColorAsState(targetMid, tween(280), label = "backdrop_mid")
    val botColor by animateColorAsState(targetBot, tween(280), label = "backdrop_bot")

    val targetOrb1 = when {
        dynamicEnabled -> scheme.primary.copy(alpha = if (darkTheme) 0.24f else 0.28f)
        darkTheme -> Color(0xFF1D4ED8).copy(alpha = 0.20f)
        else -> Color(0xFF93C5FD).copy(alpha = 0.34f)
    }
    val targetOrb2 = when {
        dynamicEnabled -> scheme.secondary.copy(alpha = if (darkTheme) 0.20f else 0.24f)
        darkTheme -> Color(0xFF4338CA).copy(alpha = 0.16f)
        else -> Color(0xFFC4B5FD).copy(alpha = 0.26f)
    }
    val targetOrb3 = when {
        dynamicEnabled -> scheme.tertiary.copy(alpha = if (darkTheme) 0.18f else 0.22f)
        darkTheme -> Color(0xFF0F766E).copy(alpha = 0.14f)
        else -> Color(0xFF99F6E4).copy(alpha = 0.24f)
    }

    val orb1Color by animateColorAsState(targetOrb1, tween(280), label = "orb1")
    val orb2Color by animateColorAsState(targetOrb2, tween(280), label = "orb2")
    val orb3Color by animateColorAsState(targetOrb3, tween(280), label = "orb3")

    val orbModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier
            .fillMaxSize()
            .blur(72.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, midColor, botColor)))
    ) {
        Canvas(modifier = orbModifier) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb1Color, Color.Transparent),
                    center = Offset(w * 0.15f, h * 0.12f),
                    radius = w * 0.65f
                ),
                center = Offset(w * 0.15f, h * 0.12f),
                radius = w * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb2Color, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.30f),
                    radius = w * 0.58f
                ),
                center = Offset(w * 0.88f, h * 0.30f),
                radius = w * 0.58f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb3Color, Color.Transparent),
                    center = Offset(w * 0.32f, h * 0.84f),
                    radius = w * 0.60f
                ),
                center = Offset(w * 0.32f, h * 0.84f),
                radius = w * 0.60f
            )
        }

        content()
    }
}

/**
 * Core Liquid Glass container featuring calibrated translucency, top specular reflection,
 * hairline gradient rim border, restrained elevation, and hover/press spring feedback.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false,
    tintColor: Color? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val darkTheme = LocalAeroDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            onClick != null && isPressed -> 0.976f
            onClick != null && isHovered -> 1.008f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_card_scale"
    )

    val baseFill = when {
        tintColor != null -> tintColor.copy(alpha = if (darkTheme) 0.24f else 0.16f)
        darkTheme -> Color(0xFF172236).copy(alpha = if (elevated) 0.82f else 0.72f)
        else -> Color.White.copy(alpha = if (elevated) 0.86f else 0.76f)
    }

    val specularTop = when {
        darkTheme -> Color.White.copy(alpha = if (isHovered || selected) 0.15f else 0.09f)
        else -> Color.White.copy(alpha = if (isHovered || selected) 0.72f else 0.56f)
    }
    val specularBottom = when {
        darkTheme -> Color.White.copy(alpha = 0.01f)
        else -> Color.White.copy(alpha = 0.14f)
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            )
        )
    } else if (darkTheme) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isHovered) 0.30f else 0.20f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color(0xFFCBD5E1).copy(alpha = 0.45f)
            )
        )
    }

    val shadowColor = if (darkTheme) Color.Black.copy(alpha = 0.45f) else Color(0xFF0F172A).copy(alpha = 0.12f)

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (elevated) 10.dp else 4.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(baseFill)
            .background(Brush.verticalGradient(listOf(specularTop, specularBottom)))
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * Translucent floating glass search bar with sharp text input and animated clear affordance.
 */
@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null
) {
    val darkTheme = LocalAeroDarkTheme.current
    val shape = RoundedCornerShape(22.dp)
    val fill = if (darkTheme) Color(0xFF172236).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.80f)
    val rim = if (darkTheme) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.07f)))
    } else {
        Brush.linearGradient(listOf(Color.White, Color(0xFFCBD5E1).copy(alpha = 0.50f)))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.35f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (darkTheme) 0.35f else 0.08f)
            )
            .clip(shape)
            .background(fill)
            .border(1.dp, rim, shape),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AeroActionIcon(
                vector = AeroVectors.Search,
                contentDescription = null,
                size = 20.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                )
            }
            AnimatedVisibility(visible = query.isNotEmpty()) {
                TextButton(
                    onClick = { onQueryChange("") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

data class LiquidNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * Floating iOS-style Liquid Glass bottom navigation bar respecting system navigation insets.
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<LiquidNavItem>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalAeroDarkTheme.current
    val barShape = RoundedCornerShape(30.dp)
    val barFill = if (darkTheme) Color(0xFF141E30).copy(alpha = 0.84f) else Color.White.copy(alpha = 0.86f)
    val barSheen = if (darkTheme) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.02f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.18f)))
    }
    val barBorder = if (darkTheme) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f)))
    } else {
        Brush.linearGradient(listOf(Color.White, Color(0xFFCBD5E1).copy(alpha = 0.55f)))
    }
    val shadowColor = if (darkTheme) Color.Black.copy(alpha = 0.55f) else Color(0xFF0F172A).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = barShape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor
                )
                .clip(barShape)
                .background(barFill)
                .background(barSheen)
                .border(1.dp, barBorder, barShape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                val pillColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (darkTheme) 0.24f else 0.13f)
                    } else {
                        Color.Transparent
                    },
                    label = "nav_pill_color"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "nav_label_color"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillColor)
                        .clickable { onNavigate(item.route) }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AeroNavigationIcon(
                        selectedVector = item.selectedIcon,
                        unselectedVector = item.unselectedIcon,
                        contentDescription = item.label,
                        selected = selected,
                        size = 22.dp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Translucent glass chip used for category/mode filters and presets.
 */
@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalAeroDarkTheme.current
    val shape = RoundedCornerShape(18.dp)
    val bg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = if (darkTheme) 0.28f else 0.16f)
            darkTheme -> Color(0xFF172236).copy(alpha = 0.68f)
            else -> Color.White.copy(alpha = 0.72f)
        },
        label = "glass_chip_bg"
    )
    val border = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else if (darkTheme) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Translucent Liquid Glass confirmation/info dialog.
 */
@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            elevated = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun liquidGlassSheetContainerColor(): Color {
    val darkTheme = LocalAeroDarkTheme.current
    return if (darkTheme) Color(0xFF131D2F).copy(alpha = 0.92f) else Color(0xFFF6FAFF).copy(alpha = 0.94f)
}
