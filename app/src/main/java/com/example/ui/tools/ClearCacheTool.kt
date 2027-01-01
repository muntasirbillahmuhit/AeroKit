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
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.launch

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
    var showA11yDialog by remember { mutableStateOf(false) }
    var hasScannedInitial by remember { mutableStateOf(false) }

    fun refreshPermissionFlags() {
        supported = CacheScanner.isSupported()
        hasUsageAccess = supported && CacheScanner.hasUsageAccess(ctx)
        isA11yEnabled = CacheScanner.isAccessibilityServiceEnabled(ctx)
    }

    fun triggerScan(postCleanSessionId: Long? = null, manualReset: Boolean = false) {
        refreshPermissionFlags()
        if (!supported) return
        if (!hasUsageAccess) {
            entries = emptyList()
            totalBytes = 0L
            return
        }
        val activeStatus = CacheClearController.progress.value.status
        if (scanning || activeStatus == CacheClearStatus.CLEANING || activeStatus == CacheClearStatus.SCANNING) {
            return
        }
        if (manualReset) {
            CacheClearController.reset()
        }

        val scanId = if (postCleanSessionId == null) CacheClearController.session.beginScan() else null
        scanning = true
        scope.launch {
            try {
                val result = CacheScanner.scanInstalledApps(ctx)
                supported = result.supported
                hasUsageAccess = result.hasUsageAccess
                entries = result.entries
                totalBytes = result.totalCacheBytes
                hasScannedInitial = true

                if (postCleanSessionId != null) {
                    CacheClearController.session.recordPostCleanScan(
                        expectedSessionId = postCleanSessionId,
                        afterTotalBytes = result.totalCacheBytes,
                    )
                } else if (scanId != null) {
                    CacheClearController.session.finishScan(
                        scanSessionId = scanId,
                        eligibleCount = result.entries.size,
                        totalCacheBytes = result.totalCacheBytes,
                    )
                }
            } catch (_: Exception) {
                if (scanId != null) {
                    CacheClearController.session.finishScan(
                        scanSessionId = scanId,
                        eligibleCount = 0,
                        totalCacheBytes = 0L,
                        errorMessage = "Unable to scan installed app caches.",
                    )
                }
            } finally {
                scanning = false
            }
        }
    }

    fun maybeRunPostCleanRescan() {
        val state = CacheClearController.progress.value
        val needsRescan = (state.status == CacheClearStatus.COMPLETED || state.status == CacheClearStatus.CANCELLED) &&
            state.sessionId > 0L &&
            state.lastRescannedSessionId != state.sessionId
        if (needsRescan) {
            triggerScan(postCleanSessionId = state.sessionId)
        }
    }

    // Refresh permissions on resume; only perform a single post-clean rescan per completed session.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionFlags()
                val p = CacheClearController.progress.value
                when (p.status) {
                    CacheClearStatus.COMPLETED,
                    CacheClearStatus.CANCELLED,
                    -> maybeRunPostCleanRescan()
                    CacheClearStatus.IDLE -> if (!hasScannedInitial && hasUsageAccess) triggerScan()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        refreshPermissionFlags()
        val p = CacheClearController.progress.value
        when (p.status) {
            CacheClearStatus.COMPLETED,
            CacheClearStatus.CANCELLED,
            -> maybeRunPostCleanRescan()
            CacheClearStatus.IDLE -> if (hasUsageAccess) triggerScan()
            else -> Unit
        }
    }

    LaunchedEffect(progress.status, progress.sessionId) {
        if (progress.status == CacheClearStatus.COMPLETED || progress.status == CacheClearStatus.CANCELLED) {
            maybeRunPostCleanRescan()
        }
    }

    fun startClearAll(isRestart: Boolean = false) {
        if (scanning || progress.status == CacheClearStatus.CLEANING || progress.status == CacheClearStatus.SCANNING) {
            return
        }
        val currentServiceReady = CacheScanner.isAccessibilityServiceEnabled(ctx) && CacheClearController.isServiceConnected
        if (!currentServiceReady) {
            showA11yDialog = true
            return
        }

        val targets = entries
            .filter { it.cacheBytes > 0L && CacheScanner.isPackageStillEligible(ctx, it.packageName) }
            .map { CacheQueueTarget(it.packageName, it.appName) }

        if (isRestart) {
            CacheClearController.reset()
        }

        val started = CacheClearController.start(
            context = ctx,
            targets = targets,
            beforeTotalBytes = totalBytes,
        )
        if (!started) {
            if (!CacheClearController.isServiceConnected) {
                showA11yDialog = true
            }
            return
        }
        if (targets.isEmpty()) {
            vm.showToast("No eligible user-installed apps with cache", ToastTone.OK)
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
                    "To clear caches for user-installed apps on Android, AeroKit uses an Accessibility Service only after you tap Clear All.\n\n" +
                        "System apps and updated system apps are excluded. For each eligible app, it opens App Info > Storage and taps only \"Clear cache\". " +
                        "It never taps \"Clear data\", \"Clear storage\", \"Uninstall\", or \"Force stop\", and stops immediately when you press Stop.",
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

    val isCleaning = progress.status == CacheClearStatus.CLEANING
    val isScanning = scanning || progress.status == CacheClearStatus.SCANNING
    val isFinishedState = progress.status == CacheClearStatus.COMPLETED ||
        progress.status == CacheClearStatus.CANCELLED ||
        progress.status == CacheClearStatus.ERROR
    val eligibleCount = if (isCleaning || isFinishedState) progress.totalEligible.coerceAtLeast(entries.size) else entries.size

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
                            "Allow Usage Access so AeroKit can read real cache sizes for user-installed apps on this device.",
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

        // Summary & Session Controls Card
        item(key = "summary") {
            AeroCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TOTAL ELIGIBLE CACHE", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.8.sp)
                            Text(
                                text = if (isScanning) "Scanning…" else formatBytes(totalBytes),
                                color = c.ink,
                                fontFamily = AeroDot,
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                            )
                            if (!isScanning) {
                                Text(
                                    "$eligibleCount eligible user-installed apps",
                                    color = c.muted,
                                    fontFamily = AeroSans,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                        IconButton(
                            onClick = { triggerScan(manualReset = isFinishedState) },
                            enabled = !isScanning && !isCleaning,
                            modifier = Modifier.testTag("rescan_cache_button"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Rescan user apps", tint = c.ink)
                        }
                    }

                    // Session Status Banner (COMPLETED / CANCELLED / ERROR)
                    if (isFinishedState) {
                        val (bannerColor, bannerIcon, bannerTitle) = when (progress.status) {
                            CacheClearStatus.COMPLETED -> Triple(c.ok, Icons.Outlined.CheckCircleOutline, "Completed")
                            CacheClearStatus.CANCELLED -> Triple(c.muted, Icons.Outlined.Cancel, "Cancelled")
                            else -> Triple(c.accent, Icons.Outlined.ErrorOutline, "Error")
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(bannerColor.copy(alpha = 0.10f))
                                .border(1.dp, bannerColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                                .testTag("cache_session_status_banner"),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(bannerIcon, contentDescription = null, tint = bannerColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = bannerTitle.uppercase(),
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.6.sp,
                                )
                            }
                            if (progress.statusMessage.isNotBlank()) {
                                Text(
                                    text = progress.statusMessage,
                                    color = c.muted,
                                    fontFamily = AeroSans,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                            progress.freedBytes?.let { freed ->
                                Text(
                                    text = "Space freed (measured): ${formatBytes(freed)}",
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    // Live Progress & Result Counters
                    if (isCleaning || isFinishedState) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val totalForBar = progress.totalEligible.coerceAtLeast(1)
                            LinearProgressIndicator(
                                progress = {
                                    (progress.processedCount.toFloat() / totalForBar).coerceIn(0f, 1f)
                                },
                                color = if (progress.status == CacheClearStatus.COMPLETED) c.ok else c.accent,
                                trackColor = c.surface2,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            )
                            if (isCleaning) {
                                Text(
                                    text = "Processing: ${progress.currentAppName.ifBlank { "…" }} (${progress.processedCount}/${progress.totalEligible})",
                                    color = c.muted,
                                    fontFamily = AeroMono,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SessionMetricPill("CLEARED", progress.succeededCount, c.ok, Modifier.weight(1f))
                                SessionMetricPill("SKIPPED", progress.skippedCount, c.muted, Modifier.weight(1f))
                                SessionMetricPill("FAILED", progress.failedCount, c.accent, Modifier.weight(1f))
                            }
                        }
                    }

                    // Primary Action Controls
                    if (isCleaning) {
                        AeroButton(
                            text = "Stop",
                            icon = Icons.Outlined.Stop,
                            variant = AeroButtonVariant.DANGER,
                            onClick = { CacheClearController.stop(ctx) },
                            modifier = Modifier.fillMaxWidth().testTag("stop_clear_cache_button"),
                        )
                    } else if (isFinishedState) {
                        AeroButton(
                            text = "Start Again",
                            icon = Icons.Outlined.Refresh,
                            variant = AeroButtonVariant.ACCENT,
                            enabled = !isScanning && entries.isNotEmpty(),
                            onClick = { startClearAll(isRestart = true) },
                            modifier = Modifier.fillMaxWidth().testTag("start_again_cache_button"),
                        )
                    } else {
                        AeroButton(
                            text = if (isA11yEnabled) "Clear All" else "Enable & Clear All",
                            icon = Icons.Outlined.DeleteSweep,
                            variant = AeroButtonVariant.ACCENT,
                            enabled = !isScanning && entries.isNotEmpty(),
                            onClick = { startClearAll(isRestart = false) },
                            modifier = Modifier.fillMaxWidth().testTag("clear_all_cache_button"),
                        )
                    }

                    Text(
                        text = "User-installed apps only. System and updated system apps are excluded. Never taps Clear data, Clear storage, Uninstall, or Force stop.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                    )
                }
            }
        }

        if (isScanning) {
            item(key = "scanning") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = c.accent)
                }
            }
        } else if (entries.isEmpty()) {
            item(key = "empty") {
                AeroEmptyState(
                    icon = Icons.Outlined.CheckCircleOutline,
                    title = "No eligible cache detected",
                    message = "All readable user-installed apps currently report 0 B of cache.",
                )
            }
        } else {
            item(key = "list_hdr") {
                AeroSectionHeader("Eligible User-Installed Apps", count = "${entries.size}")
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
private fun SessionMetricPill(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
    ) {
        Text(
            text = "$value",
            color = accent,
            fontFamily = AeroDot,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
        )
        Text(
            text = label,
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 9.5.sp,
            letterSpacing = 0.6.sp,
        )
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
                text = entry.packageName,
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
