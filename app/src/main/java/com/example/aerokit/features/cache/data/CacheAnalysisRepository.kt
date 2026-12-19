package com.example.aerokit.features.cache.data

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.features.cache.service.CacheCleanerAccessibilityService
import java.io.File
import java.util.Locale

object CacheAnalysisRepository {

    private const val TAG = "CacheAnalysisRepo"

    fun checkPermissions(context: Context): CachePermissionStatus {
        return CachePermissionStatus(
            hasUsageAccess = hasUsageStatsPermission(context),
            isAccessibilityEnabled = isAccessibilityServiceEnabled(context),
            hasOverlayPermission = Settings.canDrawOverlays(context)
        )
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect Usage Access state", e)
            false
        }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        return try {
            val expected = ComponentName(context, CacheCleanerAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component != null && component == expected) {
                    return true
                }
            }
            false
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect enabled accessibility services", e)
            false
        }
    }

    /**
     * Queries installed launcher apps via Play-compliant <queries> intent filter
     * and retrieves real cache statistics via StorageStatsManager when Usage Access is granted.
     * Never fabricates cache numbers when statistics are unavailable.
     */
    fun analyzeInstalledApps(context: Context): CacheAnalysisSnapshot {
        return try {
            val pm = context.packageManager
            val hasUsageAccess = hasUsageStatsPermission(context)
            val statsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasUsageAccess) {
                context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
            } else {
                null
            }

            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val uniquePackages = linkedMapOf<String, ApplicationInfo>()
            resolveInfos.forEach { info ->
                val appInfo = info.activityInfo?.applicationInfo ?: return@forEach
                uniquePackages.putIfAbsent(appInfo.packageName, appInfo)
            }
            // Guarantee AeroKit itself is always included
            if (!uniquePackages.containsKey(context.packageName)) {
                uniquePackages[context.packageName] = context.applicationInfo
            }

            val items = uniquePackages.values.map { appInfo ->
                val pkg = appInfo.packageName
                val isSelf = pkg == context.packageName
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = try {
                    pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                } catch (_: Exception) {
                    pkg
                }

                var cacheBytes: Long? = null
                var appBytes: Long? = null
                var dataBytes: Long? = null

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && statsManager != null) {
                    try {
                        val uuid = appInfo.storageUuid ?: StorageManager.UUID_DEFAULT
                        val stats = statsManager.queryStatsForPackage(
                            uuid,
                            pkg,
                            Process.myUserHandle()
                        )
                        cacheBytes = stats.cacheBytes.coerceAtLeast(0L)
                        appBytes = stats.appBytes.coerceAtLeast(0L)
                        dataBytes = stats.dataBytes.coerceAtLeast(0L)
                    } catch (e: Exception) {
                        Log.w(TAG, "StorageStats unavailable for $pkg", e)
                    }
                }

                // AeroKit can always measure its own cache directories directly
                if (isSelf && cacheBytes == null) {
                    cacheBytes = measureSelfCacheBytes(context)
                }

                AppCacheItem(
                    packageName = pkg,
                    appName = label,
                    cacheBytes = cacheBytes,
                    appBytes = appBytes,
                    dataBytes = dataBytes,
                    isSystemApp = isSystem,
                    isSelfApp = isSelf,
                    isSelected = cacheBytes != null && cacheBytes > 0L
                )
            }

            val sorted = sortLargestCacheFirst(items)
            val measured = sorted.mapNotNull { it.cacheBytes }
            val totalKnown = if (measured.isNotEmpty()) measured.sum() else null

            CacheAnalysisSnapshot(
                apps = sorted,
                totalKnownCacheBytes = totalKnown,
                measuredAppCount = measured.size,
                totalAppCount = sorted.size,
                hasUsageAccess = hasUsageAccess,
                analyzedAtMillis = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Cache analysis failed", e)
            CacheAnalysisSnapshot(
                apps = emptyList(),
                totalKnownCacheBytes = null,
                measuredAppCount = 0,
                totalAppCount = 0,
                hasUsageAccess = hasUsageStatsPermission(context),
                analyzedAtMillis = System.currentTimeMillis(),
                errorMessage = e.message ?: "Unable to analyze installed application caches."
            )
        }
    }

    fun sortLargestCacheFirst(items: List<AppCacheItem>): List<AppCacheItem> {
        return items.sortedWith(
            compareByDescending<AppCacheItem> { it.cacheBytes ?: -1L }
                .thenBy { it.appName.lowercase(Locale.ROOT) }
        )
    }

    fun measureSelfCacheBytes(context: Context): Long {
        var total = 0L
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
            total += folderSize(dir)
        }
        return total
    }

    fun clearSelfCache(context: Context): Long {
        return StorageRepository.clearAppCache(context)
    }

    fun readSingleAppCacheBytes(context: Context, packageName: String): Long? {
        if (packageName == context.packageName) {
            return measureSelfCacheBytes(context)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !hasUsageStatsPermission(context)) {
            return null
        }
        return try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            val statsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                ?: return null
            val stats = statsManager.queryStatsForPackage(
                appInfo.storageUuid ?: StorageManager.UUID_DEFAULT,
                packageName,
                Process.myUserHandle()
            )
            stats.cacheBytes.coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }

    fun buildAppInfoIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    fun buildUsageAccessIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun folderSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length().coerceAtLeast(0L)
        var total = 0L
        file.listFiles()?.forEach { child ->
            total += folderSize(child)
        }
        return total
    }
}
