package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.File

enum class RootCheckStatus(val label: String) {
    FOUND("Found"),
    NOT_FOUND("Not Found"),
    INCONCLUSIVE("Inconclusive"),
}

data class RootCheckItem(
    val id: String,
    val name: String,
    val status: RootCheckStatus,
    val detail: String,
)

data class RootCheckReport(
    val isRooted: Boolean,
    val foundCount: Int,
    val notFoundCount: Int,
    val inconclusiveCount: Int,
    val checks: List<RootCheckItem>,
    val checkedAtMs: Long,
)

/**
 * Pure read-only, heuristic root indicator scanner.
 * Never executes privileged commands, spawns shell processes, or requests root access.
 */
object RootCheckerEngine {

    private val SU_BINARY_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/su/bin/su",
        "/vendor/bin/su",
    )

    private val BUSYBOX_PATHS = listOf(
        "/system/bin/busybox",
        "/system/xbin/busybox",
        "/sbin/busybox",
        "/data/local/bin/busybox",
        "/data/local/xbin/busybox",
        "/system/sd/xbin/busybox",
    )

    private val ROOT_APP_PACKAGES = listOf(
        "com.topjohnwu.magisk",
        "io.github.vvb2060.magisk",
        "io.github.huskydg.magisk",
        "eu.chainfire.supersu",
        "com.noshufou.android.su",
        "com.koushikdutta.superuser",
        "com.thirdparty.superuser",
        "com.yellowes.su",
        "com.kingroot.kinguser",
        "com.kingo.root",
        "com.smedialink.oneclickroot",
        "com.zhiqupk.root.global",
        "com.alephzain.framaroot",
        "com.chelpus.lackypatch",
    )

    private val MAGISK_PATHS = listOf(
        "/sbin/.magisk",
        "/cache/magisk.log",
        "/data/adb/magisk",
        "/data/adb/magisk.img",
        "/data/adb/modules",
        "/system/addon.d/99-magisk.sh",
    )

    private val MAGISK_PACKAGES = listOf(
        "com.topjohnwu.magisk",
        "io.github.vvb2060.magisk",
        "io.github.huskydg.magisk",
    )

    private val KERNELSU_PATHS = listOf("/data/adb/ksu", "/data/adb/ksud")
    private val KERNELSU_PACKAGES = listOf("me.weishu.kernelsu")

    private val APATCH_PATHS = listOf("/data/adb/ap", "/data/adb/apd")
    private val APATCH_PACKAGES = listOf("me.bmax.apatch")

    private val SENSITIVE_MOUNTS = setOf("/system", "/vendor", "/product", "/system_ext")

    fun runChecks(context: Context): RootCheckReport {
        val pm = context.packageManager
        val checks = listOf(
            checkSuBinary(),
            checkTestKeysBuild(Build.TAGS),
            checkInstalledPackages("root_apps", "Root Apps", ROOT_APP_PACKAGES, pm),
            checkRoSecure(),
            checkWhichSu(System.getenv("PATH")),
            checkBusyBox(),
            checkIndicatorGroup("magisk", "Magisk Indicators", MAGISK_PATHS, MAGISK_PACKAGES, pm),
            checkIndicatorGroup("kernelsu", "KernelSU Indicators", KERNELSU_PATHS, KERNELSU_PACKAGES, pm),
            checkIndicatorGroup("apatch", "APatch Indicators", APATCH_PATHS, APATCH_PACKAGES, pm),
            checkSuspiciousMounts(),
        )
        return buildReport(checks, System.currentTimeMillis())
    }

    /**
     * Pure evaluator kept public for deterministic JVM unit testing.
     */
    fun buildReport(checks: List<RootCheckItem>, checkedAtMs: Long = 0L): RootCheckReport {
        val found = checks.count { it.status == RootCheckStatus.FOUND }
        val notFound = checks.count { it.status == RootCheckStatus.NOT_FOUND }
        val inconclusive = checks.count { it.status == RootCheckStatus.INCONCLUSIVE }
        return RootCheckReport(
            isRooted = found > 0,
            foundCount = found,
            notFoundCount = notFound,
            inconclusiveCount = inconclusive,
            checks = checks,
            checkedAtMs = checkedAtMs,
        )
    }

    fun checkTestKeysBuild(buildTags: String?): RootCheckItem {
        return when {
            buildTags.isNullOrBlank() -> RootCheckItem(
                id = "test_keys",
                name = "Test-Keys Build",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "Build tags unavailable on this device.",
            )
            buildTags.contains("test-keys", ignoreCase = true) -> RootCheckItem(
                id = "test_keys",
                name = "Test-Keys Build",
                status = RootCheckStatus.FOUND,
                detail = "Build signed with test-keys ($buildTags).",
            )
            else -> RootCheckItem(
                id = "test_keys",
                name = "Test-Keys Build",
                status = RootCheckStatus.NOT_FOUND,
                detail = "Signed release-keys build.",
            )
        }
    }

    fun evaluateRoProperties(roSecure: String?, roDebuggable: String?): RootCheckItem {
        val secure = roSecure?.trim().orEmpty()
        val debug = roDebuggable?.trim().orEmpty()
        return when {
            secure == "0" || debug == "1" -> RootCheckItem(
                id = "ro_secure",
                name = "ro.secure Check",
                status = RootCheckStatus.FOUND,
                detail = "System property indicates elevated mode (ro.secure=${secure.ifEmpty { "?" }}, ro.debuggable=${debug.ifEmpty { "?" }}).",
            )
            secure.isEmpty() && debug.isEmpty() -> RootCheckItem(
                id = "ro_secure",
                name = "ro.secure Check",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "System properties restricted by OS policy.",
            )
            else -> RootCheckItem(
                id = "ro_secure",
                name = "ro.secure Check",
                status = RootCheckStatus.NOT_FOUND,
                detail = "ro.secure=1 and debug mode disabled.",
            )
        }
    }

    fun evaluateMountsContent(mountsText: String?): RootCheckItem {
        if (mountsText.isNullOrBlank()) {
            return RootCheckItem(
                id = "suspicious_mounts",
                name = "Suspicious Mounts",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "Unable to read mount table.",
            )
        }
        val rwPartitions = mutableListOf<String>()
        mountsText.lineSequence().forEach { line ->
            val parts = line.trim().split(' ')
            if (parts.size >= 4) {
                val mountPoint = parts[1]
                val options = parts[3].split(',')
                if (mountPoint in SENSITIVE_MOUNTS && "rw" in options) {
                    rwPartitions.add(mountPoint)
                }
            }
        }
        return if (rwPartitions.isNotEmpty()) {
            RootCheckItem(
                id = "suspicious_mounts",
                name = "Suspicious Mounts",
                status = RootCheckStatus.FOUND,
                detail = "Read-write mount detected: ${rwPartitions.distinct().joinToString(", ")}.",
            )
        } else {
            RootCheckItem(
                id = "suspicious_mounts",
                name = "Suspicious Mounts",
                status = RootCheckStatus.NOT_FOUND,
                detail = "System partitions mounted read-only.",
            )
        }
    }

    private fun checkSuBinary(): RootCheckItem {
        val result = scanPaths(SU_BINARY_PATHS)
        return when {
            result.matchedPath != null -> RootCheckItem(
                id = "su_binary",
                name = "SU Binary",
                status = RootCheckStatus.FOUND,
                detail = "Binary found at ${result.matchedPath}.",
            )
            result.allRestricted -> RootCheckItem(
                id = "su_binary",
                name = "SU Binary",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "Common binary paths restricted.",
            )
            else -> RootCheckItem(
                id = "su_binary",
                name = "SU Binary",
                status = RootCheckStatus.NOT_FOUND,
                detail = "No su binary in common system paths.",
            )
        }
    }

    private fun checkBusyBox(): RootCheckItem {
        val result = scanPaths(BUSYBOX_PATHS)
        return when {
            result.matchedPath != null -> RootCheckItem(
                id = "busybox",
                name = "BusyBox",
                status = RootCheckStatus.FOUND,
                detail = "Binary found at ${result.matchedPath}.",
            )
            result.allRestricted -> RootCheckItem(
                id = "busybox",
                name = "BusyBox",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "Common BusyBox paths restricted.",
            )
            else -> RootCheckItem(
                id = "busybox",
                name = "BusyBox",
                status = RootCheckStatus.NOT_FOUND,
                detail = "No BusyBox binary detected.",
            )
        }
    }

    private fun checkWhichSu(pathEnv: String?): RootCheckItem {
        if (pathEnv.isNullOrBlank()) {
            return RootCheckItem(
                id = "which_su",
                name = "Which SU",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "PATH environment variable unavailable.",
            )
        }
        val dirs = pathEnv.split(File.pathSeparator).filter { it.isNotBlank() }.distinct()
        var restrictedCount = 0
        for (dir in dirs) {
            try {
                val candidate = File(dir, "su")
                if (candidate.exists()) {
                    return RootCheckItem(
                        id = "which_su",
                        name = "Which SU",
                        status = RootCheckStatus.FOUND,
                        detail = "Discoverable in PATH at ${candidate.path}.",
                    )
                }
            } catch (_: SecurityException) {
                restrictedCount++
            }
        }
        return if (restrictedCount == dirs.size && dirs.isNotEmpty()) {
            RootCheckItem(
                id = "which_su",
                name = "Which SU",
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "PATH directories restricted by OS policy.",
            )
        } else {
            RootCheckItem(
                id = "which_su",
                name = "Which SU",
                status = RootCheckStatus.NOT_FOUND,
                detail = "No su executable found in PATH.",
            )
        }
    }

    private fun checkRoSecure(): RootCheckItem {
        val roSecure = readSystemProperty("ro.secure")
        val roDebuggable = readSystemProperty("ro.debuggable")
        return evaluateRoProperties(roSecure, roDebuggable)
    }

    // Read-only SystemProperties lookup avoids spawning shell `getprop` subprocesses.
    @SuppressLint("PrivateApi")
    private fun readSystemProperty(key: String): String? {
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java)
            (method.invoke(null, key) as? String)?.ifBlank { null }
        }.getOrNull()
    }

    private fun checkInstalledPackages(
        id: String,
        name: String,
        packages: List<String>,
        pm: PackageManager,
    ): RootCheckItem {
        var foundPkg: String? = null
        var restrictedCount = 0
        for (pkg in packages) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                foundPkg = pkg
                break
            } catch (_: PackageManager.NameNotFoundException) {
                // Not installed or not visible
            } catch (_: SecurityException) {
                restrictedCount++
            } catch (_: Exception) {
                restrictedCount++
            }
        }
        return when {
            foundPkg != null -> RootCheckItem(
                id = id,
                name = name,
                status = RootCheckStatus.FOUND,
                detail = "Package detected: $foundPkg.",
            )
            restrictedCount > 0 -> RootCheckItem(
                id = id,
                name = name,
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "Package inspection partially restricted by OEM.",
            )
            else -> RootCheckItem(
                id = id,
                name = name,
                status = RootCheckStatus.NOT_FOUND,
                detail = "No known root-management apps found.",
            )
        }
    }

    private fun checkIndicatorGroup(
        id: String,
        name: String,
        paths: List<String>,
        packages: List<String>,
        pm: PackageManager,
    ): RootCheckItem {
        val pkgCheck = checkInstalledPackages(id, name, packages, pm)
        if (pkgCheck.status == RootCheckStatus.FOUND) {
            return pkgCheck
        }
        val pathResult = scanPaths(paths)
        return when {
            pathResult.matchedPath != null -> RootCheckItem(
                id = id,
                name = name,
                status = RootCheckStatus.FOUND,
                detail = "Indicator path found: ${pathResult.matchedPath}.",
            )
            pathResult.restrictedCount > 0 || pkgCheck.status == RootCheckStatus.INCONCLUSIVE -> RootCheckItem(
                id = id,
                name = name,
                status = RootCheckStatus.INCONCLUSIVE,
                detail = "Protected paths are not readable without elevated privileges.",
            )
            else -> RootCheckItem(
                id = id,
                name = name,
                status = RootCheckStatus.NOT_FOUND,
                detail = "No matching indicators detected.",
            )
        }
    }

    private fun checkSuspiciousMounts(): RootCheckItem {
        val mounts = runCatching {
            val file = File("/proc/mounts")
            if (!file.canRead()) null else file.readText()
        }.getOrNull()
        return evaluateMountsContent(mounts)
    }

    private data class PathScanResult(
        val matchedPath: String?,
        val restrictedCount: Int,
        val total: Int,
    ) {
        val allRestricted: Boolean get() = total > 0 && restrictedCount == total
    }

    private fun scanPaths(paths: List<String>): PathScanResult {
        var restricted = 0
        for (path in paths) {
            try {
                val file = File(path)
                if (file.exists()) {
                    return PathScanResult(matchedPath = path, restrictedCount = restricted, total = paths.size)
                }
            } catch (_: SecurityException) {
                restricted++
            } catch (_: Exception) {
                restricted++
            }
        }
        return PathScanResult(matchedPath = null, restrictedCount = restricted, total = paths.size)
    }
}
