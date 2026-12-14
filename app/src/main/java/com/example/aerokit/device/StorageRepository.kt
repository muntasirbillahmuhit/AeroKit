package com.example.aerokit.device

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale

enum class AnalyzedFileType(val label: String) {
    ALL("All"),
    DOCUMENT("Documents"),
    IMAGE("Images"),
    MEDIA("Audio/Video"),
    ARCHIVE("Archives"),
    OTHER("Other")
}

enum class FileSortField(val label: String) {
    SIZE("Size"),
    NAME("Name"),
    DATE("Date")
}

enum class FileSortDirection {
    DESCENDING,
    ASCENDING
}

data class StorageOverview(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long
) {
    val usageFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    val usagePercent: Int
        get() = (usageFraction * 100f).toInt().coerceIn(0, 100)
}

data class StorageBreakdownItem(
    val id: String,
    val label: String,
    val subtitle: String,
    val bytes: Long?,
    val isAccessible: Boolean
)

data class AnalyzedFileItem(
    val id: String,
    val name: String,
    val locationLabel: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val mimeType: String?,
    val fileType: AnalyzedFileType,
    val isSafItem: Boolean
)

data class StorageSnapshot(
    val overview: StorageOverview?,
    val breakdown: List<StorageBreakdownItem>,
    val files: List<AnalyzedFileItem>,
    val cacheBytes: Long,
    val appInternalBytes: Long,
    val appExternalBytes: Long?,
    val errorMessage: String? = null
)

object StorageRepository {

    private const val MAX_DISCOVERED_FILES = 350

    fun loadAppStorageSnapshot(context: Context): StorageSnapshot {
        return try {
            val overview = readInternalVolumeOverview()

            val internalFilesDir = context.filesDir
            val internalCacheDir = context.cacheDir
            val externalFilesDir = try {
                context.getExternalFilesDir(null)
            } catch (_: Exception) {
                null
            }
            val externalCacheDir = try {
                context.externalCacheDir
            } catch (_: Exception) {
                null
            }

            val collectedFiles = mutableListOf<AnalyzedFileItem>()
            val internalFilesBytes = scanDirectory(
                root = internalFilesDir,
                locationLabel = "App Internal",
                output = collectedFiles
            )
            val internalCacheBytes = scanDirectory(
                root = internalCacheDir,
                locationLabel = "Internal Cache",
                output = collectedFiles
            )
            val externalFilesBytes = externalFilesDir?.let {
                scanDirectory(
                    root = it,
                    locationLabel = "App External",
                    output = collectedFiles
                )
            }
            val externalCacheBytes = externalCacheDir?.let {
                scanDirectory(
                    root = it,
                    locationLabel = "External Cache",
                    output = collectedFiles
                )
            } ?: 0L

            val totalCacheBytes = internalCacheBytes + externalCacheBytes
            val totalAppAccessibleBytes = internalFilesBytes + totalCacheBytes + (externalFilesBytes ?: 0L)

            val breakdown = buildList {
                if (overview != null) {
                    add(
                        StorageBreakdownItem(
                            id = "internal_used",
                            label = "Internal Storage Used",
                            subtitle = "OS, apps & user files on data partition",
                            bytes = overview.usedBytes,
                            isAccessible = true
                        )
                    )
                    add(
                        StorageBreakdownItem(
                            id = "internal_available",
                            label = "Available Storage",
                            subtitle = "Free space on internal volume",
                            bytes = overview.availableBytes,
                            isAccessible = true
                        )
                    )
                }
                add(
                    StorageBreakdownItem(
                        id = "app_accessible",
                        label = "App-Accessible Storage",
                        subtitle = "AeroKit internal & app-specific external files",
                        bytes = totalAppAccessibleBytes,
                        isAccessible = true
                    )
                )
                add(
                    StorageBreakdownItem(
                        id = "app_external",
                        label = "App-Specific External Storage",
                        subtitle = if (externalFilesDir != null) "Scoped external app directory" else "Not mounted on this device",
                        bytes = externalFilesBytes,
                        isAccessible = externalFilesDir != null
                    )
                )
                add(
                    StorageBreakdownItem(
                        id = "app_cache",
                        label = "App Cache Directory",
                        subtitle = "Temporary files inside AeroKit cache",
                        bytes = totalCacheBytes,
                        isAccessible = true
                    )
                )
            }

            StorageSnapshot(
                overview = overview,
                breakdown = breakdown,
                files = collectedFiles,
                cacheBytes = totalCacheBytes,
                appInternalBytes = internalFilesBytes,
                appExternalBytes = externalFilesBytes
            )
        } catch (e: Exception) {
            StorageSnapshot(
                overview = null,
                breakdown = emptyList(),
                files = emptyList(),
                cacheBytes = 0L,
                appInternalBytes = 0L,
                appExternalBytes = null,
                errorMessage = e.message ?: "Unable to read storage statistics."
            )
        }
    }

    internal fun readInternalVolumeOverview(): StorageOverview? {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val blockSize = stat.blockSizeLong
            val totalBlocks = stat.blockCountLong
            val availableBlocks = stat.availableBlocksLong
            val totalBytes = (totalBlocks * blockSize).coerceAtLeast(0L)
            val availableBytes = (availableBlocks * blockSize).coerceAtLeast(0L).coerceAtMost(totalBytes)
            val usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L)
            if (totalBytes <= 0L) return null
            StorageOverview(
                totalBytes = totalBytes,
                usedBytes = usedBytes,
                availableBytes = availableBytes
            )
        } catch (_: Exception) {
            null
        }
    }

    fun inspectSafTree(context: Context, treeUri: Uri): Pair<String, List<AnalyzedFileItem>> {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = resolveTreeTitle(context, treeUri, rootDocId)
        val results = mutableListOf<AnalyzedFileItem>()

        fun walk(parentDocId: String, depth: Int) {
            if (depth > 3 || results.size >= MAX_DISCOVERED_FILES) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            try {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && results.size < MAX_DISCOVERED_FILES) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                        if (docId.isNullOrBlank() || name.isNullOrBlank()) continue

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            walk(docId, depth + 1)
                        } else {
                            results.add(
                                AnalyzedFileItem(
                                    id = "saf_${docId.hashCode()}_${results.size}",
                                    name = name,
                                    locationLabel = rootName,
                                    sizeBytes = size.coerceAtLeast(0L),
                                    lastModifiedMillis = mod.coerceAtLeast(0L),
                                    mimeType = mime,
                                    fileType = classifyFileType(name, mime),
                                    isSafItem = true
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        walk(rootDocId, 0)
        return rootName to results
    }

    fun inspectPickedDocument(context: Context, uri: Uri): AnalyzedFileItem? {
        return try {
            val resolver = context.contentResolver
            var displayName: String? = null
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            val safeName = displayName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "Selected Document"
            val mime = resolver.getType(uri)
            AnalyzedFileItem(
                id = "doc_${uri.toString().hashCode()}",
                name = safeName,
                locationLabel = "Picked Document",
                sizeBytes = sizeBytes.coerceAtLeast(0L),
                lastModifiedMillis = System.currentTimeMillis(),
                mimeType = mime,
                fileType = classifyFileType(safeName, mime),
                isSafItem = true
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearAppCache(context: Context): Long {
        var cleared = 0L
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
            cleared += deleteDirectoryChildren(dir)
        }
        return cleared
    }

    fun sortAndFilterFiles(
        files: List<AnalyzedFileItem>,
        typeFilter: AnalyzedFileType,
        sortField: FileSortField,
        sortDirection: FileSortDirection
    ): List<AnalyzedFileItem> {
        val filtered = if (typeFilter == AnalyzedFileType.ALL) {
            files
        } else {
            files.filter { it.fileType == typeFilter }
        }

        val comparator = when (sortField) {
            FileSortField.SIZE -> compareBy<AnalyzedFileItem> { it.sizeBytes }.thenBy { it.name.lowercase(Locale.US) }
            FileSortField.NAME -> compareBy<AnalyzedFileItem> { it.name.lowercase(Locale.US) }
            FileSortField.DATE -> compareBy<AnalyzedFileItem> { it.lastModifiedMillis }.thenBy { it.name.lowercase(Locale.US) }
        }

        return if (sortDirection == FileSortDirection.DESCENDING) {
            filtered.sortedWith(comparator.reversed())
        } else {
            filtered.sortedWith(comparator)
        }
    }

    fun classifyFileType(fileName: String, mimeType: String?): AnalyzedFileType {
        val lowerMime = mimeType?.lowercase(Locale.US).orEmpty()
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)

        return when {
            lowerMime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "svg") ->
                AnalyzedFileType.IMAGE
            lowerMime.startsWith("video/") || lowerMime.startsWith("audio/") ||
                ext in setOf("mp4", "mkv", "mov", "avi", "webm", "mp3", "wav", "ogg", "m4a", "flac") ->
                AnalyzedFileType.MEDIA
            lowerMime == "application/pdf" || lowerMime.startsWith("text/") ||
                ext in setOf("pdf", "txt", "md", "csv", "json", "xml", "doc", "docx", "xls", "xlsx", "ppt", "pptx") ->
                AnalyzedFileType.DOCUMENT
            ext in setOf("zip", "rar", "7z", "tar", "gz", "apk") ||
                lowerMime.contains("zip") || lowerMime.contains("compressed") ->
                AnalyzedFileType.ARCHIVE
            else -> AnalyzedFileType.OTHER
        }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val kb = safe / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    private fun resolveTreeTitle(context: Context, treeUri: Uri, rootDocId: String): String {
        return try {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
            "Selected Folder"
        } catch (_: Exception) {
            "Selected Folder"
        }
    }

    private fun scanDirectory(
        root: File?,
        locationLabel: String,
        output: MutableList<AnalyzedFileItem>,
        depth: Int = 0
    ): Long {
        if (root == null || !root.exists() || depth > 8) return 0L
        var total = 0L
        val children = root.listFiles() ?: return 0L
        for (entry in children) {
            if (entry.isDirectory) {
                total += scanDirectory(entry, locationLabel, output, depth + 1)
            } else if (entry.isFile) {
                val size = entry.length().coerceAtLeast(0L)
                total += size
                if (output.size < MAX_DISCOVERED_FILES) {
                    output.add(
                        AnalyzedFileItem(
                            id = "app_${entry.absolutePath.hashCode()}_${output.size}",
                            name = entry.name,
                            locationLabel = locationLabel,
                            sizeBytes = size,
                            lastModifiedMillis = entry.lastModified().coerceAtLeast(0L),
                            mimeType = null,
                            fileType = classifyFileType(entry.name, null),
                            isSafItem = false
                        )
                    )
                }
            }
        }
        return total
    }

    private fun deleteDirectoryChildren(dir: File): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += deleteRecursivelyWithCount(child)
        }
        return freed
    }

    private fun deleteRecursivelyWithCount(file: File): Long {
        if (!file.exists()) return 0L
        var freed = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                freed += deleteRecursivelyWithCount(child)
            }
        }
        val size = if (file.isFile) file.length().coerceAtLeast(0L) else 0L
        if (file.delete()) {
            freed += size
        }
        return freed
    }
}
