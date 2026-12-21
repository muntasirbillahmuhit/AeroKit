package com.example.aerokit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun AeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedBg = backgroundColor ?: palette.surface
    val resolvedBorder = borderColor ?: if (selected) palette.accent else palette.divider
    val colors = CardDefaults.outlinedCardColors(
        containerColor = resolvedBg,
        contentColor = palette.textPrimary
    )
    val border = BorderStroke(1.dp, resolvedBorder)

    if (onClick != null) {
        OutlinedCard(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = CardDefaults.outlinedCardElevation(defaultElevation = 0.dp)
        ) {
            Box(
                modifier = Modifier.padding(contentPadding)
            ) {
                content()
            }
        }
    } else {
        OutlinedCard(
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = CardDefaults.outlinedCardElevation(defaultElevation = 0.dp)
        ) {
            Box(
                modifier = Modifier.padding(contentPadding)
            ) {
                content()
            }
        }
    }
}

@Composable
fun AeroToolCard(
    tool: AeroToolItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = tool.description,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    badge: String? = null
) {
    val palette = AeroThemeTokens.palette

    AeroCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AeroToolIcon(
                tool = tool.icon,
                size = 42.dp,
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tool.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badge.isNullOrBlank()) {
                        Text(
                            text = badge.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.accent,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isFavorite != null && onToggleFavorite != null) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isFavorite) AeroVectors.FavoritesFilled else AeroVectors.FavoritesOutlined,
                        contentDescription = if (isFavorite) "Remove ${tool.name} from favorites" else "Pin ${tool.name} to favorites",
                        tint = if (isFavorite) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = AeroVectors.ChevronRight,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AeroToolRow(
    tool: AeroToolItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = tool.description,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val palette = AeroThemeTokens.palette

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AeroToolIcon(
            tool = tool.icon,
            size = 40.dp,
            cornerRadius = 11.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = tool.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingAction != null) {
            trailingAction()
        } else if (isFavorite != null && onToggleFavorite != null) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isFavorite) AeroVectors.FavoritesFilled else AeroVectors.FavoritesOutlined,
                    contentDescription = if (isFavorite) "Unpin ${tool.name}" else "Pin ${tool.name}",
                    tint = if (isFavorite) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Icon(
            imageVector = AeroVectors.ChevronRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Renders a single row inside a visually grouped AeroCard container so callers can
 * compose large tool lists lazily with [androidx.compose.foundation.lazy.itemsIndexed]
 * while preserving continuous outer borders and rounded group corners.
 */
@Composable
fun AeroGroupedToolRowItem(
    tool: AeroToolItem,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
    subtitle: String = tool.description,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val palette = AeroThemeTokens.palette
    val borderColor = palette.divider
    val shape = when {
        isFirst && isLast -> RoundedCornerShape(16.dp)
        isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
        else -> RoundedCornerShape(0.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .drawBehind {
                val stroke = 1.dp.toPx()
                val half = stroke / 2f
                val r = 16.dp.toPx()
                val innerRadius = CornerRadius((r - half).coerceAtLeast(0f), (r - half).coerceAtLeast(0f))
                when {
                    isFirst && isLast -> {
                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(half, half),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = innerRadius,
                            style = Stroke(width = stroke)
                        )
                    }
                    isFirst -> {
                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(half, half),
                            size = Size(size.width - stroke, size.height + r),
                            cornerRadius = innerRadius,
                            style = Stroke(width = stroke)
                        )
                    }
                    isLast -> {
                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(half, -r),
                            size = Size(size.width - stroke, size.height + r - half),
                            cornerRadius = innerRadius,
                            style = Stroke(width = stroke)
                        )
                    }
                    else -> {
                        drawLine(
                            color = borderColor,
                            start = Offset(half, 0f),
                            end = Offset(half, size.height),
                            strokeWidth = stroke
                        )
                        drawLine(
                            color = borderColor,
                            start = Offset(size.width - half, 0f),
                            end = Offset(size.width - half, size.height),
                            strokeWidth = stroke
                        )
                    }
                }
            }
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = if (isFirst) 4.dp else 0.dp,
                bottom = if (isLast) 4.dp else 0.dp
            )
    ) {
        AeroToolRow(
            tool = tool,
            subtitle = subtitle,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            trailingAction = trailingAction,
            onClick = onClick,
            modifier = rowModifier
        )
        if (!isLast) {
            AeroDivider()
        }
    }
}
