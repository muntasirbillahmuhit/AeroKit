package com.example.aerokit.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.device.AnalyzedFileItem
import com.example.aerokit.device.AnalyzedFileType
import com.example.aerokit.device.FileSortDirection
import com.example.aerokit.device.FileSortField
import com.example.aerokit.device.StorageBreakdownItem
import com.example.aerokit.device.StorageOverview
import com.example.aerokit.device.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StorageUiState(
    val isLoading: Boolean = true,
    val overview: StorageOverview? = null,
    val breakdown: List<StorageBreakdownItem> = emptyList(),
    val appFiles: List<AnalyzedFileItem> = emptyList(),
    val safFiles: List<AnalyzedFileItem> = emptyList(),
    val displayedFiles: List<AnalyzedFileItem> = emptyList(),
    val cacheBytes: Long = 0L,
    val appInternalBytes: Long = 0L,
    val appExternalBytes: Long? = null,
    val selectedFolderName: String? = null,
    val sortField: FileSortField = FileSortField.SIZE,
    val sortDirection: FileSortDirection = FileSortDirection.DESCENDING,
    val typeFilter: AnalyzedFileType = AnalyzedFileType.ALL,
    val searchQuery: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class StorageViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(StorageUiState())
    val uiState: StateFlow<StorageUiState> = _uiState.asStateFlow()

    fun refresh(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val snapshot = withContext(Dispatchers.IO) {
                StorageRepository.loadAppStorageSnapshot(appContext)
            }
            _uiState.update { current ->
                val merged = current.safFiles + snapshot.files
                current.copy(
                    isLoading = false,
                    overview = snapshot.overview,
                    breakdown = snapshot.breakdown,
                    appFiles = snapshot.files,
                    displayedFiles = filterAndSort(
                        files = merged,
                        typeFilter = current.typeFilter,
                        sortField = current.sortField,
                        sortDirection = current.sortDirection,
                        searchQuery = current.searchQuery
                    ),
                    cacheBytes = snapshot.cacheBytes,
                    appInternalBytes = snapshot.appInternalBytes,
                    appExternalBytes = snapshot.appExternalBytes,
                    errorMessage = snapshot.errorMessage
                )
            }
        }
    }

    fun setSortField(field: FileSortField) {
        _uiState.update { current ->
            val nextDir = if (current.sortField == field) {
                if (current.sortDirection == FileSortDirection.DESCENDING) {
                    FileSortDirection.ASCENDING
                } else {
                    FileSortDirection.DESCENDING
                }
            } else {
                if (field == FileSortField.NAME) FileSortDirection.ASCENDING else FileSortDirection.DESCENDING
            }
            val merged = current.safFiles + current.appFiles
            current.copy(
                sortField = field,
                sortDirection = nextDir,
                displayedFiles = filterAndSort(
                    files = merged,
                    typeFilter = current.typeFilter,
                    sortField = field,
                    sortDirection = nextDir,
                    searchQuery = current.searchQuery
                )
            )
        }
    }

    fun toggleSortDirection() {
        _uiState.update { current ->
            val nextDir = if (current.sortDirection == FileSortDirection.DESCENDING) {
                FileSortDirection.ASCENDING
            } else {
                FileSortDirection.DESCENDING
            }
            val merged = current.safFiles + current.appFiles
            current.copy(
                sortDirection = nextDir,
                displayedFiles = filterAndSort(
                    files = merged,
                    typeFilter = current.typeFilter,
                    sortField = current.sortField,
                    sortDirection = nextDir,
                    searchQuery = current.searchQuery
                )
            )
        }
    }

    fun setTypeFilter(type: AnalyzedFileType) {
        _uiState.update { current ->
            val merged = current.safFiles + current.appFiles
            current.copy(
                typeFilter = type,
                displayedFiles = filterAndSort(
                    files = merged,
                    typeFilter = type,
                    sortField = current.sortField,
                    sortDirection = current.sortDirection,
                    searchQuery = current.searchQuery
                )
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            val merged = current.safFiles + current.appFiles
            current.copy(
                searchQuery = query,
                displayedFiles = filterAndSort(
                    files = merged,
                    typeFilter = current.typeFilter,
                    sortField = current.sortField,
                    sortDirection = current.sortDirection,
                    searchQuery = query
                )
            )
        }
    }

    fun clearSafSelection() {
        _uiState.update { current ->
            current.copy(
                safFiles = emptyList(),
                selectedFolderName = null,
                displayedFiles = filterAndSort(
                    files = current.appFiles,
                    typeFilter = current.typeFilter,
                    sortField = current.sortField,
                    sortDirection = current.sortDirection,
                    searchQuery = current.searchQuery
                ),
                statusMessage = "Cleared inspected SAF folder."
            )
        }
    }

    fun inspectSafFolder(context: Context, treeUri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null, errorMessage = null) }
            val (folderName, found) = withContext(Dispatchers.IO) {
                StorageRepository.inspectSafTree(appContext, treeUri)
            }
            _uiState.update { current ->
                val merged = found + current.appFiles
                current.copy(
                    isLoading = false,
                    safFiles = found,
                    selectedFolderName = folderName,
                    displayedFiles = filterAndSort(
                        files = merged,
                        typeFilter = current.typeFilter,
                        sortField = current.sortField,
                        sortDirection = current.sortDirection,
                        searchQuery = current.searchQuery
                    ),
                    statusMessage = "Loaded ${found.size} accessible files from \"$folderName\"."
                )
            }
        }
    }

    fun inspectPickedFile(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val picked = withContext(Dispatchers.IO) {
                StorageRepository.inspectPickedDocument(appContext, uri)
            } ?: return@launch
            _uiState.update { current ->
                val updatedSaf = (listOf(picked) + current.safFiles.filterNot { it.id == picked.id })
                val merged = updatedSaf + current.appFiles
                current.copy(
                    safFiles = updatedSaf,
                    displayedFiles = filterAndSort(
                        files = merged,
                        typeFilter = current.typeFilter,
                        sortField = current.sortField,
                        sortDirection = current.sortDirection,
                        searchQuery = current.searchQuery
                    ),
                    statusMessage = "Inspected \"${picked.name}\" (${StorageRepository.formatBytes(picked.sizeBytes)})."
                )
            }
        }
    }

    fun clearAppCacheConfirmed(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                StorageRepository.clearAppCache(appContext)
            }
            val snapshot = withContext(Dispatchers.IO) {
                StorageRepository.loadAppStorageSnapshot(appContext)
            }
            _uiState.update { current ->
                val merged = current.safFiles + snapshot.files
                current.copy(
                    overview = snapshot.overview,
                    breakdown = snapshot.breakdown,
                    appFiles = snapshot.files,
                    displayedFiles = filterAndSort(
                        files = merged,
                        typeFilter = current.typeFilter,
                        sortField = current.sortField,
                        sortDirection = current.sortDirection,
                        searchQuery = current.searchQuery
                    ),
                    cacheBytes = snapshot.cacheBytes,
                    appInternalBytes = snapshot.appInternalBytes,
                    appExternalBytes = snapshot.appExternalBytes,
                    statusMessage = if (freed > 0L) {
                        "Cleared ${StorageRepository.formatBytes(freed)} of app cache."
                    } else {
                        "App cache is already empty."
                    }
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun filterAndSort(
        files: List<AnalyzedFileItem>,
        typeFilter: AnalyzedFileType,
        sortField: FileSortField,
        sortDirection: FileSortDirection,
        searchQuery: String
    ): List<AnalyzedFileItem> {
        val sorted = StorageRepository.sortAndFilterFiles(
            files = files,
            typeFilter = typeFilter,
            sortField = sortField,
            sortDirection = sortDirection
        )
        val trimmed = searchQuery.trim()
        return if (trimmed.isEmpty()) {
            sorted
        } else {
            sorted.filter {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.locationLabel.contains(trimmed, ignoreCase = true)
            }
        }
    }
}
