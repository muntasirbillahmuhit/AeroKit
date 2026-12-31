package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cache.*
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ClearCacheTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("clear_cache")!! }

    val progress by CacheClearController.progress.collectAsStateWithLifecycle()

    var supported by remember { mutableStateOf(CacheScanner.isSupported()) }
    var hasUsageAccess by remember { mutableStateOf(supported && CacheScanner.hasUsageAccess(ctx)) }
    var isA11yEnabled by remember { mutableStateOf(CacheScanner.isAccessibilityServiceEnabled(ctx)) }
    var scanning by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<AppCacheEntry>>(emptyList()) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var lastFreedBytes by remember { mutableLongStateOf(-1L) }
    var showA11yDialog by remember { mutableStateOf(false) }
    var handledCompletion by remember { mutableStateOf(false) }

    fun triggerScan(computeFreedFrom: Long? = null) {
        if (!CacheScanner.isSupported()) {
            supported = false
            return
        }
        hasUsageAccess = CacheScanner.hasUsageAccess(ctx)
        isA11yEnabled = CacheScanner.isAccessibilityServiceEnabled(ctx)
        if (!hasUsageAccess) {
            entries = emptyList()
            totalBytes = 0L
            return
        }
        if (scanning) return
        scanning = true
        scope.launch {
            val result = CacheScanner.scanInstalledApps(ctx)
            supported = result.supported
            hasUsageAccess = result.hasUsageAccess
            entries = result.entries
            totalBytes = result.totalCacheBytes
            if (computeFreedFrom != null && computeFreedFrom > 0L) {
                lastFreedBytes = (computeFreedFrom - result.totalCacheBytes).coerceAtLeast(0L)
            }
            scanning = false
        }
    }

    // Refresh permissions & scan when screen opens or returns from Settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val p = CacheClearController.progress.value
                val shouldComputeFreed =
                    (p.status == CacheClearStatus.COMPLETED || p.status == CacheClearStatus.STOPPED) &&
                        !handledCompletion && p.beforeTotalBytes > 0L
                if (shouldComputeFreed) {
                    handledCompletion = true
                    triggerScan(computeFreedFrom = p.beforeTotalBytes)
                } else if (p.status != CacheClearStatus.RUNNING) {
                    triggerScan()
                } else {
                    isA11yEnabled = CacheScanner.isAccessibilityServiceEnabled(ctx)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        triggerScan()
    }

    // Rescan immediately when controller transitions to COMPLETED/STOPPED while visible.
    LaunchedEffect(progress.status) {
        if ((progress.status == CacheClearStatus.COMPLETED || progress.status == CacheClearStatus.STOPPED) && !handledCompletion) {
            handledCompletion = true
            triggerScan(computeFreedFrom = progress.beforeTotalBytes.takeIf { it > 0L })
        }
    }

    fun startClearAll() {
        val currentServiceReady = CacheScanner.isAccessibilityServiceEnabled(ctx) && CacheClearController.isServiceConnected
        if (!currentServiceReady) {
            showA11yDialog = true
            return
        }
        lastFreedBytes = -1L
        handledCompletion = false

        val beforeBytes = totalBytes
        // Clear AeroKit's own cache directory safely right away.
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    ctx.cacheDir?.deleteRecursively()
                    ctx.cacheDir?.mkdirs()
                }
            }
            val targets = entries
                .filter { !it.isSelf && it.cacheBytes > 0L }
                .map { CacheQueueTarget(it.packageName, it.appName) }

            if (targets.isEmpty()) {
                triggerScan(computeFreedFrom = beforeBytes)
                vm.showToast("No external app caches left to clear", ToastTone.OK)
                return@launch
            }

            val started = CacheClearController.start(ctx, targets, beforeBytes)
            if (!started) {
                showA11yDialog = true
            }
        }
    }

    if (showA11yDialog) {
        AlertDialog(
            onDismissRequest = { showA11yDialog = false },
            containerColor = c.surface,
            titleContentColor = c.ink,
            textContentColor = c.muted,
            icon = { Icon(Icons.Outlined.AccessibilityNew, contentDescription = null, tint = c.accent) },
            title = {
                Text("Enable Cache Cleaner Service", fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Text(
                    "To clear caches for other apps on Android, AeroKit uses an Accessibility Service only after you tap Clear All.\n\n" +
                        "It opens each app's App Info > Storage screen and taps only the \"Clear cache\" button. " +
                        "It never taps \"Clear data\" or \"Clear storage\", never reads personal content, and stops immediately when you press Stop.",
                    fontFamily = AeroSans,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                AeroButton(
                    text = "Open Settings",
                    variant = AeroButtonVariant.ACCENT,
                    compact = true,
                    onClick = {
                        showA11yDialog = false
                        CacheScanner.openAccessibilitySettings(ctx)
                    },
                    modifier = Modifier.testTag("open_accessibility_settings_button"),
                )
            },
            dismissButton = {
                AeroButton(
                    text = "Cancel",
                    variant = AeroButtonVariant.GHOST,
                    compact = true,
                    onClick = { showA11yDialog = false },
                )
            },
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header") {
            StandardToolHeader(
                title = tool.name,
                subtitle = tool.shortSubtitle,
                toolId = tool.id,
                onBack = { vm.goBack() },
                bottomSpacing = 4.dp,
            )
        }

        if (!supported) {
            item(key = "unsupported") {
                AeroEmptyState(
                    icon = Icons.Outlined.Info,
                    title = "Not supported on this Android version",
                    message = "Reading per-app cache sizes requires Android 8.0 (API 26) or newer. This device is running Android 7.0–7.1 (API 24–25).",
                )
            }
            return@LazyColumn
        }

        if (!hasUsageAccess) {
            item(key = "usage_access") {
                AeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AeroSectionHeader("Permission Required")
                        Text(
                            "Allow Usage Access so AeroKit can read real cache sizes for installed apps on this device.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                        )
                        AeroButton(
                            text = "Grant Usage Access",
                            icon = Icons.Outlined.Settings,
                            variant = AeroButtonVariant.ACCENT,
                            onClick = { CacheScanner.openUsageAccessSettings(ctx) },
                            modifier = Modifier.fillMaxWidth().testTag("grant_usage_access_button"),
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Summary & Actions Card
        item(key = "summary") {
            AeroCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text("TOTAL CACHE", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.8.sp)
                            Text(
                                text = if (scanning) "Scanning…" else formatBytes(totalBytes),
                                color = c.ink,
                                fontFamily = AeroDot,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                            )
                            if (!scanning) {
                                Text(
                                    "${entries.size} apps with cache",
                                    color = c.muted,
                                    fontFamily = AeroSans,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                lastFreedBytes = -1L
                                triggerScan()
                            },
                            enabled = !scanning && progress.status != CacheClearStatus.RUNNING,
                            modifier = Modifier.testTag("rescan_cache_button"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Rescan caches", tint = c.ink)
                        }
                    }

                    if (lastFreedBytes >= 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.ok.copy(alpha = 0.12f))
                                .border(1.dp, c.ok.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, tint = c.ok, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Space freed: ${formatBytes(lastFreedBytes)}",
                                color = c.ink,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                            )
                        }
                    }

                    if (progress.status == CacheClearStatus.RUNNING) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(
                                progress = {
                                    if (progress.totalCount > 0) progress.processedCount.toFloat() / progress.totalCount else 0f
                                },
                                color = c.accent,
                                trackColor = c.surface2,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            )
                            Text(
                                text = "Clearing ${progress.currentAppName} (${progress.processedCount}/${progress.totalCount})" +
                                    if (progress.skippedCount > 0) " · ${progress.skippedCount} skipped" else "",
                                color = c.muted,
                                fontFamily = AeroMono,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            AeroButton(
                                text = "Stop",
                                icon = Icons.Outlined.Stop,
                                variant = AeroButtonVariant.DANGER,
                                onClick = { CacheClearController.stop(ctx) },
                                modifier = Modifier.fillMaxWidth().testTag("stop_clear_cache_button"),
                            )
                        }
                    } else {
                        AeroButton(
                            text = if (isA11yEnabled) "Clear All" else "Enable & Clear All",
                            icon = Icons.Outlined.DeleteSweep,
                            variant = AeroButtonVariant.ACCENT,
                            enabled = !scanning && entries.isNotEmpty(),
                            onClick = { startClearAll() },
                            modifier = Modifier.fillMaxWidth().testTag("clear_all_cache_button"),
                        )
                        if (progress.status == CacheClearStatus.COMPLETED || progress.status == CacheClearStatus.STOPPED) {
                            Text(
                                text = "${if (progress.status == CacheClearStatus.STOPPED) "Stopped" else "Finished"} · " +
                                    "${progress.clearedCount} attempted · ${progress.skippedCount} skipped",
                                color = c.muted,
                                fontFamily = AeroMono,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            text = "Only taps Clear cache in system Settings. Never clears app data.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        if (scanning) {
            item(key = "scanning") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = c.accent)
                }
            }
        } else if (entries.isEmpty()) {
            item(key = "empty") {
                AeroEmptyState(
                    icon = Icons.Outlined.CheckCircleOutline,
                    title = "No app cache detected",
                    message = "All readable apps currently report 0 B of cache.",
                )
            }
        } else {
            item(key = "list_hdr") {
                AeroSectionHeader("Installed Apps", count = "${entries.size}")
            }
            items(entries, key = { it.packageName }) { app ->
                AppCacheRow(
                    entry = app,
                    onClick = { CacheScanner.openAppDetailsSettings(ctx, app.packageName) },
                )
            }
        }
    }
}

@Composable
private fun AppCacheRow(
    entry: AppCacheEntry,
    onClick: () -> Unit,
) {
    val c = AeroTheme.colors
    val iconBitmap: Bitmap? = remember(entry.packageName, entry.icon) {
        entry.icon?.let { d: Drawable ->
            runCatching { d.toBitmap(width = 96, height = 96, config = Bitmap.Config.ARGB_8888) }.getOrNull()
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.divider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap.asImageBitmap(),
                contentDescription = "${entry.appName} icon",
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2),
            ) {
                Icon(Icons.Outlined.Android, contentDescription = null, tint = c.muted, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.appName,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (entry.isSelf) "AeroKit" else entry.packageName,
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatBytes(entry.cacheBytes),
            color = c.accent,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
        )
    }
}
