package com.example.cache

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppCacheEntry(
    val packageName: String,
    val appName: String,
    val cacheBytes: Long,
    val icon: Drawable?,
)

data class CacheScanResult(
    val supported: Boolean,
    val hasUsageAccess: Boolean,
    val entries: List<AppCacheEntry>,
    val totalCacheBytes: Long,
)

object CacheScanner {

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    /**
     * Strictly returns true only for third-party, user-installed applications.
     * Excludes FLAG_SYSTEM, FLAG_UPDATED_SYSTEM_APP, platform UIDs, "android", and AeroKit itself.
     */
    fun isEligibleApplicationInfo(info: ApplicationInfo, selfPackageName: String): Boolean =
        CacheAppEligibility.isUserInstalledApp(
            flags = info.flags,
            uid = info.uid,
            packageName = info.packageName,
            selfPackageName = selfPackageName,
        )

    /**
     * Rechecks package eligibility right before starting a cleaning operation for [packageName].
     */
    fun isPackageStillEligible(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        val info = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        } catch (_: Exception) {
            return false
        }
        return isEligibleApplicationInfo(info, context.packageName)
    }

    /**
     * Queries real current cache size in bytes for a single package via StorageStatsManager,
     * returning null if unsupported or unavailable.
     */
    fun queryAppCacheBytes(context: Context, packageName: String): Long? {
        if (!isSupported() || !hasUsageAccess(context)) return null
        val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager ?: return null
        val pm = context.packageManager
        val info = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        } catch (_: Exception) {
            return null
        }
        return try {
            val uuid = info.storageUuid ?: StorageManager.UUID_DEFAULT
            ssm.queryStatsForPackage(uuid, info.packageName, Process.myUserHandle())
                .cacheBytes
                .coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }
        } catch (_: Exception) {
            return false
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(context: Context) {
        val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(withPkg) }
            .recoverCatching { context.startActivity(fallback) }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = "${context.packageName}/${CacheClearAccessibilityService::class.java.canonicalName}"
        val expectedShort = "${context.packageName}/.cache.CacheClearAccessibilityService"
        val enabled = try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        } catch (_: Exception) {
            null
        } ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            val component = splitter.next()
            if (component.equals(expected, ignoreCase = true) ||
                component.equals(expectedShort, ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppDetailsSettings(context: Context, packageName: String) {
        if (!isPackageStillEligible(context, packageName)) return
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    suspend fun scanInstalledApps(context: Context): CacheScanResult = withContext(Dispatchers.IO) {
        if (!isSupported()) {
            return@withContext CacheScanResult(
                supported = false,
                hasUsageAccess = false,
                entries = emptyList(),
                totalCacheBytes = 0L,
            )
        }

        if (!hasUsageAccess(context)) {
            return@withContext CacheScanResult(
                supported = true,
                hasUsageAccess = false,
                entries = emptyList(),
                totalCacheBytes = 0L,
            )
        }

        val pm = context.packageManager
        val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
            ?: return@withContext CacheScanResult(
                supported = false,
                hasUsageAccess = true,
                entries = emptyList(),
                totalCacheBytes = 0L,
            )

        val apps: List<ApplicationInfo> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        } catch (_: Exception) {
            emptyList()
        }

        val userHandle = Process.myUserHandle()
        val seenPackages = HashSet<String>()
        val results = mutableListOf<AppCacheEntry>()

        for (info in apps) {
            // Strictly exclude system apps, updated system apps, OS UIDs, and self.
            if (!isEligibleApplicationInfo(info, context.packageName)) continue
            if (!seenPackages.add(info.packageName)) continue

            val cacheBytes = try {
                val uuid = info.storageUuid ?: StorageManager.UUID_DEFAULT
                ssm.queryStatsForPackage(uuid, info.packageName, userHandle).cacheBytes.coerceAtLeast(0L)
            } catch (_: Exception) {
                continue
            }

            if (cacheBytes <= 0L) continue

            val label = runCatching { pm.getApplicationLabel(info)?.toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: info.packageName

            val icon = runCatching { pm.getApplicationIcon(info) }.getOrNull()

            results.add(
                AppCacheEntry(
                    packageName = info.packageName,
                    appName = label,
                    cacheBytes = cacheBytes,
                    icon = icon,
                ),
            )
        }

        val sorted = results.sortedWith(
            compareByDescending<AppCacheEntry> { it.cacheBytes }.thenBy { it.appName.lowercase() },
        )
        val total = sorted.sumOf { it.cacheBytes }

        CacheScanResult(
            supported = true,
            hasUsageAccess = true,
            entries = sorted,
            totalCacheBytes = total,
        )
    }
}
