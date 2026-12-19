package com.example.aerokit.features.cache.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.features.cache.data.CacheAnalysisRepository
import com.example.aerokit.features.cache.data.CacheScreenTab
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.screens.AeroInfoNoticeCard
import com.example.aerokit.ui.screens.ToolScreenScaffold
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun ClearCacheScreen(
    onBackClick: () -> Unit,
    viewModel: ClearCacheViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val historySessions by viewModel.historySessions.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    var expandedSessionId by remember { mutableStateOf<Long?>(null) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.activeTab != CacheScreenTab.OVERVIEW) {
        viewModel.selectTab(CacheScreenTab.OVERVIEW)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshPermissionsAndDock(context)
        if (!uiState.hasAnalyzedOnce) {
            viewModel.analyzeCache(context)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndDock(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun launchSettingsSafely(intent: android.content.Intent, errorMessage: String) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.showErrorNotice(errorMessage)
        }
    }

    if (uiState.showAccessibilityDisclosure) {
        AeroDialog(onDismissRequest = { viewModel.setShowAccessibilityDisclosure(false) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Accessibility Service Disclosure",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = "AeroKit Clear Cache Assistant uses the Android AccessibilityService API only when you explicitly start a cleaning session. It reads button labels inside supported Android Settings screens solely to open Storage settings and tap Clear Cache.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Text(
                    text = "Safety guarantee: AeroKit NEVER clicks Clear Data, Clear Storage, Uninstall, or Force Stop, never reads personal content inside apps, and never collects or transmits any data off your device.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroSecondaryButton(
                        onClick = { viewModel.setShowAccessibilityDisclosure(false) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Not Now")
                    }
                    AeroPrimaryButton(
                        onClick = {
                            viewModel.setShowAccessibilityDisclosure(false)
                            launchSettingsSafely(
                                CacheAnalysisRepository.buildAccessibilitySettingsIntent(),
                                "Unable to open Accessibility Settings on this device."
                            )
                        },
                        useAccent = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("clear_cache_a11y_disclosure_confirm")
                    ) {
                        Text("Continue")
                    }
                }
            }
        }
    }

    if (uiState.showOverlayDisclosure) {
        AeroDialog(onDismissRequest = { viewModel.setShowOverlayDisclosure(false) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Display Over Other Apps",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = "The optional Floating Dock requires Android's overlay permission solely to display a small draggable CACHE shortcut pill. You can disable it anytime from this screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroSecondaryButton(
                        onClick = { viewModel.setShowOverlayDisclosure(false) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    AeroPrimaryButton(
                        onClick = {
                            viewModel.setShowOverlayDisclosure(false)
                            launchSettingsSafely(
                                CacheAnalysisRepository.buildOverlayPermissionIntent(context),
                                "Unable to open Overlay Permission settings on this device."
                            )
                        },
                        useAccent = true,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Allow Overlay")
                    }
                }
            }
        }
    }

    if (showClearHistoryConfirm) {
        AeroDialog(onDismissRequest = { showClearHistoryConfirm = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Clear All History?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = "This permanently removes all ${historySessions.size} saved cleaning sessions from the local Room database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroSecondaryButton(
                        onClick = { showClearHistoryConfirm = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    AeroPrimaryButton(
                        onClick = {
                            showClearHistoryConfirm = false
                            viewModel.clearAllHistory()
                        },
                        useAccent = true,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear")
                    }
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Clear Cache",
        subtitle = "APP CACHE MANAGER // ROOM HISTORY",
        tool = AeroTool.CLEAR_CACHE,
        toolId = "clear_cache",
        onBackClick = onBackClick,
        topBarActions = {
            AeroActionIcon(
                vector = AeroVectors.Refresh,
                contentDescription = "Analyze installed app caches",
                onClick = {
                    AeroHaptics.click(context)
                    viewModel.analyzeCache(context)
                }
            )
        }
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CacheScreenTab.entries, key = { it.name }) { tab ->
                    val countSuffix = when (tab) {
                        CacheScreenTab.APPS -> if (uiState.apps.isNotEmpty()) " (${uiState.apps.size})" else ""
                        CacheScreenTab.HISTORY -> if (historySessions.isNotEmpty()) " (${historySessions.size})" else ""
                        else -> ""
                    }
                    AeroChip(
                        label = "${tab.label}$countSuffix",
                        selected = uiState.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier.testTag("clear_cache_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        uiState.noticeMessage?.let { msg ->
            item {
                if (uiState.noticeIsError) {
                    AeroInfoNoticeCard(text = msg, isError = true)
                } else {
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        borderColor = palette.divider,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { viewModel.dismissNotice() },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("OK", color = palette.accent)
                            }
                        }
                    }
                }
            }
        }

        when (uiState.activeTab) {
            CacheScreenTab.OVERVIEW -> clearCacheOverviewItems(
                uiState = uiState,
                onAnalyzeClick = { viewModel.analyzeCache(context) },
                onCleanSelectedClick = { viewModel.startCleanSelected(context) },
                onAutoCleanClick = { viewModel.startAutoClean(context) },
                onOpenHistoryClick = { viewModel.selectTab(CacheScreenTab.HISTORY) },
                onOpenAppsClick = { viewModel.selectTab(CacheScreenTab.APPS) },
                onRequestAccessibilityClick = { viewModel.setShowAccessibilityDisclosure(true) },
                onRequestUsageAccessClick = {
                    launchSettingsSafely(
                        CacheAnalysisRepository.buildUsageAccessIntent(),
                        "Unable to open Usage Access settings on this device."
                    )
                },
                onToggleFloatingDock = { enable -> viewModel.toggleFloatingDock(context, enable) }
            )
            CacheScreenTab.APPS -> clearCacheAppListItems(
                uiState = uiState,
                onSearchChange = { viewModel.updateSearchQuery(it) },
                onToggleSelect = { viewModel.toggleAppSelection(it) },
                onSelectAll = { viewModel.selectAllApps() },
                onDeselectAll = { viewModel.deselectAllApps() },
                onCleanSelected = { viewModel.startCleanSelected(context) },
                onAnalyzeClick = { viewModel.analyzeCache(context) }
            )
            CacheScreenTab.PROGRESS -> clearCacheProgressItems(
                progress = uiState.progress,
                onCancelClick = { viewModel.cancelCleaning() },
                onRetryFailedClick = { viewModel.retryFailedApps(context) },
                onOpenAppInfo = { pkg ->
                    launchSettingsSafely(
                        CacheAnalysisRepository.buildAppInfoIntent(pkg),
                        "Unable to open App Info for $pkg."
                    )
                }
            )
            CacheScreenTab.HISTORY -> clearCacheHistoryItems(
                sessions = historySessions,
                expandedSessionId = expandedSessionId,
                onToggleExpand = { id ->
                    expandedSessionId = if (expandedSessionId == id) null else id
                },
                onDeleteSession = { viewModel.deleteHistorySession(it) },
                onClearAllClick = { showClearHistoryConfirm = true }
            )
        }
    }
}
