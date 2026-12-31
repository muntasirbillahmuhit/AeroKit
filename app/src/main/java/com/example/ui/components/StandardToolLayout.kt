package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

/**
 * Unified header used across all AeroKit tools and sub-screens.
 * Left: Back button -> optional tool icon -> single-line truncated title & optional subtitle.
 */
@Composable
fun StandardToolHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    toolId: String? = null,
    subtitle: String? = null,
    isFavorite: Boolean? = null,
    bottomSpacing: Dp = 14.dp,
) {
    val c = AeroTheme.colors
    val backInteraction = remember { MutableInteractionSource() }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .pressScale(backInteraction, pressedScale = 0.92f)
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = backInteraction,
                        indication = ripple(),
                        onClick = onBack,
                    )
                    .testTag("back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Go back",
                    tint = c.ink,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (!toolId.isNullOrBlank()) {
                Spacer(Modifier.width(10.dp))
                AeroToolIconBox(
                    toolId = toolId,
                    selected = isFavorite == true,
                    boxSize = 36.dp,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = c.ink,
                    fontFamily = AeroDot,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle.uppercase(),
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 10.sp,
                        letterSpacing = 0.7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = c.divider)
        if (bottomSpacing > 0.dp) {
            Spacer(Modifier.height(bottomSpacing))
        }
    }
}

/**
 * Shared responsive container for AeroKit tool screens ensuring consistent
 * horizontal margins, section spacing, and centered width on large displays.
 */
@Composable
fun StandardToolScreen(
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    sectionSpacing: Dp = 14.dp,
    maxContentWidth: Dp = 760.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(sectionSpacing),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = maxContentWidth)
                .let { if (scrollable) it.verticalScroll(rememberScrollState()) else it }
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            content = content,
        )
    }
}

/**
 * Shared neutral informational banner used by utility tools (e.g., Root Checker, Location Detector).
 */
@Composable
fun ToolInfoBanner(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    AeroCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.muted,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = text,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
