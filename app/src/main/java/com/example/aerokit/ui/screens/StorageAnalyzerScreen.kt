package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.viewmodel.StorageViewModel

@Composable
fun StorageAnalyzerScreen(
    onBackClick: () -> Unit,
    viewModel: StorageViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    LaunchedEffect(Unit) {
        viewModel.refresh(context)
    }

    val allFiles = remember(uiState.appFiles, uiState.safFiles) {
        uiState.safFiles + uiState.appFiles
    }
    val appAccessibleBytes = uiState.appInternalBytes + uiState.cacheBytes + (uiState.appExternalBytes ?: 0L)

    ToolScreenScaffold(
        title = "Storage Analyzer",
        subtitle = "VOLUME TELEMETRY // FILE COMPOSITION",
        tool = AeroTool.STORAGE_ANALYZER,
        toolId = "storage_analyzer",
        onBackClick = onBackClick,
        topBarActions = {
            AeroActionIcon(
                vector = AeroVectors.Refresh,
                contentDescription = "Refresh storage telemetry",
                onClick = {
                    AeroHaptics.click(context)
                    viewModel.refresh(context)
                }
            )
        }
    ) {
        uiState.statusMessage?.let { msg ->
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.clearStatusMessage() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Dismiss", color = palette.accent)
                        }
                    }
                }
            }
        }

        if (uiState.errorMessage != null) {
            item {
                AeroInfoNoticeCard(
                    text = uiState.errorMessage ?: "Storage information unavailable.",
                    isError = true
                )
            }
        }

        // 1. Asymmetric Radial Capacity Hero Gauge
        item {
            StorageCapacityHeroCard(
                overview = uiState.overview,
                appAccessibleBytes = appAccessibleBytes,
                isLoading = uiState.isLoading,
                onRefresh = {
                    AeroHaptics.click(context)
                    viewModel.refresh(context)
                }
            )
        }

        // 2. Real-data File Composition Distribution Bar & Legend
        item {
            StorageCategoryMapCard(
                allFiles = allFiles,
                activeFilter = uiState.typeFilter,
                onSelectCategory = { type ->
                    AeroHaptics.tick(context)
                    viewModel.setTypeFilter(type)
                }
            )
        }
    }
}
