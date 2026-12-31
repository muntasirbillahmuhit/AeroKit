package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.formatBytes
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

object ImageToolDefaults {
    val CardRadius: Dp = 18.dp
    val InnerRadius: Dp = 12.dp
    val CardPadding: PaddingValues = PaddingValues(16.dp)
    val UploadMinHeight: Dp = 196.dp
    val SectionSpacing: Dp = 12.dp
}

/**
 * Unified rounded settings card for all Image Tools.
 * Uses subtle surface depth without heavy nested borders.
 */
@Composable
fun ImageSettingsCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    count: String? = null,
    contentPadding: PaddingValues = ImageToolDefaults.CardPadding,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(ImageToolDefaults.CardRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .padding(contentPadding),
    ) {
        if (title != null) {
            AeroSectionHeader(
                title = title,
                count = count,
                trailing = trailing,
            )
            Spacer(Modifier.height(ImageToolDefaults.SectionSpacing))
        }
        content()
    }
}

/**
 * Unified image selection drop zone shared across all AeroKit Image Tools.
 */
@Composable
fun ImageUploadArea(
    subtitle: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Tap to select an image",
    minHeight: Dp = ImageToolDefaults.UploadMinHeight,
    icon: ImageVector = Icons.Outlined.AddPhotoAlternate,
    iconContentDescription: String = "Select image from gallery",
    loadingText: String = "Loading image…",
    testTag: String = "image_upload_area",
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(ImageToolDefaults.CardRadius)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .pressScale(interactionSource, pressedScale = 0.985f, enabled = !isLoading)
            .clip(shape)
            .background(c.surface)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = !isLoading,
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = c.divider,
                cornerRadius = CornerRadius(ImageToolDefaults.CardRadius.toPx(), ImageToolDefaults.CardRadius.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.accent.copy(alpha = 0.12f)),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = c.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = iconContentDescription,
                        tint = c.accent,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Text(
                text = if (isLoading) loadingText else title,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Compact selected-file metadata bar with accessible Replace/Add and Remove/Clear actions.
 */
@Composable
fun SelectedFileBar(
    name: String,
    meta: String,
    icon: ImageVector,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    replaceIcon: ImageVector = Icons.Outlined.SwapHoriz,
    removeIcon: ImageVector = Icons.Outlined.Close,
    replaceContentDescription: String = "Replace file",
    removeContentDescription: String = "Remove file",
    replaceTag: String = "file_replace_button",
    removeTag: String = "file_remove_button",
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ImageToolDefaults.CardRadius))
            .background(c.surface)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.surface2),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        IconButton(
            onClick = onReplace,
            modifier = Modifier.testTag(replaceTag),
        ) {
            Icon(
                imageVector = replaceIcon,
                contentDescription = replaceContentDescription,
                tint = c.ink,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier.testTag(removeTag),
        ) {
            Icon(
                imageVector = removeIcon,
                contentDescription = removeContentDescription,
                tint = c.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Compact selected-image metadata bar with accessible Replace and Remove actions.
 */
@Composable
fun SelectedImageBar(
    name: String,
    width: Int,
    height: Int,
    fileSizeBytes: Long,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val meta = buildString {
        append("$width × $height px")
        if (fileSizeBytes > 0L) append(" · ${formatBytes(fileSizeBytes)}")
    }
    SelectedFileBar(
        name = name,
        meta = meta,
        icon = Icons.Outlined.Image,
        onReplace = onReplace,
        onRemove = onRemove,
        modifier = modifier,
        replaceContentDescription = "Replace image",
        removeContentDescription = "Remove image",
        replaceTag = "image_replace_button",
        removeTag = "image_remove_button",
    )
}

/**
 * Shared rounded preview surface container.
 */
@Composable
fun ImagePreviewFrame(
    modifier: Modifier = Modifier,
    minHeight: Dp = 180.dp,
    maxHeight: Dp = 320.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = AeroTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight, max = maxHeight)
            .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
            .background(c.bg),
        content = content,
    )
}

/**
 * Unified segmented button bar with animated active pill and 48.dp touch targets.
 */
@Composable
fun SegmentedOptionBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String? = null,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
            .background(c.surface2)
            .padding(4.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bgColor by animateColorAsState(
                targetValue = if (selected) c.surface else Color.Transparent,
                animationSpec = if (reducedMotion) tween(0) else tween(180),
                label = "seg_bg_$idx",
            )
            val fgColor by animateColorAsState(
                targetValue = if (selected) c.ink else c.muted,
                animationSpec = if (reducedMotion) tween(0) else tween(180),
                label = "seg_fg_$idx",
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) c.divider else Color.Transparent,
                animationSpec = if (reducedMotion) tween(0) else tween(180),
                label = "seg_border_$idx",
            )
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 42.dp)
                    .pressScale(interactionSource, pressedScale = 0.96f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(9.dp))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = { onSelect(idx) },
                    )
                    .let { if (tagPrefix != null) it.testTag("${tagPrefix}_${label.lowercase()}") else it }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    color = fgColor,
                    fontFamily = AeroMono,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Compact borderless metric tile for file sizes and pixel dimensions.
 */
@Composable
fun ImageMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AeroTheme.colors.ink,
) {
    val c = AeroTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
            .background(c.surface2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label.uppercase(),
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 9.5.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = AeroMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

/**
 * Compact rounded transform button used for rotate/flip controls.
 */
@Composable
fun ImageTransformButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val c = AeroTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg = if (active) c.accent.copy(alpha = 0.12f) else c.surface2
    val fg = if (active) c.accent else c.ink
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 52.dp)
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(ImageToolDefaults.InnerRadius))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = fg,
            fontFamily = AeroMono,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Floating translucent progress pill shown over previews during background work.
 */
@Composable
fun ImageProcessingPill(label: String, modifier: Modifier = Modifier) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface.copy(alpha = 0.94f))
            .border(1.dp, c.divider, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        CircularProgressIndicator(
            color = c.accent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = c.ink,
            fontFamily = AeroMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
