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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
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
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.TimeZone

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

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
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

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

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

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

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
fun SensorTesterTool(vm: AeroViewModel, initialTab: String? = null) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("sensor_tester")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "proximity") 1 else 0) }
    val sm = remember(ctx) { ctx.getSystemService(SensorManager::class.java) }
    val sensors = remember(sm) { sm?.getSensorList(Sensor.TYPE_ALL).orEmpty() }
    val proximitySensor = remember(sm) { sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY) }
    val liveValues = remember { mutableStateMapOf<Int, String>() }

    var distanceCm by remember { mutableStateOf<Float?>(null) }
    var eventCount by remember { mutableIntStateOf(0) }
    var nearTransitions by remember { mutableIntStateOf(0) }
    var wasNear by remember { mutableStateOf<Boolean?>(null) }

    DisposableEffect(sm, proximitySensor) {
        if (sm == null) return@DisposableEffect onDispose {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                liveValues[event.sensor.type] = event.values.take(3).joinToString(", ") { "%.2f".format(it) }
                if (proximitySensor != null && event.sensor.type == Sensor.TYPE_PROXIMITY) {
                    val value = event.values.firstOrNull() ?: return
                    distanceCm = value
                    eventCount++
                    val isNear = value < proximitySensor.maximumRange
                    if (wasNear != isNear) {
                        if (isNear) nearTransitions++
                        wasNear = isNear
                    }
                }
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

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = if (activeTab == 0) "${sensors.size} sensors detected" else "Near / far proximity test",
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        SegmentedOptionBar(
            options = listOf("All Sensors", "Proximity"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.testTag("sensor_tester_mode_tabs"),
        )

        if (activeTab == 0) {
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
        } else {
            if (proximitySensor == null) {
                AeroEmptyState(
                    icon = Icons.Outlined.Radar,
                    title = "Proximity sensor unavailable",
                    message = "This device does not expose a hardware TYPE_PROXIMITY sensor.",
                )
            } else {
                val dist = distanceCm
                val isNear = dist != null && dist < proximitySensor.maximumRange
                AeroCard {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(120.dp)
                                .clip(RoundedCornerShape(60.dp))
                                .background(if (isNear) c.accent.copy(alpha = 0.16f) else c.surface2)
                                .border(2.dp, if (isNear) c.accent else c.divider, RoundedCornerShape(60.dp)),
                        ) {
                            Text(
                                text = when {
                                    distanceCm == null -> "WAIT"
                                    isNear -> "NEAR"
                                    else -> "FAR"
                                },
                                color = if (isNear) c.accent else c.ink,
                                fontFamily = AeroDot,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                modifier = Modifier.testTag("proximity_state_label"),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = distanceCm?.let { "%.2f cm".format(it) } ?: "Waiting for sensor event…",
                            color = c.ink,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Move your hand near the top bezel sensor to test near/far transitions.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.5.sp,
                        )
                    }
                }

                AeroCard {
                    AeroSectionHeader(title = "Sensor Specifications")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ImageMetricTile("Max Range", "%.1f cm".format(proximitySensor.maximumRange), modifier = Modifier.weight(1f))
                        ImageMetricTile("Resolution", "%.2f cm".format(proximitySensor.resolution), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ImageMetricTile("Events", "$eventCount", modifier = Modifier.weight(1f))
                        ImageMetricTile("Near Triggers", "$nearTransitions", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    ImageMetricTile("Hardware", "${proximitySensor.vendor} · ${proximitySensor.name}", modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
