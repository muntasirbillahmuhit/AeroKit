package com.example.ui.tools

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

@Composable
fun DeviceInfoTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("device_info")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    val rows = remember {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val dm = ctx.getSystemService(DisplayManager::class.java)
        val disp = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = ctx.resources.displayMetrics
        listOf(
            "Manufacturer" to Build.MANUFACTURER,
            "Model" to Build.MODEL,
            "Device" to Build.DEVICE,
            "Android Version" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "CPU Cores" to "${Runtime.getRuntime().availableProcessors()} cores",
            "RAM Total" to formatBytes(mi.totalMem),
            "RAM Available" to formatBytes(mi.availMem),
            "Screen Resolution" to "${metrics.widthPixels} × ${metrics.heightPixels} px",
            "Density" to "${metrics.densityDpi} dpi (${"%.2f".format(metrics.density)}x)",
            "Refresh Rate" to (disp?.refreshRate?.let { "${"%.0f".format(it)} Hz" } ?: "—"),
            "ABI" to Build.SUPPORTED_ABIS.joinToString(", "),
            "Timezone" to TimeZone.getDefault().id,
            "Locale" to Locale.getDefault().toString(),
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(
            tool.name, tool.shortSubtitle, { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )
        AeroCard(contentPadding = PaddingValues(0.dp)) {
            rows.forEachIndexed { idx, (k, v) ->
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(k.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, modifier = Modifier.weight(0.45f))
                    Text(v, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                }
                if (idx < rows.lastIndex) HorizontalDivider(color = c.divider)
            }
        }
        CopyButton(rows.joinToString("\n") { "${it.first}: ${it.second}" }, onCopy = { vm.copyText(it) }, label = "Copy Device Specs")
    }
}

@Composable
fun BatteryMonitorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("battery_monitor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var level by remember { mutableIntStateOf(0) }
    var charging by remember { mutableStateOf(false) }
    var tempC by remember { mutableFloatStateOf(0f) }
    var voltageMv by remember { mutableIntStateOf(0) }
    var health by remember { mutableStateOf("Good") }
    var tech by remember { mutableStateOf("Li-ion") }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val lv = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (lv >= 0 && sc > 0) level = (lv * 100) / sc
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
                tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "—" }
                health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
                    BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                    else -> "Unknown"
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ctx.registerReceiver(receiver, filter)
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, tint = if (charging) c.ok else c.accent, modifier = Modifier.size(34.dp))
                Text("$level%", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 56.sp)
                Text(if (charging) "CHARGING" else "ON BATTERY", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((level / 100f).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(if (level <= 20) c.accent else if (charging) c.ok else c.ink),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Temp", "%.1f°C".format(tempC), Modifier.weight(1f))
                    StatTile("Voltage", "$voltageMv mV", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Health", health, Modifier.weight(1f))
                    StatTile("Tech", tech, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun StorageAnalyzerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("storage_analyzer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    val (totalBytes, freeBytes) = remember {
        val stat = StatFs(Environment.getDataDirectory().path)
        stat.totalBytes to stat.availableBytes
    }
    val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFrac = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    var breakdown by remember { mutableStateOf<List<StorageEntryInfo>>(emptyList()) }
    var dupNotes by remember { mutableIntStateOf(0) }
    var dupTodos by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val (bd, dn, dt) = withContext(Dispatchers.IO) {
            val entries = vm.storage.getBreakdown()
            val notesDup = vm.storage.loadNotes()
                .groupBy { "${it.title.trim().lowercase()}|${it.content.trim().lowercase()}" }
                .values.sumOf { (it.size - 1).coerceAtLeast(0) }
            val todosDup = vm.storage.loadTodos()
                .groupBy { it.text.trim().lowercase() }
                .values.sumOf { (it.size - 1).coerceAtLeast(0) }
            Triple(entries, notesDup, todosDup)
        }
        breakdown = bd
        dupNotes = dn
        dupTodos = dt
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            AeroSectionHeader("Device Storage", count = "${(usedFrac * 100).toInt()}% used")
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(c.surface2)) {
                Box(modifier = Modifier.fillMaxWidth(usedFrac).fillMaxHeight().background(if (usedFrac > 0.85f) c.accent else c.ink))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Total", formatBytes(totalBytes), Modifier.weight(1f))
                StatTile("Used", formatBytes(usedBytes), Modifier.weight(1f))
                StatTile("Free", formatBytes(freeBytes), Modifier.weight(1f))
            }
        }

        AeroCard {
            AeroSectionHeader("AeroKit Local Data", count = formatBytes(breakdown.sumOf { it.bytes }))
            Spacer(Modifier.height(8.dp))
            breakdown.forEachIndexed { i, item ->
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                    Text(item.label, color = c.ink, fontFamily = AeroSans, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(formatBytes(item.bytes), color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                }
                if (i < breakdown.lastIndex) HorizontalDivider(color = c.divider)
            }
            Spacer(Modifier.height(10.dp))
            Text("Duplicate notes: $dupNotes · Duplicate tasks: $dupTodos", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
        }
    }
}

@Composable
fun ClearCacheTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("clear_cache")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var cacheEntries by remember { mutableStateOf<List<StorageEntryInfo>>(emptyList()) }
    var history by remember { mutableStateOf<List<CacheCleanHistoryItem>>(emptyList()) }
    var diskCacheBytes by remember { mutableLongStateOf(0L) }
    var cleaning by remember { mutableStateOf(false) }

    fun appCacheBytes(): Long = ctx.cacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    LaunchedEffect(Unit) {
        val (entries, hist, disk) = withContext(Dispatchers.IO) {
            Triple(
                vm.storage.getBreakdown().filter { it.isCache },
                vm.storage.loadCacheHistory(),
                appCacheBytes(),
            )
        }
        cacheEntries = entries
        history = hist
        diskCacheBytes = disk
    }

    data class CacheCleanResult(
        val freedBytes: Long,
        val history: List<CacheCleanHistoryItem>,
        val entries: List<StorageEntryInfo>,
        val diskBytes: Long,
    )

    fun cleanAll() {
        if (cleaning) return
        cleaning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val (prefCount, prefFreed) = vm.storage.clearCachedEntries()
                val diskFreed = appCacheBytes()
                runCatching { ctx.cacheDir?.deleteRecursively(); ctx.cacheDir?.mkdirs() }
                val freed = prefFreed + diskFreed
                val rec = CacheCleanHistoryItem(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = System.currentTimeMillis(),
                    mode = "Full App Cache",
                    itemsCleared = prefCount + 1,
                    freedBytes = freed,
                    summary = "Cleared $prefCount cached datasets + app temp files",
                )
                val next = (listOf(rec) + history).take(50)
                vm.storage.saveCacheHistory(next)
                CacheCleanResult(
                    freedBytes = freed,
                    history = next,
                    entries = vm.storage.getBreakdown().filter { it.isCache },
                    diskBytes = appCacheBytes(),
                )
            }
            history = result.history
            cacheEntries = result.entries
            diskCacheBytes = result.diskBytes
            cleaning = false
            vm.haptic(14L)
            vm.showToast("Freed ${formatBytes(result.freedBytes)}", ToastTone.OK)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            val totalReclaimable = cacheEntries.sumOf { it.bytes } + diskCacheBytes
            StatTile("Reclaimable Cache", formatBytes(totalReclaimable), Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            AeroButton("Clean App Cache Now", icon = Icons.Outlined.DeleteSweep, variant = AeroButtonVariant.ACCENT, onClick = { cleanAll() }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("Preserves your favorites, notes, tasks, and preferences.", color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
        }

        if (history.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader("Cleaning History", count = "${history.size}")
                Spacer(Modifier.height(8.dp))
                history.take(8).forEachIndexed { idx, h ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.summary, color = c.ink, fontFamily = AeroSans, fontSize = 13.sp)
                            Text(formatMinimalTimestamp(h.timestampMillis), color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                        }
                        Text(formatBytes(h.freedBytes), color = c.ok, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    if (idx < minOf(7, history.lastIndex)) HorizontalDivider(color = c.divider)
                }
            }
        }
    }
}

@Composable
fun SensorTesterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("sensor_tester")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    val sm = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensors = remember { sm.getSensorList(Sensor.TYPE_ALL) }
    val liveValues = remember { mutableStateMapOf<Int, String>() }

    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                liveValues[event.sensor.type] = event.values.take(3).joinToString(", ") { "%.2f".format(it) }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        listOf(
            Sensor.TYPE_ACCELEROMETER,
            Sensor.TYPE_GYROSCOPE,
            Sensor.TYPE_MAGNETIC_FIELD,
            Sensor.TYPE_LIGHT,
            Sensor.TYPE_PRESSURE,
            Sensor.TYPE_PROXIMITY,
        ).forEach { type ->
            sm.getDefaultSensor(type)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }
        onDispose { sm.unregisterListener(listener) }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, "${sensors.size} sensors detected", { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard(contentPadding = PaddingValues(0.dp)) {
            sensors.forEachIndexed { idx, s ->
                val live = liveValues[s.type]
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.name, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                        Text("${s.vendor} · ${s.stringType.substringAfterLast('.')}", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                    }
                    if (live != null) {
                        Text(live, color = c.accent, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                    } else {
                        Text("OK", color = c.ok, fontFamily = AeroMono, fontSize = 10.5.sp)
                    }
                }
                if (idx < sensors.lastIndex) HorizontalDivider(color = c.divider)
            }
        }
    }
}
