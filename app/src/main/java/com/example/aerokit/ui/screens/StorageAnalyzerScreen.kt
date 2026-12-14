package com.example.aerokit.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.device.AnalyzedFileItem
import com.example.aerokit.device.AnalyzedFileType
import com.example.aerokit.device.FileSortDirection
import com.example.aerokit.device.FileSortField
import com.example.aerokit.device.StorageOverview
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import com.example.aerokit.viewmodel.StorageViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StorageAnalyzerScreen(
    onBackClick: () -> Unit,
    viewModel: StorageViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    var showClearCacheConfirm by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.inspectSafFolder(context, treeUri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { docUri ->
        if (docUri != null) {
            viewModel.inspectPickedFile(context, docUri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refresh(context)
    }

    if (showClearCacheConfirm) {
        AeroDialog(onDismissRequest = { showClearCacheConfirm = false }) {
            Text(
                text = "Clear App Cache?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This will permanently delete ${StorageRepository.formatBytes(uiState.cacheBytes)} of temporary files inside AeroKit's cache directories. Your personal files and saved data will not be touched.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearCacheConfirm = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearCacheConfirm = false
                        viewModel.clearAppCacheConfirmed(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear Cache")
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Storage Analyzer",
        subtitle = "Volume stats, app breakdown & SAF file inspector",
        tool = AeroTool.STORAGE_ANALYZER,
        toolId = "storage_analyzer",
        onBackClick = onBackClick
    ) {
        if (uiState.statusMessage != null) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearStatusMessage() }) {
                            Text("Dismiss", color = palette.accent)
                        }
                    }
                }
            }
        }

        if (uiState.errorMessage != null) {
            item {
                AeroInfoNoticeCard(
                    text = uiState.errorMessage ?: "Storage information unavailable",
                    isError = true
                )
            }
        }

        // 1. Storage Overview Card
        item {
            StorageOverviewCard(
                overview = uiState.overview,
                isLoading = uiState.isLoading,
                onRefresh = { viewModel.refresh(context) }
            )
        }

        // 2. Storage Space Breakdown + Cache Management
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroSectionHeader(
                    title = "Storage Breakdown",
                    trailing = {
                        Text(
                            text = "SCOPED ACCESS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = palette.textSecondary
                        )
                    }
                )
                AeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("storage_breakdown_card"),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (uiState.breakdown.isEmpty() && !uiState.isLoading) {
                            Text(
                                text = "Storage breakdown is unavailable on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        } else {
                            uiState.breakdown.forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = entry.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = entry.bytes?.let { StorageRepository.formatBytes(it) }
                                            ?: "Not available",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AeroMonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (entry.isAccessible) palette.textPrimary else palette.textSecondary
                                    )
                                }
                                if (idx < uiState.breakdown.lastIndex) {
                                    AeroDivider()
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        AeroSecondaryButton(
                            onClick = { showClearCacheConfirm = true },
                            enabled = uiState.cacheBytes > 0L,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("storage_clear_cache_button")
                        ) {
                            Icon(
                                imageVector = AeroVectors.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (uiState.cacheBytes > 0L) {
                                    "Clear App Cache (${StorageRepository.formatBytes(uiState.cacheBytes)})"
                                } else {
                                    "App Cache Empty"
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. Android Scoped Storage & SAF Folder Picker Card
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "FOLDER & DOCUMENT INSPECTION (SAF)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    Text(
                        text = "Android scoped storage protects other apps' private directories. AeroKit inspects internal volume stats and its own app storage directly, and uses the system Storage Access Framework when you choose external folders or documents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    if (uiState.selectedFolderName != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "ACTIVE: ${uiState.selectedFolderName} (${uiState.safFiles.size} files)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("storage_pick_folder_button")
                        ) {
                            Text("Select Folder")
                        }
                        AeroSecondaryButton(
                            onClick = { documentPickerLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("storage_pick_file_button")
                        ) {
                            Text("Inspect File")
                        }
                    }
                }
            }
        }

        // 4. File Inspector Filters & Sorting
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AeroSectionHeader(
                    title = "Accessible Files",
                    count = "${uiState.displayedFiles.size}",
                    trailing = {
                        TextButton(
                            onClick = { viewModel.toggleSortDirection() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("storage_sort_direction_button")
                        ) {
                            Text(
                                text = if (uiState.sortDirection == FileSortDirection.DESCENDING) {
                                    "ORDER: DESC ↓"
                                } else {
                                    "ORDER: ASC ↑"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.accent
                            )
                        }
                    }
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FileSortField.entries, key = { "sort_${it.name}" }) { field ->
                        AeroChip(
                            label = "Sort: ${field.label}",
                            selected = uiState.sortField == field,
                            onClick = { viewModel.setSortField(field) },
                            modifier = Modifier.testTag("storage_sort_${field.name.lowercase()}")
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AnalyzedFileType.entries, key = { "type_${it.name}" }) { type ->
                        AeroChip(
                            label = type.label,
                            selected = uiState.typeFilter == type,
                            onClick = { viewModel.setTypeFilter(type) },
                            modifier = Modifier.testTag("storage_filter_${type.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (uiState.displayedFiles.isEmpty()) {
            item {
                AeroEmptyState(
                    icon = AeroVectors.StorageAnalyzer,
                    title = "No accessible files in current view",
                    message = if (uiState.typeFilter != AnalyzedFileType.ALL) {
                        "Try switching back to All file types or choose a folder via Select Folder."
                    } else {
                        "App directories are currently empty. Tap Select Folder to analyze external directories via Android SAF."
                    },
                    modifier = Modifier.testTag("storage_empty_files")
                )
            }
        } else {
            items(
                items = uiState.displayedFiles,
                key = { it.id }
            ) { file ->
                AnalyzedFileRowCard(file = file)
            }
        }
    }
}

@Composable
private fun StorageOverviewCard(
    overview: StorageOverview?,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val reducedMotion = LocalAeroReducedMotion.current
    val targetProgress = overview?.usageFraction ?: 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 420),
        label = "storage_usage_progress"
    )

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_overview_card"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "INTERNAL STORAGE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    Text(
                        text = overview?.let { "${it.usagePercent}% Used" }
                            ?: if (isLoading) "Analyzing..." else "Unavailable",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = AeroMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("storage_usage_percent")
                    )
                }

                AeroSecondaryButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("storage_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                    } else {
                        Icon(
                            imageVector = AeroVectors.Refresh,
                            contentDescription = "Refresh storage",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh")
                }
            }

            // Visual Storage Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.divider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(if ((overview?.usagePercent ?: 0) >= 85) palette.accent else palette.textPrimary)
                )
            }

            if (overview != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AeroStatBox(
                        label = "Total",
                        value = StorageRepository.formatBytes(overview.totalBytes),
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Used",
                        value = StorageRepository.formatBytes(overview.usedBytes),
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Available",
                        value = StorageRepository.formatBytes(overview.availableBytes),
                        highlightAccent = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyzedFileRowCard(file: AnalyzedFileItem) {
    val palette = AeroThemeTokens.palette
    val dateText = remember(file.lastModifiedMillis) {
        if (file.lastModifiedMillis <= 0L) {
            "Unknown date"
        } else {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(file.lastModifiedMillis))
        }
    }

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_file_item"),
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSecondary)
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = file.fileType.label.take(3).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = AeroMonoFontFamily
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${file.locationLabel} · $dateText",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = StorageRepository.formatBytes(file.sizeBytes),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AeroMonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
        }
    }
}
