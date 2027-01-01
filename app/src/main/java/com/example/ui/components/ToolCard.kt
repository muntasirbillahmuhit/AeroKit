package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolRegistry
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

private const val TOOL_CARD_PRESSED_SCALE = 0.94f

/**
 * Shared responsive column count matching the See All (Category) grid standard.
 */
fun toolGridColumns(maxWidth: Dp): Int = when {
    maxWidth >= 840.dp -> 5
    maxWidth >= 600.dp -> 4
    else -> 3
}

/**
 * Global AeroKit Tool Card extracted verbatim from the See All (Category) screen reference design.
 *
 * Single source of truth for tool cards across Home, Explore, Category/See All, Search,
 * Favorites, and History screens.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToolCard(
    tool: ToolRegistry.AeroToolItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    testTag: String = "tool_card_${tool.id}",
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) TOOL_CARD_PRESSED_SCALE else 1f,
        animationSpec = when {
            reducedMotion -> snap()
            isPressed -> spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            )
            else -> spring(
                dampingRatio = 0.7f,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "tool_card_press_scale",
    )
    val shape = RoundedCornerShape(18.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 120.dp)
            .graphicsLayer {
                val scale = scaleState.value
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.divider, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick?.let { handler ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        handler()
                    }
                },
                onLongClickLabel = onLongClickLabel,
            )
            .padding(horizontal = 10.dp, vertical = 16.dp)
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(c.accent.copy(alpha = 0.12f)),
        ) {
            Icon(
                imageVector = toolIcon(tool.id),
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = tool.name,
            color = c.ink,
            fontFamily = AeroSans,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Shared equal-height row wrapper for displaying [ToolCard] items in a consistent grid.
 */
@Composable
fun ToolCardGridRow(
    tools: List<ToolRegistry.AeroToolItem>,
    columns: Int,
    onToolClick: (ToolRegistry.AeroToolItem) -> Unit,
    modifier: Modifier = Modifier,
    onToolLongClick: ((ToolRegistry.AeroToolItem) -> Unit)? = null,
    testTagPrefix: String = "tool_card_",
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
    ) {
        tools.forEach { tool ->
            androidx.compose.runtime.key(tool.id) {
                ToolCard(
                    tool = tool,
                    onClick = { onToolClick(tool) },
                    onLongClick = onToolLongClick?.let { handler -> { handler(tool) } },
                    testTag = "$testTagPrefix${tool.id}",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
        repeat((columns - tools.size).coerceAtLeast(0)) {
            Spacer(Modifier.weight(1f))
        }
    }
}
