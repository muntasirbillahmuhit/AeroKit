package com.example.aerokit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

/** Standard 2-column × 3-row catalog grid constants. */
const val CATALOG_GRID_COLUMNS = 2
const val CATALOG_SECTION_PREVIEW_ROWS = 3
const val CATALOG_SECTION_PREVIEW_LIMIT = CATALOG_GRID_COLUMNS * CATALOG_SECTION_PREVIEW_ROWS

@Immutable
data class AeroToolBadge(
    val label: String,
    val highlighted: Boolean = false
)

/**
 * Collects genuinely active/running tool IDs (e.g., running stopwatch or countdown timer).
 */
@Composable
fun rememberActiveToolIds(): Set<String> {
    val stopwatchState by PrecisionTimerEngine.stopwatchState.collectAsStateWithLifecycle()
    val countdownState by PrecisionTimerEngine.countdownState.collectAsStateWithLifecycle()
    return remember(stopwatchState.isRunning, countdownState.isRunning) {
        buildSet {
            if (stopwatchState.isRunning) add("stopwatch")
            if (countdownState.isRunning) add("countdown_timer")
        }
    }
}

/**
 * Resolves a truthful, scannable indicator badge for a catalog tool card.
 * Priority: active/running -> pinned favorite -> repeat usage count -> hardware/live capability -> category tag.
 */
fun resolveToolBadge(
    tool: AeroToolItem,
    isFavorite: Boolean = false,
    openCount: Int = 0,
    isActive: Boolean = false
): AeroToolBadge = when {
    isActive -> AeroToolBadge(label = "ACTIVE", highlighted = true)
    isFavorite -> AeroToolBadge(label = "PINNED", highlighted = true)
    openCount >= 2 -> AeroToolBadge(label = "${openCount}×", highlighted = true)
    tool.id == "sound_meter" -> AeroToolBadge(label = "MIC", highlighted = true)
    tool.id == "flashlight" || tool.id == "qr_scanner" -> AeroToolBadge(label = "CAM", highlighted = true)
    tool.id in LIVE_SENSOR_TOOL_IDS -> AeroToolBadge(label = "LIVE", highlighted = true)
    tool.id in NETWORK_BADGE_TOOL_IDS -> AeroToolBadge(label = "NET", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_SYSTEM -> AeroToolBadge(label = "SYS", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_CALCULATOR -> AeroToolBadge(label = "CALC", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_CONVERTER -> AeroToolBadge(label = "CONV", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_TEXT -> AeroToolBadge(label = "TEXT", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_IMAGE -> AeroToolBadge(label = "IMG", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_PDF -> AeroToolBadge(label = "PDF", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_DEVELOPER -> AeroToolBadge(label = "DEV", highlighted = false)
    tool.categoryId == ToolRegistry.CATEGORY_PRODUCTIVITY -> AeroToolBadge(label = "TIME", highlighted = false)
    else -> AeroToolBadge(label = "TOOL", highlighted = false)
}

private val LIVE_SENSOR_TOOL_IDS = setOf(
    "compass",
    "bubble_level",
    "light_meter",
    "magnetometer",
    "altimeter",
    "sensor_tester",
    "haptic_tester"
)

private val NETWORK_BADGE_TOOL_IDS = setOf(
    "network_dashboard",
    "wifi_analyzer",
    "speed_test",
    "ping_test",
    "dns_lookup",
    "ip_info",
    "connection_monitor",
    "network_report",
    "weather",
    "currency_converter"
)

@Composable
fun AeroBadgePill(
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(6.dp)
    val bgColor = if (highlighted) palette.accent.copy(alpha = 0.11f) else palette.surfaceSecondary
    val borderColor = if (highlighted) palette.accent.copy(alpha = 0.35f) else palette.divider
    val textColor = if (highlighted) palette.accent else palette.textSecondary

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (highlighted) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

/**
 * Uniform-height catalog card optimized for 2-column × 3-row grids.
 * Keeps icons, titles, subtitles, and indicator badges aligned across every row.
 */
@Composable
fun AeroCatalogToolCard(
    tool: AeroToolItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    isActive: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    badge: AeroToolBadge = resolveToolBadge(tool, isFavorite = isFavorite, isActive = isActive),
    cardHeight: Dp = 138.dp,
    favoriteTestTag: String? = null
) {
    val palette = AeroThemeTokens.palette
    val hasHighlightBorder = isActive || isFavorite

    AeroCard(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight),
        cornerRadius = 16.dp,
        borderColor = when {
            isActive -> palette.accent.copy(alpha = 0.55f)
            isFavorite -> palette.accent.copy(alpha = 0.30f)
            else -> palette.divider
        },
        onClick = onClick,
        contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 11.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AeroToolIcon(
                    tool = tool.icon,
                    size = 38.dp,
                    iconSize = 19.dp,
                    cornerRadius = 11.dp,
                    selected = hasHighlightBorder
                )
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .then(
                                if (favoriteTestTag != null) Modifier.testTag(favoriteTestTag) else Modifier
                            )
                    ) {
                        Icon(
                            imageVector = if (isFavorite) AeroVectors.FavoritesFilled else AeroVectors.FavoritesOutlined,
                            contentDescription = if (isFavorite) {
                                "Remove ${tool.name} from favorites"
                            } else {
                                "Pin ${tool.name} to favorites"
                            },
                            tint = if (isFavorite) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier.padding(end = 6.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        AeroBadgePill(label = badge.label, highlighted = badge.highlighted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.shortSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp
                    ),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onToggleFavorite != null) {
                    AeroBadgePill(label = badge.label, highlighted = badge.highlighted)
                } else {
                    Text(
                        text = "OPEN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.textSecondary
                    )
                }
                Icon(
                    imageVector = AeroVectors.ChevronRight,
                    contentDescription = null,
                    tint = palette.textSecondary.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
