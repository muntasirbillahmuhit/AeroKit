package com.example.aerokit.device

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import java.util.Locale

data class DeviceSpecItem(
    val id: String,
    val label: String,
    val value: String
)

data class DeviceInfoSnapshot(
    val deviceModelTitle: String,
    val manufacturerBadge: String,
    val androidVersionBadge: String,
    val deviceSection: List<DeviceSpecItem>,
    val systemSection: List<DeviceSpecItem>,
    val hardwareSection: List<DeviceSpecItem>,
    val displaySection: List<DeviceSpecItem>
) {
    fun allSections(): List<Pair<String, List<DeviceSpecItem>>> = listOf(
        "Device" to deviceSection,
        "Android System" to systemSection,
        "Hardware" to hardwareSection,
        "Display" to displaySection
    )

    fun toShareableSummary(): String = buildString {
        appendLine("AeroKit Device Information")
        appendLine("$deviceModelTitle ($androidVersionBadge)")
        appendLine()
        allSections().forEach { (title, items) ->
            appendLine("[$title]")
            items.forEach { item ->
                appendLine("${item.label}: ${item.value}")
            }
            appendLine()
        }
    }.trim()
}

object DeviceInfoRepository {

    const val UNAVAILABLE_TEXT = "Not available on this device."

    fun collectDeviceInfo(context: Context): DeviceInfoSnapshot {
        val manufacturer = formatBrandText(Build.MANUFACTURER)
        val brand = formatBrandText(Build.BRAND)
        val model = safeText(Build.MODEL)
        val product = safeText(Build.PRODUCT)
        val board = safeText(Build.BOARD)
        val hardware = safeText(Build.HARDWARE)
        val deviceCodename = safeText(Build.DEVICE)

        val deviceName = resolveDeviceName(context) ?: deviceCodename
        val androidId = resolveAndroidId(context)

        val androidVersion = safeText(Build.VERSION.RELEASE)
        val apiLevel = Build.VERSION.SDK_INT.toString()
        val buildId = safeText(Build.DISPLAY.ifBlank { Build.ID })
        val securityPatch = safeText(Build.VERSION.SECURITY_PATCH)
        val abis = Build.SUPPORTED_ABIS?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: UNAVAILABLE_TEXT
        val primaryAbi = Build.SUPPORTED_ABIS?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: safeText(System.getProperty("os.arch"))
        val appVersion = resolveAppVersion(context)

        val cpuCores = Runtime.getRuntime().availableProcessors().takeIf { it > 0 }?.toString()
            ?: UNAVAILABLE_TEXT
        val ramMetrics = readRamMetrics(context)
        val displaySnapshot = readDisplayMetrics(context)

        val displayTitle = buildString {
            if (manufacturer != UNAVAILABLE_TEXT && !model.startsWith(manufacturer, ignoreCase = true)) {
                append(manufacturer)
                append(' ')
            }
            append(if (model != UNAVAILABLE_TEXT) model else "Android Device")
        }

        val deviceSection = listOf(
            DeviceSpecItem("manufacturer", "Manufacturer", manufacturer),
            DeviceSpecItem("brand", "Brand", brand),
            DeviceSpecItem("model", "Model", model),
            DeviceSpecItem("device_name", "Device Name", deviceName),
            DeviceSpecItem("product_name", "Product Name", product),
            DeviceSpecItem("codename", "Device Codename", deviceCodename),
            DeviceSpecItem("board_hardware", "Hardware / Board", "$hardware / $board"),
            DeviceSpecItem("android_id", "Android Device ID", androidId)
        )

        val systemSection = listOf(
            DeviceSpecItem("android_version", "Android Version", "Android $androidVersion"),
            DeviceSpecItem("api_level", "API Level", "API $apiLevel"),
            DeviceSpecItem("build_id", "Build ID", buildId),
            DeviceSpecItem("security_patch", "Security Patch Level", securityPatch),
            DeviceSpecItem("supported_abis", "Supported ABIs", abis),
            DeviceSpecItem("app_version", "AeroKit App Version", appVersion)
        )

        val hardwareSection = listOf(
            DeviceSpecItem("cpu_cores", "Processor Cores", "$cpuCores cores"),
            DeviceSpecItem("cpu_arch", "CPU Architecture", primaryAbi),
            DeviceSpecItem("total_ram", "Total RAM", ramMetrics.totalRam),
            DeviceSpecItem("available_ram", "Available RAM", ramMetrics.availableRam),
            DeviceSpecItem("screen_resolution", "Screen Resolution", displaySnapshot.resolutionPx),
            DeviceSpecItem("screen_density", "Screen Density", displaySnapshot.densityFactor),
            DeviceSpecItem("screen_dpi", "Screen Density DPI", displaySnapshot.densityDpi),
            DeviceSpecItem("hw_refresh_rate", "Refresh Rate", displaySnapshot.refreshRate)
        )

        val displaySection = listOf(
            DeviceSpecItem("display_width", "Screen Width", displaySnapshot.widthSummary),
            DeviceSpecItem("display_height", "Screen Height", displaySnapshot.heightSummary),
            DeviceSpecItem("physical_density", "Physical Density", displaySnapshot.physicalPpi),
            DeviceSpecItem("display_refresh", "Refresh Rate", displaySnapshot.refreshRate)
        )

        return DeviceInfoSnapshot(
            deviceModelTitle = displayTitle,
            manufacturerBadge = if (manufacturer != UNAVAILABLE_TEXT) manufacturer else brand,
            androidVersionBadge = "Android $androidVersion · API $apiLevel",
            deviceSection = deviceSection,
            systemSection = systemSection,
            hardwareSection = hardwareSection,
            displaySection = displaySection
        )
    }

    private fun resolveDeviceName(context: Context): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveAndroidId(context: Context): String {
        return try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: UNAVAILABLE_TEXT
        } catch (_: Exception) {
            UNAVAILABLE_TEXT
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveAppVersion(context: Context): String {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageInfo(context.packageName, 0)
            }
            val versionName = pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                pkgInfo.versionCode.toLong()
            }
            "$versionName ($versionCode)"
        } catch (_: Exception) {
            UNAVAILABLE_TEXT
        }
    }

    private data class RamMetrics(
        val totalRam: String,
        val availableRam: String
    )

    private fun readRamMetrics(context: Context): RamMetrics {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return RamMetrics(UNAVAILABLE_TEXT, UNAVAILABLE_TEXT)
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            if (info.totalMem <= 0L) {
                RamMetrics(UNAVAILABLE_TEXT, UNAVAILABLE_TEXT)
            } else {
                RamMetrics(
                    totalRam = Formatter.formatFileSize(context, info.totalMem),
                    availableRam = Formatter.formatFileSize(context, info.availMem.coerceAtLeast(0L))
                )
            }
        } catch (_: Exception) {
            RamMetrics(UNAVAILABLE_TEXT, UNAVAILABLE_TEXT)
        }
    }

    private data class DisplaySnapshot(
        val resolutionPx: String,
        val densityFactor: String,
        val densityDpi: String,
        val widthSummary: String,
        val heightSummary: String,
        val physicalPpi: String,
        val refreshRate: String
    )

    @Suppress("DEPRECATION")
    private fun readDisplayMetrics(context: Context): DisplaySnapshot {
        val metrics = DisplayMetrics()
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

        var widthPx = 0
        var heightPx = 0
        var refreshRateHz = 0f

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
                val bounds = wm.currentWindowMetrics.bounds
                widthPx = bounds.width()
                heightPx = bounds.height()
            }
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    context.display
                } catch (_: Exception) {
                    wm?.defaultDisplay
                }
            } else {
                wm?.defaultDisplay
            }
            if (display != null) {
                display.getRealMetrics(metrics)
                if (widthPx <= 0 || heightPx <= 0) {
                    widthPx = metrics.widthPixels
                    heightPx = metrics.heightPixels
                }
                refreshRateHz = display.refreshRate
            } else {
                metrics.setTo(context.resources.displayMetrics)
                if (widthPx <= 0 || heightPx <= 0) {
                    widthPx = metrics.widthPixels
                    heightPx = metrics.heightPixels
                }
            }
        } catch (_: Exception) {
            metrics.setTo(context.resources.displayMetrics)
            widthPx = metrics.widthPixels
            heightPx = metrics.heightPixels
        }

        val density = metrics.density.takeIf { it > 0f }
        val dpi = metrics.densityDpi.takeIf { it > 0 }
        val widthDp = if (density != null && widthPx > 0) (widthPx / density).toInt() else null
        val heightDp = if (density != null && heightPx > 0) (heightPx / density).toInt() else null

        val bucket = when {
            dpi == null -> ""
            dpi <= DisplayMetrics.DENSITY_LOW -> " (ldpi)"
            dpi <= DisplayMetrics.DENSITY_MEDIUM -> " (mdpi)"
            dpi <= DisplayMetrics.DENSITY_HIGH -> " (hdpi)"
            dpi <= DisplayMetrics.DENSITY_XHIGH -> " (xhdpi)"
            dpi <= DisplayMetrics.DENSITY_XXHIGH -> " (xxhdpi)"
            else -> " (xxxhdpi)"
        }

        val physicalPpi = if (metrics.xdpi > 0f && metrics.ydpi > 0f) {
            String.format(Locale.US, "%.1f × %.1f ppi", metrics.xdpi, metrics.ydpi)
        } else {
            UNAVAILABLE_TEXT
        }

        val refreshText = if (refreshRateHz > 0f) {
            if (refreshRateHz % 1f < 0.05f) {
                "${refreshRateHz.toInt()} Hz"
            } else {
                String.format(Locale.US, "%.1f Hz", refreshRateHz)
            }
        } else {
            UNAVAILABLE_TEXT
        }

        return DisplaySnapshot(
            resolutionPx = if (widthPx > 0 && heightPx > 0) "$widthPx × $heightPx px" else UNAVAILABLE_TEXT,
            densityFactor = if (density != null) String.format(Locale.US, "%.2fx", density) else UNAVAILABLE_TEXT,
            densityDpi = if (dpi != null) "$dpi dpi$bucket" else UNAVAILABLE_TEXT,
            widthSummary = if (widthPx > 0) {
                if (widthDp != null) "$widthPx px ($widthDp dp)" else "$widthPx px"
            } else UNAVAILABLE_TEXT,
            heightSummary = if (heightPx > 0) {
                if (heightDp != null) "$heightPx px ($heightDp dp)" else "$heightPx px"
            } else UNAVAILABLE_TEXT,
            physicalPpi = physicalPpi,
            refreshRate = refreshText
        )
    }

    private fun formatBrandText(raw: String?): String {
        val cleaned = raw?.trim()?.takeIf { it.isNotBlank() } ?: return UNAVAILABLE_TEXT
        return cleaned.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
        }
    }

    private fun safeText(raw: String?): String =
        raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: UNAVAILABLE_TEXT
}
