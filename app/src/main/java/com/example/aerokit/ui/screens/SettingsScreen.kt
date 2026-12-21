package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.permissions.AeroPermissionStatus
import com.example.aerokit.permissions.PermissionIconType
import com.example.aerokit.permissions.SmartPermissionManager
import com.example.aerokit.ui.components.AeroBadgePill
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroTabHeader
import com.example.aerokit.ui.components.LocalPermissionNavigator
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeSwitcherCard
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.util.findHostActivity

@Composable
fun SettingsScreen(
    onOpenHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var showAboutDialog by remember { mutableStateOf(false) }
    var showClearFavoritesDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val permissionNavigator = LocalPermissionNavigator.current
    val activity = remember(context) { context.findHostActivity() }
    val permRefreshVersion by SmartPermissionManager.refreshVersionFlow.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
        RecentToolsRepository.ensureLoaded(context)
        SpeedTestHistoryRepository.ensureLoaded(context)
        SmartPermissionManager.ensureLoaded(context)
    }

    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val recentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()
    val speedRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()
    val permissionSnapshots = remember(context, activity, permRefreshVersion) {
        SmartPermissionManager.getAllPermissionSnapshots(context, activity)
    }

    if (showAboutDialog) {
        AeroDialog(onDismissRequest = { showAboutDialog = false }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AeroToolIcon(tool = AeroTool.TOOLBOX, size = 44.dp, cornerRadius = 12.dp)
                Column {
                    Text(
                        text = "AeroKit",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "VERSION 1.0.0",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Includes ${ToolRegistry.tools.size} offline-ready utilities across ${ToolRegistry.categories.size} categories engineered in monochrome industrial style.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            AeroPrimaryButton(
                onClick = { showAboutDialog = false },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close")
            }
        }
    }

    if (showClearFavoritesDialog) {
        AeroDialog(onDismissRequest = { showClearFavoritesDialog = false }) {
            Text(
                text = "Clear Pinned Favorites?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This removes all ${favoriteIds.size} pinned favorite tools from local preferences.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearFavoritesDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearFavoritesDialog = false
                        FavoritesRepository.clearAll(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear")
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AeroDialog(onDismissRequest = { showClearHistoryDialog = false }) {
            Text(
                text = "Clear Activity History?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This clears ${recentEntries.size} recent tool logs and ${speedRecords.size} speed test records.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearHistoryDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearHistoryDialog = false
                        RecentToolsRepository.clearHistory(context)
                        SpeedTestHistoryRepository.clearHistory(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            AeroTabHeader(
                title = "Settings",
                subtitle = "SYSTEM & APPEARANCE"
            )
        }

        item(key = "settings_appearance_header") {
            AeroSectionHeader(title = "Appearance", showAccentDot = true)
        }

        item(key = "settings_theme_card") {
            AeroThemeSwitcherCard()
        }

        item(key = "settings_data_header") {
            AeroSectionHeader(title = "Data & History")
        }

        item(key = "settings_data_card") {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenHistory)
                            .padding(vertical = 4.dp)
                            .testTag("settings_open_history"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AeroToolIcon(tool = AeroTool.HISTORY, size = 38.dp, cornerRadius = 11.dp)
                            Column {
                                Text(
                                    text = "Activity History",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (recentEntries.isEmpty() && speedRecords.isEmpty()) {
                                        "View recent tools and speed runs"
                                    } else {
                                        "${recentEntries.size} recent · ${speedRecords.size} speed runs"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = AeroVectors.ChevronRight,
                            contentDescription = "Open History",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AeroDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pinned Favorites",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${favoriteIds.size} saved ${if (favoriteIds.size == 1) "tool" else "tools"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        AeroSecondaryButton(
                            onClick = { showClearFavoritesDialog = true },
                            enabled = favoriteIds.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_clear_favorites_button")
                        ) {
                            Text("Clear")
                        }
                    }

                    AeroDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clear History Data",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${recentEntries.size} recent · ${speedRecords.size} speed runs",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        AeroSecondaryButton(
                            onClick = { showClearHistoryDialog = true },
                            enabled = recentEntries.isNotEmpty() || speedRecords.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_clear_history_button")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        item(key = "settings_permissions_header") {
            AeroSectionHeader(
                title = "Permissions",
                count = "${permissionSnapshots.count { it.isGrantedOrNotRequired }}/${permissionSnapshots.size}",
                leadingIcon = AeroVectors.Shield,
                showAccentDot = true
            )
        }

        item(key = "settings_permissions_card") {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    permissionSnapshots.forEachIndexed { index, snap ->
                        if (index > 0) AeroDivider()
                        val req = snap.requirement
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    when (snap.status) {
                                        AeroPermissionStatus.NOT_REQUIRED,
                                        AeroPermissionStatus.GRANTED,
                                        AeroPermissionStatus.PERMANENTLY_DENIED -> {
                                            if (permissionNavigator != null) {
                                                permissionNavigator.openAppSettings()
                                            } else {
                                                SmartPermissionManager.openAppSettings(context)
                                            }
                                        }
                                        AeroPermissionStatus.NOT_REQUESTED,
                                        AeroPermissionStatus.DENIED_RETRYABLE -> {
                                            if (req.id == SmartPermissionManager.KEY_NOTIFICATIONS) {
                                                permissionNavigator?.requestNotifications?.invoke()
                                            } else {
                                                permissionNavigator?.requestRequirement?.invoke(req, null)
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = 4.dp)
                                .testTag("settings_permission_${req.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(palette.surfaceSecondary)
                                        .border(1.dp, palette.divider, RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = permissionIconFor(req.iconType),
                                        contentDescription = "${req.toolDisplayName} permission",
                                        tint = if (snap.isGrantedOrNotRequired) palette.textPrimary else palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = req.toolDisplayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = when (snap.status) {
                                            AeroPermissionStatus.NOT_REQUIRED -> "Managed by Android version"
                                            AeroPermissionStatus.GRANTED -> "Active · Tap to manage in Settings"
                                            AeroPermissionStatus.NOT_REQUESTED -> "Asked on first use · Tap to allow"
                                            AeroPermissionStatus.DENIED_RETRYABLE -> "Denied · Tap to request again"
                                            AeroPermissionStatus.PERMANENTLY_DENIED -> "Blocked · Tap to open App Settings"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            AeroBadgePill(
                                label = snap.statusBadgeLabel,
                                highlighted = !snap.isGrantedOrNotRequired
                            )
                        }
                    }

                    AeroDivider()

                    AeroSecondaryButton(
                        onClick = {
                            if (permissionNavigator != null) {
                                permissionNavigator.openAppSettings()
                            } else {
                                SmartPermissionManager.openAppSettings(context)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_app_permissions_button")
                    ) {
                        Text("Open Android App Permissions")
                    }
                }
            }
        }

        item(key = "settings_app_header") {
            AeroSectionHeader(title = "Application")
        }

        item(key = "settings_about_card") {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                onClick = { showAboutDialog = true },
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AeroToolIcon(tool = AeroTool.DEVICE_INFO, size = 40.dp, cornerRadius = 12.dp)
                        Column {
                            Text(
                                text = "About AeroKit",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${ToolRegistry.tools.size} tools · ${ToolRegistry.categories.size} categories",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceSecondary)
                            .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "v1.0.0",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun permissionIconFor(type: PermissionIconType): androidx.compose.ui.graphics.vector.ImageVector = when (type) {
    PermissionIconType.NOTIFICATIONS -> AeroVectors.Bell
    PermissionIconType.CAMERA -> AeroVectors.Camera
    PermissionIconType.MICROPHONE -> AeroVectors.Mic
    PermissionIconType.WIFI_LOCATION -> AeroVectors.WifiAnalyzer
}

