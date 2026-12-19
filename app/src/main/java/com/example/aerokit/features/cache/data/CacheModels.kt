package com.example.aerokit.features.cache.data

enum class CacheScreenTab(val label: String) {
    OVERVIEW("Overview"),
    APPS("Apps"),
    PROGRESS("Cleaning"),
    HISTORY("History")
}

enum class CleaningOutcomeStatus(val label: String) {
    CLEARED("Cleared"),
    FAILED("Failed"),
    SKIPPED("Skipped"),
    MANUAL_REQUIRED("Manual Step"),
    CANCELLED("Cancelled")
}

enum class CleaningMode(val storageValue: String, val label: String) {
    ACCESSIBILITY_AUTO("ACCESSIBILITY_AUTO", "Assisted Auto Clean"),
    DIRECT_SELF("DIRECT_SELF", "Direct App Cache"),
    MANUAL_GUIDED("MANUAL_GUIDED", "Manual Settings Guided"),
    MIXED("MIXED", "Mixed (Direct + Assisted)")
}

data class CachePermissionStatus(
    val hasUsageAccess: Boolean,
    val isAccessibilityEnabled: Boolean,
    val hasOverlayPermission: Boolean
)

data class AppCacheItem(
    val packageName: String,
    val appName: String,
    val cacheBytes: Long?, // Null when Usage Access is missing or OS blocks stats
    val appBytes: Long?,
    val dataBytes: Long?,
    val isSystemApp: Boolean,
    val isSelfApp: Boolean,
    val isSelected: Boolean = false
) {
    val hasMeasurableCache: Boolean get() = cacheBytes != null && cacheBytes > 0L
}

data class CacheAnalysisSnapshot(
    val apps: List<AppCacheItem>,
    val totalKnownCacheBytes: Long?,
    val measuredAppCount: Int,
    val totalAppCount: Int,
    val hasUsageAccess: Boolean,
    val analyzedAtMillis: Long,
    val errorMessage: String? = null
)

data class CleaningAppOutcome(
    val packageName: String,
    val appName: String,
    val cacheBeforeBytes: Long?,
    val estimatedFreedBytes: Long,
    val status: CleaningOutcomeStatus,
    val message: String,
    val processedAtMillis: Long
)

data class CleaningProgressState(
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val cancelled: Boolean = false,
    val currentAppName: String = "",
    val currentPackageName: String = "",
    val currentOperation: String = "Idle",
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val succeededCount: Int = 0,
    val failedCount: Int = 0,
    val skippedCount: Int = 0,
    val estimatedRecoveredBytes: Long = 0L,
    val outcomes: List<CleaningAppOutcome> = emptyList(),
    val manualFallbackApps: List<AppCacheItem> = emptyList(),
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val mode: CleaningMode = CleaningMode.MANUAL_GUIDED
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (processedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}
