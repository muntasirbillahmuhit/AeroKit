package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolRegistry
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay

@Composable
fun AeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.divider, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(contentPadding),
        content = content,
    )
}

enum class AeroButtonVariant { PRIMARY, SECONDARY, ACCENT, GHOST, DANGER }

@Composable
fun AeroButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AeroButtonVariant = AeroButtonVariant.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = AeroTheme.colors
    val bg = when (variant) {
        AeroButtonVariant.PRIMARY -> c.ink
        AeroButtonVariant.ACCENT -> c.accent
        AeroButtonVariant.DANGER -> c.accent.copy(alpha = 0.12f)
        AeroButtonVariant.GHOST -> androidx.compose.ui.graphics.Color.Transparent
        AeroButtonVariant.SECONDARY -> c.surface2
    }
    val fg = when (variant) {
        AeroButtonVariant.PRIMARY -> c.bg
        AeroButtonVariant.ACCENT -> c.onAccent
        AeroButtonVariant.DANGER -> c.accent
        AeroButtonVariant.GHOST -> c.muted
        AeroButtonVariant.SECONDARY -> c.ink
    }
    val borderColor = when (variant) {
        AeroButtonVariant.PRIMARY -> c.ink
        AeroButtonVariant.ACCENT -> c.accent
        AeroButtonVariant.DANGER -> c.accent.copy(alpha = 0.4f)
        AeroButtonVariant.GHOST -> androidx.compose.ui.graphics.Color.Transparent
        AeroButtonVariant.SECONDARY -> c.divider
    }
    val shape = RoundedCornerShape(12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.96f, enabled = enabled)
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .border(1.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.45f), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) fg else fg.copy(alpha = 0.55f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = if (enabled) fg else fg.copy(alpha = 0.55f),
            fontFamily = AeroSans,
            fontWeight = FontWeight.Medium,
            fontSize = if (compact) 12.5.sp else 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AeroSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.divider, shape)
            .padding(start = 14.dp, end = 4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = c.muted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = c.ink, fontFamily = AeroSans, fontSize = 14.sp),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth().testTag("search_input"),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear search",
                    tint = c.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun AeroSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: String? = null,
    leadingIcon: ImageVector? = null,
    highlightCount: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = c.muted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = title.uppercase(),
                color = c.ink,
                fontFamily = AeroMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = count,
                    color = if (highlightCount) c.accent else c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                )
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun AeroChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val colorSpec = if (reducedMotion) tween<androidx.compose.ui.graphics.Color>(0) else tween(180)
    val bg by animateColorAsState(if (selected) c.ink else c.surface, colorSpec, label = "chip_bg")
    val border by animateColorAsState(if (selected) c.ink else c.divider, colorSpec, label = "chip_border")
    val fg by animateColorAsState(if (selected) c.bg else c.muted, colorSpec, label = "chip_fg")
    val shape = RoundedCornerShape(10.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.94f)
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = AeroMono,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            maxLines = 1,
        )
    }
}

/**
 * Subtle tactile press-scale feedback shared across clickable cards, buttons, and chips.
 * Automatically becomes a no-op when Reduced Motion is enabled in AeroKit settings.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
): Modifier = composed {
    val reducedMotion = AeroTheme.reducedMotion
    if (reducedMotion || !enabled) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AeroCatalogToolCard(
    tool: ToolRegistry.AeroToolItem,
    isFavorite: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val c = AeroTheme.colors
    val haptics = LocalHapticFeedback.current
    val badge = ToolRegistry.resolveToolBadge(tool, isFavorite, isActive)
    val borderColor = when {
        isActive -> c.accent.copy(alpha = 0.65f)
        isFavorite -> c.accent.copy(alpha = 0.35f)
        else -> c.divider
    }
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.965f)
            .fillMaxWidth()
            .height(148.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, borderColor, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick?.let { handler ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        handler()
                    }
                },
                onLongClickLabel = if (isFavorite) "Remove from favorites" else "Add to favorites",
            )
            .padding(12.dp)
            .testTag("tool_card_${tool.id}"),
    ) {
        AeroToolIconBox(toolId = tool.id, selected = isActive || isFavorite)
        Spacer(Modifier.height(14.dp))
        Text(
            text = tool.name,
            color = c.ink,
            fontFamily = AeroSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = tool.shortSubtitle,
            color = c.muted,
            fontFamily = AeroSans,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = badge.label,
            color = if (badge.highlighted) c.accent else c.muted,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
fun AeroToolRow(
    tool: ToolRegistry.AeroToolItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val c = AeroTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.985f)
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("tool_row_${tool.id}"),
    ) {
        AeroToolIconBox(toolId = tool.id)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tool.name,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle ?: tool.description,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AeroEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = AeroTheme.colors
    AeroCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = c.muted, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                AeroButton(text = actionLabel, onClick = onAction, variant = AeroButtonVariant.SECONDARY, compact = true)
            }
        }
    }
}

@Composable
fun ToolScreenHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    toolId: String? = null,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
) {
    StandardToolHeader(
        title = title,
        onBack = onBack,
        modifier = modifier,
        toolId = toolId,
        subtitle = subtitle,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite,
    )
}

@Composable
fun CopyButton(
    text: String,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Copy",
) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1200L)
            copied = false
        }
    }
    AeroButton(
        text = if (copied) "Copied" else label,
        icon = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
        variant = AeroButtonVariant.SECONDARY,
        compact = true,
        enabled = text.isNotEmpty(),
        onClick = {
            onCopy(text)
            copied = true
        },
        modifier = modifier,
    )
}

@Composable
fun ToggleSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            if (!description.isNullOrBlank()) {
                Text(text = description, color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.muted,
                uncheckedTrackColor = c.surface2,
                uncheckedBorderColor = c.divider,
            ),
        )
    }
}

@Composable
fun AeroTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    mono: Boolean = false,
) {
    val c = AeroTheme.colors
    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label.uppercase(),
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
            )
            Spacer(Modifier.height(6.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = c.muted, fontFamily = if (mono) AeroMono else AeroSans, fontSize = 13.5.sp) },
            singleLine = singleLine,
            minLines = minLines,
            textStyle = TextStyle(
                color = c.ink,
                fontFamily = if (mono) AeroMono else AeroSans,
                fontSize = 13.5.sp,
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.divider,
                focusedContainerColor = c.bg,
                unfocusedContainerColor = c.bg,
                cursorColor = c.accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
