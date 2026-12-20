package com.example.aerokit.features.cache.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.features.cache.data.AppCacheItem
import com.example.aerokit.features.cache.data.CacheScreenTab
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun LazyListScope.clearCacheOverviewItems(
    uiState: ClearCacheUiState,
    onAnalyzeClick: () -> Unit,
    onCleanSelectedClick: () -> Unit,
    onAutoCleanClick: () -> Unit,
    onOpenHistoryClick: () -> Unit,
    onOpenAppsClick: () -> Unit,
    onRequestAccessibilityClick: () -> Unit,
    onRequestUsageAccessClick: () -> Unit,
    onToggleFloatingDock: (Boolean) -> Unit
) {
    // 1. Hero Cache Summary Card
    item {
        val palette = AeroThemeTokens.palette
        AeroCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("clear_cache_hero_card"),
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if ((uiState.totalKnownCacheBytes ?: 0L) > 0L) palette.accent
                                    else palette.textSecondary
                                )
                        )
                        Text(
                            text = "DETECTED CACHE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = if (uiState.permissions.hasUsageAccess) "STATS LIVE" else "LIMITED STATS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (uiState.permissions.hasUsageAccess) palette.textPrimary else palette.accent
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            uiState.isAnalyzing -> "SCANNING"
                            uiState.totalKnownCacheBytes != null -> StorageRepository.formatBytes(uiState.totalKnownCacheBytes)
                            else -> "N/A"
                        },
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontSize = 36.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("clear_cache_total_value")
                    )
                    Text(
                        text = when {
                            !uiState.hasAnalyzedOnce -> "Tap Analyze Cache to scan installed app statistics."
                            !uiState.permissions.hasUsageAccess -> "Usage Access required for other apps · ${uiState.apps.size} launcher apps discovered."
                            else -> "Measured across ${uiState.measuredAppCount} of ${uiState.apps.size} installed apps."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactCacheStat(
                        label = "APPS FOUND",
                        value = "${uiState.apps.size}",
                        highlight = false,
                        modifier = Modifier.weight(1f)
                    )
                    CompactCacheStat(
                        label = "SELECTED",
                        value = "${uiState.selectedCount}",
                        highlight = uiState.selectedCount > 0,
                        modifier = Modifier.weight(1f)
                    )
                    CompactCacheStat(
                        label = "A11Y ASSIST",
                        value = if (uiState.permissions.isAccessibilityEnabled) "ON" else "OFF",
                        highlight = uiState.permissions.isAccessibilityEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroPrimaryButton(
                        onClick = onAnalyzeClick,
                        enabled = !uiState.isAnalyzing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_cache_analyze_button")
                    ) {
                        if (uiState.isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = AeroVectors.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Analyze Cache", maxLines = 1)
                    }
                    AeroPrimaryButton(
                        onClick = onAutoCleanClick,
                        useAccent = true,
                        enabled = !uiState.isAnalyzing && !uiState.progress.isRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_cache_auto_clean_button")
                    ) {
                        Text("Auto Clean", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroSecondaryButton(
                        onClick = onCleanSelectedClick,
                        enabled = uiState.selectedCount > 0 && !uiState.progress.isRunning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_cache_clean_selected_button")
                    ) {
                        Text("Clean Selected", maxLines = 1)
                    }
                    AeroSecondaryButton(
                        onClick = onOpenHistoryClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_cache_history_button")
                    ) {
                        Text("History", maxLines = 1)
                    }
                }
            }
        }
    }

    // 2. Permissions & Compliance Status Card
    item {
        val palette = AeroThemeTokens.palette
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AeroSectionHeader(
                title = "System Permissions",
                trailing = {
                    Text(
                        text = "PLAY COMPLIANT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = palette.textSecondary
                    )
                }
            )
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionStatusRow(
                        title = "Usage Access",
                        subtitle = if (uiState.permissions.hasUsageAccess) {
                            "Enabled — reading real StorageStatsManager cache sizes"
                        } else {
                            "Required to inspect cache sizes of other apps"
                        },
                        enabled = uiState.permissions.hasUsageAccess,
                        actionLabel = if (uiState.permissions.hasUsageAccess) "Granted" else "Grant",
                        onAction = onRequestUsageAccessClick,
                        testTag = "clear_cache_usage_access_btn"
                    )
                    AeroDivider()
                    PermissionStatusRow(
                        title = "Accessibility Assistant",
                        subtitle = if (uiState.permissions.isAccessibilityEnabled) {
                            "Enabled — never clicks Clear Data or wipes apps"
                        } else {
                            "Optional — assists pressing Clear Cache in Settings"
                        },
                        enabled = uiState.permissions.isAccessibilityEnabled,
                        actionLabel = if (uiState.permissions.isAccessibilityEnabled) "Manage" else "Enable",
                        onAction = onRequestAccessibilityClick,
                        testTag = "clear_cache_accessibility_btn"
                    )
                    AeroDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Floating Dock",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Draggable shortcut pill to open Clear Cache anywhere",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = uiState.floatingDockEnabled,
                            onCheckedChange = onToggleFloatingDock,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.background,
                                checkedTrackColor = palette.accent,
                                uncheckedThumbColor = palette.textSecondary,
                                uncheckedTrackColor = palette.surfaceSecondary,
                                uncheckedBorderColor = palette.divider
                            ),
                            modifier = Modifier.testTag("clear_cache_floating_dock_switch")
                        )
                    }
                }
            }
        }
    }

    // 3. Preview / Quick Jump to App List
    if (uiState.apps.isNotEmpty()) {
        item {
            AeroSectionHeader(
                title = "Top Cached Apps",
                count = "${uiState.apps.size}",
                trailing = {
                    TextButton(
                        onClick = onOpenAppsClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "VIEW ALL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AeroThemeTokens.palette.accent
                        )
                    }
                }
            )
        }
        items(uiState.apps.take(4), key = { "preview_${it.packageName}" }) { app ->
            AppCacheRowCard(
                item = app,
                onToggleSelect = { onOpenAppsClick() },
                showCheckbox = false
            )
        }
    }
}

internal fun LazyListScope.clearCacheAppListItems(
    uiState: ClearCacheUiState,
    onSearchChange: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onCleanSelected: () -> Unit,
    onAnalyzeClick: () -> Unit
) {
    item {
        val palette = AeroThemeTokens.palette
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "Search app name or package...",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = AeroVectors.Search,
                        contentDescription = "Search apps",
                        modifier = Modifier.size(18.dp),
                        tint = palette.textSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = AeroVectors.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp),
                                tint = palette.textSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    color = palette.textPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textPrimary,
                    unfocusedBorderColor = palette.divider,
                    cursorColor = palette.accent,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clear_cache_search_input")
            )

            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 14.dp,
                backgroundColor = palette.surfaceSecondary,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SELECTED: ${uiState.selectedCount} APPS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (uiState.hasAnySelectedMeasurable) {
                                "${StorageRepository.formatBytes(uiState.selectedKnownCacheBytes)} measured cache"
                            } else {
                                "Sorted by largest cache first"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = onSelectAll,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_cache_select_all_button")
                        ) {
                            Text("All", color = palette.textPrimary)
                        }
                        TextButton(
                            onClick = onDeselectAll,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_cache_deselect_all_button")
                        ) {
                            Text("None", color = palette.textSecondary)
                        }
                    }
                }
            }

            if (uiState.selectedCount > 0) {
                AeroPrimaryButton(
                    onClick = onCleanSelected,
                    useAccent = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (uiState.hasAnySelectedMeasurable) {
                            "Clean ${uiState.selectedCount} Selected (${StorageRepository.formatBytes(uiState.selectedKnownCacheBytes)})"
                        } else {
                            "Clean ${uiState.selectedCount} Selected"
                        }
                    )
                }
            }
        }
    }

    if (uiState.filteredApps.isEmpty()) {
        item {
            AeroEmptyState(
                icon = AeroVectors.StorageAnalyzer,
                title = if (uiState.apps.isEmpty()) "No apps analyzed yet" else "No matching apps",
                message = if (uiState.apps.isEmpty()) {
                    "Run Analyze Cache to discover installed applications and read available cache statistics."
                } else {
                    "No installed app matches \"${uiState.searchQuery.trim()}\"."
                },
                actionLabel = if (uiState.apps.isEmpty()) "Analyze Cache" else null,
                onAction = if (uiState.apps.isEmpty()) onAnalyzeClick else null
            )
        }
    } else {
        items(uiState.filteredApps, key = { it.packageName }) { app ->
            AppCacheRowCard(
                item = app,
                onToggleSelect = { onToggleSelect(app.packageName) },
                showCheckbox = true
            )
        }
    }
}

@Composable
private fun CompactCacheStat(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceSecondary)
            .border(1.dp, if (highlight) palette.accent.copy(alpha = 0.55f) else palette.divider, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontSize = 8.5.sp,
                letterSpacing = 0.6.sp
            ),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlight) palette.accent else palette.textPrimary
        )
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (enabled) palette.instrumentOk else palette.accent)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
            onClick = onAction,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (enabled) palette.textPrimary else palette.accent
            )
        }
    }
}

@Composable
private fun AppCacheRowCard(
    item: AppCacheItem,
    onToggleSelect: () -> Unit,
    showCheckbox: Boolean
) {
    val palette = AeroThemeTokens.palette
    val context = LocalContext.current

    val cachedIcon = remember(item.packageName) { AppIconMemoryCache.get(item.packageName) }
    val iconBitmap by produceState<ImageBitmap?>(initialValue = cachedIcon, item.packageName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                AppIconMemoryCache.get(item.packageName) ?: runCatching {
                    val drawable = context.packageManager.getApplicationIcon(item.packageName)
                    drawableToImageBitmap(drawable).also { bmp ->
                        AppIconMemoryCache.put(item.packageName, bmp)
                    }
                }.getOrNull()
            }
        }
    }

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clear_cache_app_item"),
        cornerRadius = 14.dp,
        selected = item.isSelected && showCheckbox,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = onToggleSelect
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showCheckbox) {
                Checkbox(
                    checked = item.isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = palette.accent,
                        uncheckedColor = palette.textSecondary,
                        checkmarkColor = palette.background
                    )
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSecondary)
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = iconBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = item.appName,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Text(
                        text = item.appName.take(2).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textSecondary
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.isSelfApp) "${item.appName} (This App)" else item.appName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.packageName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = item.cacheBytes?.let { StorageRepository.formatBytes(it) } ?: "Unavailable",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = when {
                    item.cacheBytes == null -> palette.textSecondary
                    item.cacheBytes > 0L -> palette.accent
                    else -> palette.textPrimary
                }
            )
        }
    }
}

private object AppIconMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(128)
    fun get(packageName: String): ImageBitmap? = cache.get(packageName)
    fun put(packageName: String, bitmap: ImageBitmap) {
        cache.put(packageName, bitmap)
    }
}

private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
        return drawable.bitmap.asImageBitmap()
    }
    val w = drawable.intrinsicWidth.coerceIn(48, 96)
    val h = drawable.intrinsicHeight.coerceIn(48, 96)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp.asImageBitmap()
}
