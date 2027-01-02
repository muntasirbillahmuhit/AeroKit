package com.example.ui.tools

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.ApkAnalyzerLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppListFilter(val label: String) {
    USER("User"),
    SYSTEM("System"),
    ALL("All"),
}

private data class InstalledAppEntry(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean,
    val targetSdk: Int,
    val minSdk: Int?,
    val firstInstallTimeMs: Long,
    val lastUpdateTimeMs: Long,
    val uid: Int,
    val canLaunch: Boolean,
)

@Composable
fun AppManagerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("app_manager")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = AeroTheme.colors

    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(AppListFilter.USER) }
    var query by remember { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf<InstalledAppEntry?>(null) }

    val iconCache = remember { mutableStateMapOf<String, Bitmap?>() }

    LaunchedEffect(Unit) {
        isLoading = true
        loadError = null
        val loaded = withContext(Dispatchers.IO) {
            runCatching { loadInstalledApps(context) }
        }
        loaded.onSuccess { apps = it }
            .onFailure { loadError = it.message ?: "Unable to query installed applications." }
        isLoading = false
    }

    val filteredApps = remember(apps, filter, query) {
        val q = query.trim().lowercase()
        apps.filter { entry ->
            val matchesFilter = when (filter) {
                AppListFilter.USER -> !entry.isSystemApp
                AppListFilter.SYSTEM -> entry.isSystemApp
                AppListFilter.ALL -> true
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) true
            else entry.appName.lowercase().contains(q) || entry.packageName.lowercase().contains(q)
        }
    }

    val userCount = remember(apps) { apps.count { !it.isSystemApp } }
    val sysCount = remember(apps) { apps.count { it.isSystemApp } }

    Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StandardToolHeader(
                title = tool.name,
                subtitle = tool.shortSubtitle,
                onBack = { vm.goBack() },
                toolId = tool.id,
                isFavorite = tool.id in favs,
                bottomSpacing = 2.dp,
            )

            AeroSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search apps or package name…",
                modifier = Modifier.testTag("app_manager_search"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroChip(
                    label = "User ($userCount)",
                    selected = filter == AppListFilter.USER,
                    onClick = { filter = AppListFilter.USER },
                    modifier = Modifier.testTag("app_filter_user"),
                )
                AeroChip(
                    label = "System ($sysCount)",
                    selected = filter == AppListFilter.SYSTEM,
                    onClick = { filter = AppListFilter.SYSTEM },
                    modifier = Modifier.testTag("app_filter_system"),
                )
                AeroChip(
                    label = "All (${apps.size})",
                    selected = filter == AppListFilter.ALL,
                    onClick = { filter = AppListFilter.ALL },
                    modifier = Modifier.testTag("app_filter_all"),
                )
            }

            when {
                isLoading -> {
                    AeroCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            CircularProgressIndicator(color = c.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                            Text(
                                text = "Loading installed applications…",
                                color = c.muted,
                                fontFamily = AeroSans,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
                loadError != null -> {
                    AeroEmptyState(
                        icon = Icons.Outlined.Apps,
                        title = "Couldn't read installed apps",
                        message = loadError!!,
                    )
                }
                filteredApps.isEmpty() -> {
                    AeroEmptyState(
                        icon = Icons.Outlined.Apps,
                        title = "No matching apps",
                        message = "Try a different filter or search query.",
                    )
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val iconBitmap = iconCache[app.packageName]
                            LaunchedEffect(app.packageName) {
                                if (!iconCache.containsKey(app.packageName)) {
                                    val bmp = withContext(Dispatchers.IO) {
                                        runCatching {
                                            context.packageManager
                                                .getApplicationIcon(app.packageName)
                                                .toBitmap(width = 96, height = 96)
                                        }.getOrNull()
                                    }
                                    iconCache[app.packageName] = bmp
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.surface)
                                    .border(1.dp, c.divider, RoundedCornerShape(14.dp))
                                    .clickable { selectedApp = app }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("app_row_${app.packageName}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.surface2),
                                ) {
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap.asImageBitmap(),
                                            contentDescription = "${app.appName} icon",
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Android,
                                            contentDescription = null,
                                            tint = c.muted,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        color = c.ink,
                                        fontFamily = AeroSans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        color = c.muted,
                                        fontFamily = AeroMono,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = app.versionName,
                                        color = c.muted,
                                        fontFamily = AeroMono,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                    )
                                    if (app.isSystemApp) {
                                        Text(
                                            text = if (app.isUpdatedSystemApp) "SYS+" else "SYS",
                                            color = c.muted,
                                            fontFamily = AeroMono,
                                            fontSize = 9.sp,
                                            letterSpacing = 0.6.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val inspecting = selectedApp
    if (inspecting != null) {
        val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { selectedApp = null },
            containerColor = c.surface,
            titleContentColor = c.ink,
            textContentColor = c.ink,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val bmp = iconCache[inspecting.packageName]
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "${inspecting.appName} icon",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    } else {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = c.muted)
                    }
                    Column {
                        Text(
                            text = inspecting.appName,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (inspecting.isSystemApp) "System Application" else "User Application",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 10.sp,
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppDetailLine("Package", inspecting.packageName)
                    AppDetailLine("Version", "${inspecting.versionName} (${inspecting.versionCode})")
                    AppDetailLine("Target SDK", "${inspecting.targetSdk} · ${ApkAnalyzerLogic.sdkLevelName(inspecting.targetSdk)}")
                    inspecting.minSdk?.let {
                        AppDetailLine("Min SDK", "$it · ${ApkAnalyzerLogic.sdkLevelName(it)}")
                    }
                    AppDetailLine("UID", inspecting.uid.toString())
                    if (inspecting.firstInstallTimeMs > 0L) {
                        AppDetailLine("Installed", dateFmt.format(Date(inspecting.firstInstallTimeMs)))
                    }
                    if (inspecting.lastUpdateTimeMs > 0L) {
                        AppDetailLine("Updated", dateFmt.format(Date(inspecting.lastUpdateTimeMs)))
                    }
                    Spacer(Modifier.height(6.dp))
                    CopyButton(
                        text = inspecting.packageName,
                        label = "Copy Package Name",
                        onCopy = { vm.copyText(it, "Package name copied") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AeroButton(
                        text = "Open App Info",
                        icon = Icons.Outlined.Settings,
                        variant = AeroButtonVariant.SECONDARY,
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", inspecting.packageName, null)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { vm.showToast("Unable to open App Info", ToastTone.ERROR) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_open_settings_button"),
                    )
                    if (inspecting.canLaunch) {
                        AeroButton(
                            text = "Launch App",
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                            variant = AeroButtonVariant.ACCENT,
                            onClick = {
                                val launch = context.packageManager.getLaunchIntentForPackage(inspecting.packageName)
                                if (launch != null) {
                                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(launch) }
                                        .onFailure { vm.showToast("Unable to launch app", ToastTone.ERROR) }
                                } else {
                                    vm.showToast("No launcher activity for this app", ToastTone.ERROR)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_launch_button"),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedApp = null }) {
                    Text("Close", color = c.ink, fontFamily = AeroMono)
                }
            },
        )
    }
}

@Composable
private fun AppDetailLine(label: String, value: String) {
    val c = AeroTheme.colors
    Column {
        Text(
            text = label.uppercase(),
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 9.5.sp,
            letterSpacing = 0.6.sp,
        )
        Text(
            text = value,
            color = c.ink,
            fontFamily = AeroMono,
            fontSize = 11.5.sp,
        )
    }
}

@Suppress("DEPRECATION")
private fun loadInstalledApps(context: Context): List<InstalledAppEntry> {
    val pm = context.packageManager
    val packages: List<PackageInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
    } else {
        pm.getInstalledPackages(0)
    }
    return packages.mapNotNull { pkg ->
        val appInfo = pkg.applicationInfo ?: return@mapNotNull null
        val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSys = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg.packageName)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkg.longVersionCode else pkg.versionCode.toLong()
        val canLaunch = pm.getLaunchIntentForPackage(pkg.packageName) != null
        InstalledAppEntry(
            appName = label,
            packageName = pkg.packageName,
            versionName = pkg.versionName ?: "—",
            versionCode = versionCode,
            isSystemApp = isSys,
            isUpdatedSystemApp = isUpdatedSys,
            targetSdk = appInfo.targetSdkVersion,
            minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion else null,
            firstInstallTimeMs = pkg.firstInstallTime,
            lastUpdateTimeMs = pkg.lastUpdateTime,
            uid = appInfo.uid,
            canLaunch = canLaunch,
        )
    }.sortedBy { it.appName.lowercase() }
}
