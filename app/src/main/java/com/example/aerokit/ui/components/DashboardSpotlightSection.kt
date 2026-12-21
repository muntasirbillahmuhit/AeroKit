package com.example.aerokit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

/**
 * Asymmetrical Material 3 card bento highlighting AeroKit's flagship everyday utilities:
 * a wide primary card (QR Scanner) paired with two balanced secondary cards (Unit Converter & Compass).
 */
@Composable
fun DashboardSpotlightSection(
    primaryTool: AeroToolItem?,
    secondaryLeftTool: AeroToolItem?,
    secondaryRightTool: AeroToolItem?,
    activeToolIds: Set<String>,
    favoriteIds: Set<String>,
    onToolClick: (AeroToolItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (primaryTool == null && secondaryLeftTool == null && secondaryRightTool == null) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (primaryTool != null) {
            DashboardHeroCard(
                tool = primaryTool,
                isActive = primaryTool.id in activeToolIds,
                isFavorite = primaryTool.id in favoriteIds,
                ctaLabel = "SCAN",
                onClick = { onToolClick(primaryTool) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_spotlight_${primaryTool.id}")
            )
        }

        if (secondaryLeftTool != null || secondaryRightTool != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (secondaryLeftTool != null) {
                    DashboardSecondaryCard(
                        tool = secondaryLeftTool,
                        isActive = secondaryLeftTool.id in activeToolIds,
                        isFavorite = secondaryLeftTool.id in favoriteIds,
                        onClick = { onToolClick(secondaryLeftTool) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_spotlight_${secondaryLeftTool.id}")
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (secondaryRightTool != null) {
                    DashboardSecondaryCard(
                        tool = secondaryRightTool,
                        isActive = secondaryRightTool.id in activeToolIds,
                        isFavorite = secondaryRightTool.id in favoriteIds,
                        onClick = { onToolClick(secondaryRightTool) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_spotlight_${secondaryRightTool.id}")
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroCard(
    tool: AeroToolItem,
    isActive: Boolean,
    isFavorite: Boolean,
    ctaLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(20.dp)
    val badge = resolveToolBadge(tool, isFavorite = isFavorite, isActive = isActive)
    val accentGlow = palette.accent.copy(alpha = 0.14f)
    val dotTint = palette.accent.copy(alpha = 0.16f)

    ElevatedCard(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.elevatedCardColors(
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(accentGlow, palette.surface.copy(alpha = 0f)),
                            center = Offset(size.width * 0.92f, size.height * 0.2f),
                            radius = size.width * 0.55f
                        )
                    )
                    // Subtle dot-matrix motif in the top-right corner
                    val step = 10.dp.toPx()
                    val startX = size.width * 0.68f
                    var x = startX
                    while (x < size.width - 8.dp.toPx()) {
                        var y = 10.dp.toPx()
                        while (y < size.height * 0.62f) {
                            drawCircle(
                                color = dotTint,
                                radius = 1.15.dp.toPx(),
                                center = Offset(x, y)
                            )
                            y += step
                        }
                        x += step
                    }
                }
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AeroToolIcon(
                tool = tool.icon,
                size = 52.dp,
                iconSize = 25.dp,
                cornerRadius = 15.dp,
                selected = true
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AeroBadgePill(
                    label = badge.label,
                    highlighted = true
                )
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Scan QR codes, Wi-Fi & barcodes",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accent)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = palette.onAccent,
                    maxLines = 1
                )
                Icon(
                    imageVector = AeroVectors.ChevronRight,
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun DashboardSecondaryCard(
    tool: AeroToolItem,
    isActive: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(18.dp)
    val badge = resolveToolBadge(tool, isFavorite = isFavorite, isActive = isActive)
    val borderColor = if (isActive || isFavorite) {
        palette.accent.copy(alpha = 0.45f)
    } else {
        palette.divider
    }

    OutlinedCard(
        onClick = onClick,
        modifier = modifier.height(130.dp),
        shape = shape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.outlinedCardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AeroToolIcon(
                    tool = tool.icon,
                    size = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp,
                    selected = isActive || isFavorite
                )
                AeroBadgePill(
                    label = badge.label,
                    highlighted = badge.highlighted
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tool.shortSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = AeroVectors.ChevronRight,
                        contentDescription = null,
                        tint = palette.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
