package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.*
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun readBoundedText(stream: InputStream, maxChars: Int): String {
    val sb = StringBuilder(minOf(maxChars, 16_384))
    val buf = CharArray(8_192)
    stream.bufferedReader(Charsets.UTF_8).use { reader ->
        while (true) {
            val n = reader.read(buf)
            if (n == -1) break
            if (sb.length + n > maxChars) {
                throw IllegalArgumentException("Backup file exceeds maximum supported size")
            }
            sb.appendRange(buf, 0, n)
        }
    }
    return sb.toString()
}

private data class SettingsRowData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun SettingsScreen(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val prefs by vm.themePrefs.collectAsStateWithLifecycle()
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val recents by vm.recentEntries.collectAsStateWithLifecycle()
    var storageTotal by remember { mutableLongStateOf(0L) }
    LaunchedEffect(favorites, recents, prefs) {
        storageTotal = withContext(Dispatchers.IO) { vm.storage.getBreakdown().sumOf { it.bytes } }
    }

    val rows = listOf(
        SettingsRowData(
            title = "Appearance",
            subtitle = "${prefs.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} theme · haptics & motion",
            icon = Icons.Outlined.Palette,
            onClick = { vm.openSettingsSection(SettingsSection.APPEARANCE) },
        ),
        SettingsRowData(
            title = "General",
            subtitle = "JSON backup & restore · ${favorites.size} pinned · ${recents.size} recent",
            icon = Icons.Outlined.Tune,
            onClick = { vm.openSettingsSection(SettingsSection.GENERAL) },
        ),
        SettingsRowData(
            title = "Tools",
            subtitle = "${ToolRegistry.TOOLS.size} utilities across ${ToolRegistry.CATEGORIES.size} categories",
            icon = Icons.Outlined.Build,
            onClick = { vm.openSettingsSection(SettingsSection.TOOLS) },
        ),
        SettingsRowData(
            title = "Storage",
            subtitle = "${formatBytes(storageTotal)} stored locally on device",
            icon = Icons.Outlined.Storage,
            onClick = { vm.openSettingsSection(SettingsSection.STORAGE) },
        ),
        SettingsRowData(
            title = "About",
            subtitle = "AeroKit v1.0.0 · Local-first utility toolbox",
            icon = Icons.Outlined.Info,
            onClick = { vm.openSettingsSection(SettingsSection.ABOUT) },
        ),
        SettingsRowData(
            title = "Usage History",
            subtitle = if (recents.isNotEmpty()) "${recents.size} recently used tools" else "View your recently opened tools",
            icon = Icons.Outlined.Schedule,
            onClick = { vm.navigateTab(AppTab.HISTORY) },
        ),
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Column {
            Text("Settings", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text("Appearance, backups, storage, and application details.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
        }
        AeroCard(contentPadding = PaddingValues(0.dp)) {
            rows.forEachIndexed { idx, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable(onClick = row.onClick)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2)
                            .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
                    ) {
                        Icon(row.icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.title, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(row.subtitle, color = c.muted, fontFamily = AeroSans, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.muted, modifier = Modifier.size(18.dp))
                }
                if (idx < rows.lastIndex) HorizontalDivider(color = c.divider)
            }
        }
    }
}

@Composable
fun SettingsSubScreen(vm: AeroViewModel, section: SettingsSection) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val prefs by vm.themePrefs.collectAsStateWithLifecycle()
    val activeIds by vm.activeToolIds.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var pendingBackup by remember { mutableStateOf<AeroBackupBundle?>(null) }
    var confirmResetAll by remember { mutableStateOf(false) }
    var breakdown by remember { mutableStateOf<List<StorageEntryInfo>>(emptyList()) }

    LaunchedEffect(section) {
        if (section == SettingsSection.STORAGE || section == SettingsSection.GENERAL) {
            breakdown = withContext(Dispatchers.IO) { vm.storage.getBreakdown() }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val json = vm.storage.exportBackupJson()
                        ctx.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                            ?: error("Unable to open destination file")
                    }
                    vm.showToast("Backup exported", ToastTone.OK)
                }.onFailure { vm.showToast("Failed to export backup", ToastTone.ERROR) }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val stream = ctx.contentResolver.openInputStream(uri)
                            ?: error("Unable to open backup file")
                        val raw = stream.use { readBoundedText(it, AeroStorage.MAX_BACKUP_CHARS) }
                        vm.storage.parseBackupBundle(raw)
                    }
                }.onSuccess { pendingBackup = it }
                    .onFailure { vm.showToast(it.message ?: "Invalid backup file", ToastTone.ERROR) }
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        ToolScreenHeader(title = section.title, subtitle = section.subtitle, onBack = { vm.goBack() })

        when (section) {
            SettingsSection.APPEARANCE -> {
                AeroCard {
                    AeroSectionHeader("Theme Mode")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEach { mode ->
                            val sel = prefs.themeMode == mode
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) c.ink else c.surface2)
                                    .border(1.dp, if (sel) c.ink else c.divider, RoundedCornerShape(12.dp))
                                    .clickable { vm.setThemeMode(mode) }
                                    .padding(vertical = 12.dp),
                            ) {
                                Text(
                                    text = mode.name,
                                    color = if (sel) c.bg else c.muted,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                    }
                }
                AeroCard {
                    ToggleSwitchRow(
                        label = "Haptic Feedback",
                        description = "Subtle vibration pulses on supported actions.",
                        checked = prefs.hapticFeedback,
                        onCheckedChange = { vm.setHapticFeedback(it) },
                    )
                    HorizontalDivider(color = c.divider)
                    ToggleSwitchRow(
                        label = "Reduced Motion",
                        description = "Minimize UI transitions and animations across tools.",
                        checked = prefs.reducedMotion,
                        onCheckedChange = { vm.setReducedMotion(it) },
                    )
                }
            }

            SettingsSection.GENERAL -> {
                AeroCard {
                    AeroSectionHeader("Backup & Restore (JSON)")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Export your pinned favorites, usage history, notes, daily tasks, speed test records, and preferences into a portable JSON file.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AeroButton(
                            text = "Export Backup",
                            icon = Icons.Outlined.Download,
                            onClick = {
                                val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                exportLauncher.launch("aerokit-backup-$stamp.json")
                            },
                            modifier = Modifier.weight(1f),
                        )
                        AeroButton(
                            text = "Import Backup",
                            icon = Icons.Outlined.Upload,
                            variant = AeroButtonVariant.SECONDARY,
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    pendingBackup?.let { b ->
                        Spacer(Modifier.height(12.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surface2)
                                .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            Text("Backup Ready to Restore", color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Text(
                                "${b.favoriteToolIds.size} favorites · ${b.notes.size} notes · ${b.todos.size} tasks · ${b.speedTestRecords.size} speed tests",
                                color = c.muted, fontFamily = AeroMono, fontSize = 11.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AeroButton("Merge", variant = AeroButtonVariant.ACCENT, compact = true, onClick = {
                                    val s = vm.storage.restoreBackupBundle(b, merge = true)
                                    vm.refreshPersistedState()
                                    breakdown = vm.storage.getBreakdown()
                                    pendingBackup = null
                                    vm.showToast("Merged ${s.notesCount} notes, ${s.todosCount} tasks", ToastTone.OK)
                                })
                                AeroButton("Replace", variant = AeroButtonVariant.DANGER, compact = true, onClick = {
                                    val s = vm.storage.restoreBackupBundle(b, merge = false)
                                    vm.refreshPersistedState()
                                    breakdown = vm.storage.getBreakdown()
                                    pendingBackup = null
                                    vm.showToast("Restored ${s.favoritesCount} favorites, ${s.notesCount} notes", ToastTone.OK)
                                })
                                AeroButton("Cancel", variant = AeroButtonVariant.GHOST, compact = true, onClick = { pendingBackup = null })
                            }
                        }
                    }
                }
                AeroCard {
                    AeroSectionHeader("Quick Cleanup")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AeroButton("Clear Favorites", variant = AeroButtonVariant.SECONDARY, onClick = { vm.clearFavorites() }, modifier = Modifier.weight(1f))
                        AeroButton("Clear History", variant = AeroButtonVariant.SECONDARY, onClick = { vm.clearRecents() }, modifier = Modifier.weight(1f))
                    }
                }
            }

            SettingsSection.TOOLS -> {
                AeroCard {
                    AeroSectionHeader(
                        title = "Catalog Overview",
                        count = "${ToolRegistry.TOOLS.size} tools",
                        trailing = {
                            AeroButton("Explore", variant = AeroButtonVariant.GHOST, compact = true, onClick = { vm.navigateTab(AppTab.EXPLORE) })
                        },
                    )
                    val activeNames = remember(activeIds) {
                        buildList {
                            if ("stopwatch" in activeIds) add("Stopwatch")
                            if ("countdown_timer" in activeIds) add("Countdown")
                            if ("pomodoro_timer" in activeIds) add("Pomodoro")
                        }
                    }
                    if (activeNames.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.accent.copy(alpha = 0.1f))
                                .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        ) {
                            Text("Active timers: ${activeNames.joinToString(", ")}", color = c.accent, fontFamily = AeroMono, fontSize = 11.5.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ToolRegistry.CATEGORIES.forEachIndexed { idx, cat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.openCategory(cat.id) }
                                .padding(vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text(cat.description, color = c.muted, fontFamily = AeroSans, fontSize = 11.5.sp, maxLines = 2)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text("${ToolRegistry.toolCountForCategory(cat.id)}", color = c.muted, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                        if (idx < ToolRegistry.CATEGORIES.lastIndex) HorizontalDivider(color = c.divider)
                    }
                }
            }

            SettingsSection.STORAGE -> {
                val total = breakdown.sumOf { it.bytes }
                AeroCard {
                    AeroSectionHeader("Local Storage Usage", count = formatBytes(total))
                    Spacer(Modifier.height(8.dp))
                    if (breakdown.isEmpty()) {
                        Text("No local data recorded yet.", color = c.muted, fontFamily = AeroSans, fontSize = 12.5.sp)
                    } else {
                        breakdown.forEachIndexed { idx, item ->
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            ) {
                                Text(
                                    text = if (item.isCache) "${item.label} (cache)" else item.label,
                                    color = c.ink, fontFamily = AeroSans, fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(formatBytes(item.bytes), color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                            }
                            if (idx < breakdown.lastIndex) HorizontalDivider(color = c.divider)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AeroButton("Clear Cache", variant = AeroButtonVariant.SECONDARY, onClick = {
                            val (count, freed) = vm.storage.clearCachedEntries()
                            breakdown = vm.storage.getBreakdown()
                            vm.showToast("Cleared $count cache entries (${formatBytes(freed)})", ToastTone.OK)
                        }, modifier = Modifier.weight(1f))
                        if (!confirmResetAll) {
                            AeroButton("Reset All", icon = Icons.Outlined.DeleteOutline, variant = AeroButtonVariant.DANGER, onClick = { confirmResetAll = true }, modifier = Modifier.weight(1f))
                        } else {
                            AeroButton("Confirm Reset", variant = AeroButtonVariant.ACCENT, onClick = {
                                vm.storage.resetAllData()
                                vm.refreshPersistedState()
                                breakdown = vm.storage.getBreakdown()
                                confirmResetAll = false
                                vm.showToast("All AeroKit local data reset", ToastTone.OK)
                            }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            SettingsSection.ABOUT -> {
                AeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.aerokit_logo),
                            contentDescription = "AeroKit logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, c.divider, RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("AeroKit", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                            Text("VERSION 1.0.0 · 53 UTILITIES", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.8.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "AeroKit is a local-first monochrome utility toolbox spanning calculators, converters, text utilities, image editing, PDF manipulation, network diagnostics, productivity timers, hardware sensors, developer tools, and system diagnostics.",
                        color = c.muted, fontFamily = AeroSans, fontSize = 13.5.sp, lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface2)
                            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                    ) {
                        Text("Local-first privacy: Notes, tasks, favorites, history, and preferences stay on your device with no accounts or tracking.", color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
                        Text("On-demand public APIs: Live currency rates, weather forecasts, DNS-over-HTTPS, IP lookup, and speed test edge probes are contacted only when you run those tools.", color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
                        Text("Native hardware access: Sensors, camera QR scanning, flashlight LED, microphone dB metering, and battery telemetry use native Android APIs.", color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
