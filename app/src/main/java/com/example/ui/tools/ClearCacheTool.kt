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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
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

private val StringSetSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toCollection(LinkedHashSet()) },
)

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
    var isStarting by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<AppCacheEntry>>(emptyList()) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var showA11yDialog by remember { mutableStateOf(false) }
    var hasScannedInitial by remember { mutableStateOf(false) }
    var selectedPackages by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var previousAvailablePackages by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var selectionInitialized by rememberSaveable { mutableStateOf(false) }

    val availablePackages = remember(entries) {
        entries.mapTo(LinkedHashSet()) { it.packageName }
    }
    val selectedEntries = remember(entries, selectedPackages) {
        entries.filter { it.packageName in selectedPackages && it.cacheBytes > 0L }
            .distinctBy { it.packageName }
    }
    val selectedBytes = remember(selectedEntries) { selectedEntries.sumOf { it.cacheBytes } }
    val allSelected = entries.isNotEmpty() && selectedEntries.size == entries.size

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
            selectedPackages = emptySet()
            previousAvailablePackages = emptySet()
            selectionInitialized = false
            return
        }
        val activeStatus = CacheClearController.progress.value.status
        if (scanning || isStarting || activeStatus == CacheClearStatus.CLEANING || activeStatus == CacheClearStatus.SCANNING) {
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

                val newAvailable = result.entries.map { it.packageName }
                selectedPackages = CacheSelectionHelper.reconcileAfterRescan(
                    previousAvailable = previousAvailablePackages,
                    previousSelected = selectedPackages,
                    newAvailable = newAvailable,
                    hasInitializedSelection = selectionInitialized,
                )
                previousAvailablePackages = newAvailable.toCollection(LinkedHashSet())
                selectionInitialized = true

                if (postCleanSessionId != null) {
                    val targetSet = CacheClearController.progress.value.targetPackageNames
                    val afterBytesForSession = if (targetSet.isNotEmpty()) {
                        result.entries
                            .filter { it.packageName in targetSet }
                            .sumOf { it.cacheBytes }
                    } else {
                        result.totalCacheBytes
                    }
                    CacheClearController.session.recordPostCleanScan(
                        expectedSessionId = postCleanSessionId,
                        afterTotalBytes = afterBytesForSession,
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

    fun startClearAll() {
        val currentStatus = CacheClearController.progress.value.status
        if (isStarting || scanning || currentStatus == CacheClearStatus.CLEANING || currentStatus == CacheClearStatus.SCANNING) {
            return
        }
        val currentServiceReady = CacheScanner.isAccessibilityServiceEnabled(ctx) && CacheClearController.isServiceConnected
        if (!currentServiceReady) {
            showA11yDialog = true
            return
        }

        val requestedEntries = selectedEntries
        if (requestedEntries.isEmpty()) {
            vm.showToast("Select at least one app to clear", ToastTone.ERROR)
            return
        }

        isStarting = true
        scope.launch {
            try {
                val eligibleEntries = withContext(Dispatchers.IO) {
                    requestedEntries.filter { CacheScanner.isPackageStillEligible(ctx, it.packageName) }
                }
                if (!CacheClearController.isServiceConnected || !CacheScanner.isAccessibilityServiceEnabled(ctx)) {
                    showA11yDialog = true
                    return@launch
                }
                val targets = eligibleEntries.map { CacheQueueTarget(it.packageName, it.appName) }
                val selectedBeforeBytes = eligibleEntries.sumOf { it.cacheBytes }

                // Do not call reset() before start(): startCleaning atomically replaces terminal states.
                val started = CacheClearController.start(
                    context = ctx,
                    targets = targets,
                    beforeTotalBytes = selectedBeforeBytes,
                )
                if (!started) {
                    if (!CacheClearController.isServiceConnected) {
                        showA11yDialog = true
                    }
                    return@launch
                }
                if (targets.isEmpty()) {
                    vm.showToast("No eligible selected apps with cache", ToastTone.OK)
                }
            } finally {
                isStarting = false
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

        // Redesigned Cleaning Progress & Completion Panel
        if (isCleaning || isFinishedState) {
            item(key = "cleaning_panel") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                ) {
                    ClearCacheProgressPanel(progress = progress)
                    if (isCleaning) {
                        AeroButton(
                            text = "Stop",
                            icon = Icons.Outlined.Stop,
                            variant = AeroButtonVariant.DANGER,
                            onClick = { CacheClearController.stop(ctx) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                                .testTag("stop_clear_cache_button"),
                        )
                    } else {
                        AeroButton(
                            text = "Start Again",
                            icon = Icons.Outlined.Refresh,
                            variant = AeroButtonVariant.ACCENT,
                            enabled = !isScanning && !isStarting && selectedEntries.isNotEmpty(),
                            onClick = { startClearAll() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                                .testTag("start_again_cache_button"),
                        )
                    }
                }
            }
        }

        // Summary & Scan Controls Card (shown before cleaning starts and after completion)
        if (!isCleaning) {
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
                                        "${selectedEntries.size}/${entries.size} selected · ${formatBytes(selectedBytes)}",
                                        color = c.muted,
                                        fontFamily = AeroSans,
                                        fontSize = 12.5.sp,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { triggerScan(manualReset = isFinishedState) },
                                enabled = !isScanning && !isStarting,
                                modifier = Modifier.testTag("rescan_cache_button"),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Rescan user apps", tint = c.ink)
                            }
                        }

                        if (!isFinishedState) {
                            AeroButton(
                                text = if (isA11yEnabled) {
                                    "Clear Selected (${selectedEntries.size})"
                                } else {
                                    "Enable & Clear (${selectedEntries.size})"
                                },
                                icon = Icons.Outlined.DeleteSweep,
                                variant = AeroButtonVariant.ACCENT,
                                enabled = !isScanning && !isStarting && selectedEntries.isNotEmpty(),
                                onClick = { startClearAll() },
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        AeroSectionHeader(
                            "Eligible User-Installed Apps",
                            count = "${selectedEntries.size}/${entries.size}",
                        )
                    }
                    TextButton(
                        onClick = {
                            selectedPackages = if (allSelected) {
                                CacheSelectionHelper.deselectAll()
                            } else {
                                CacheSelectionHelper.selectAll(availablePackages)
                            }
                        },
                        enabled = !isCleaning && !isScanning && !isStarting,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_select_all_cache_button"),
                    ) {
                        Text(
                            text = if (allSelected) "Deselect All" else "Select All",
                            color = if (!isCleaning && !isScanning && !isStarting) c.accent else c.muted,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
            items(entries, key = { it.packageName }) { app ->
                val isSelected = app.packageName in selectedPackages
                AppCacheRow(
                    entry = app,
                    selected = isSelected,
                    selectionEnabled = !isCleaning && !isScanning && !isStarting,
                    onToggleSelect = {
                        selectedPackages = CacheSelectionHelper.toggle(
                            selected = selectedPackages,
                            packageName = app.packageName,
                            availablePackages = availablePackages,
                        )
                    },
                    onClick = { CacheScanner.openAppDetailsSettings(ctx, app.packageName) },
                )
            }
        }
    }
}

@Composable
private fun AppCacheRow(
    entry: AppCacheEntry,
    selected: Boolean,
    selectionEnabled: Boolean,
    onToggleSelect: () -> Unit,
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
            .border(
                width = 1.dp,
                color = if (selected) c.accent.copy(alpha = 0.55f) else c.divider,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(start = 2.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = { onToggleSelect() },
            enabled = selectionEnabled,
            colors = CheckboxDefaults.colors(
                checkedColor = c.accent,
                checkmarkColor = c.surface,
                uncheckedColor = c.muted,
                disabledCheckedColor = c.muted.copy(alpha = 0.5f),
                disabledUncheckedColor = c.muted.copy(alpha = 0.35f),
            ),
            modifier = Modifier.testTag("cache_app_checkbox_${entry.packageName}"),
        )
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
