package com.example.aerokit.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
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
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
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
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    var showClearCacheConfirm by remember { mutableStateOf(false) }
    var selectedFileForDetail by remember { mutableStateOf<AnalyzedFileItem?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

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

    val allFiles = remember(uiState.appFiles, uiState.safFiles) {
        uiState.safFiles + uiState.appFiles
    }
    val maxFileSizeBytes = remember(uiState.displayedFiles) {
        uiState.displayedFiles.maxOfOrNull { it.sizeBytes }?.coerceAtLeast(1L) ?: 1L
    }
    val appAccessibleBytes = uiState.appInternalBytes + uiState.cacheBytes + (uiState.appExternalBytes ?: 0L)

    if (showClearCacheConfirm) {
        AeroDialog(onDismissRequest = { showClearCacheConfirm = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Clear App Cache?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = "This permanently deletes ${StorageRepository.formatBytes(uiState.cacheBytes)} of temporary files inside AeroKit's cache directories. Your personal files and saved data remain untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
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
                            AeroHaptics.click(context)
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
    }

    selectedFileForDetail?.let { file ->
        AnalyzedFileDetailDialog(
            file = file,
            onCopyName = { name ->
                clipboard.setText(AnnotatedString(name))
                copiedNotice = "Copied \"$name\" to clipboard."
                selectedFileForDetail = null
            },
            onDismiss = { selectedFileForDetail = null }
        )
    }

    ToolScreenScaffold(
        title = "Storage Analyzer",
        subtitle = "VOLUME TELEMETRY // SAF INSPECTOR",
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
        val activeStatus = copiedNotice ?: uiState.statusMessage
        if (activeStatus != null) {
            item {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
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
                                text = activeStatus,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    copiedNotice = null
                                    viewModel.clearStatusMessage()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Dismiss", color = palette.accent)
                            }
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

        // 2. Real-data File Composition Distribution Bar & Interactive Legend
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

        // 3. 2x2 Directory Telemetry Matrix + Cache Action
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroSectionHeader(
                    title = "Directory Matrix",
                    showAccentDot = uiState.cacheBytes > 0L,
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
                StorageDirectoryMatrixCard(
                    cacheBytes = uiState.cacheBytes,
                    appInternalBytes = uiState.appInternalBytes,
                    appExternalBytes = uiState.appExternalBytes,
                    availableBytes = uiState.overview?.availableBytes,
                    onClearCacheClick = { showClearCacheConfirm = true }
                )
            }
        }

        // 4. SAF External Folder & Document Inspection Deck
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SAF FOLDER & FILE INSPECTOR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Text(
                            text = "ZERO-PERM",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.accent
                        )
                    }

                    Text(
                        text = "Android scoped storage isolates other apps' private directories. Select any external folder or document using the system picker to inspect sizes and types privately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )

                    if (uiState.selectedFolderName != null || uiState.safFiles.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                )
                                Text(
                                    text = "${uiState.selectedFolderName ?: "Picked Documents"} · ${uiState.safFiles.size} files",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.clearSafSelection() },
                                modifier = Modifier.testTag("storage_clear_saf_button")
                            ) {
                                Icon(
                                    imageVector = AeroVectors.Close,
                                    contentDescription = "Clear inspected folder",
                                    modifier = Modifier.size(16.dp),
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            useAccent = true,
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

        // 5. File Explorer Controls: Search + Sort + Filter Chips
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
                                    "DESC ↓"
                                } else {
                                    "ASC ↑"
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

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = {
                        Text(
                            text = "Filter by file name or folder...",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AeroVectors.Search,
                            contentDescription = "Search files",
                            modifier = Modifier.size(18.dp),
                            tint = palette.textSecondary
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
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
                        .testTag("storage_search_input")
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
                    title = "No matching files",
                    message = when {
                        uiState.searchQuery.isNotBlank() ->
                            "No files match \"${uiState.searchQuery.trim()}\". Clear the search query to view all accessible files."
                        uiState.typeFilter != AnalyzedFileType.ALL ->
                            "Try switching back to All categories or select an external folder via SAF."
                        else ->
                            "AeroKit's sandbox directories are currently empty. Tap Select Folder above to inspect external storage."
                    },
                    modifier = Modifier.testTag("storage_empty_files")
                )
            }
        } else {
            items(
                items = uiState.displayedFiles,
                key = { it.id }
            ) { file ->
                val relativeWeight = (file.sizeBytes.toFloat() / maxFileSizeBytes.toFloat()).coerceIn(0.02f, 1f)
                AnalyzedFileRowCard(
                    file = file,
                    relativeSizeFraction = relativeWeight,
                    onClick = { selectedFileForDetail = file }
                )
            }
        }
    }
}

@Composable
private fun AnalyzedFileRowCard(
    file: AnalyzedFileItem,
    relativeSizeFraction: Float,
    onClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val swatch = categorySwatchColor(file.fileType)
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(swatch.copy(alpha = 0.12f))
                        .border(1.dp, swatch.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = file.fileType.label.take(3).uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = AeroMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = if (file.fileType == AnalyzedFileType.MEDIA) palette.accent else palette.textPrimary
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
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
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

            // Proportional visual size bar relative to the largest file in current view
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.divider.copy(alpha = 0.6f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(relativeSizeFraction)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(swatch)
                )
            }
        }
    }
}
