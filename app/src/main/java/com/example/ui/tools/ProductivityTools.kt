package com.example.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.data.logic.ProductivityLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

@Composable
fun WorldClockTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("clock")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val localTimeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val localDateFmt = remember { SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()) }
    val nowDate = remember(now) { Date(now) }
    val localTime = remember(nowDate) { localTimeFmt.format(nowDate) }
    val localDate = remember(nowDate) { localDateFmt.format(nowDate) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("LOCAL TIME", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 1.sp)
                Text(localTime, color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 46.sp)
                Text(localDate, color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
            }
        }

        AeroCard(contentPadding = PaddingValues(0.dp)) {
            ProductivityLogic.DEFAULT_WORLD_ZONES.forEachIndexed { idx, z ->
                val zoneTimeFmt = remember(z.timeZoneId) {
                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone(z.timeZoneId) }
                }
                val zoneDateFmt = remember(z.timeZoneId) {
                    SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone(z.timeZoneId) }
                }
                val fmtTime = remember(nowDate, zoneTimeFmt) { zoneTimeFmt.format(nowDate) }
                val fmtDate = remember(nowDate, zoneDateFmt) { zoneDateFmt.format(nowDate) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column {
                        Text(z.city, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                        Text("${z.country} · $fmtDate", color = c.muted, fontFamily = AeroSans, fontSize = 11.5.sp)
                    }
                    Text(fmtTime, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                if (idx < ProductivityLogic.DEFAULT_WORLD_ZONES.lastIndex) HorizontalDivider(color = c.divider)
            }
        }
    }
}

@Composable
fun WeatherTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("weather")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var prefs by remember { mutableStateOf(vm.storage.loadWeatherPrefs()) }
    var activeCity by remember { mutableStateOf(prefs.lastCity ?: ProductivityLogic.DEFAULT_WEATHER_CITIES.first()) }
    var report by remember { mutableStateOf<WeatherReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searchQ by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CityCoord>>(emptyList()) }

    fun fmtTemp(tempC: Double): String = if (prefs.unit == "imperial") "${"%.0f".format(tempC * 9.0 / 5.0 + 32.0)}°F" else "${"%.0f".format(tempC)}°C"

    fun load(city: CityCoord) {
        activeCity = city
        loading = true
        error = null
        prefs = prefs.copy(lastCity = city).also(vm.storage::saveWeatherPrefs)
        scope.launch {
            ProductivityLogic.fetchWeather(city).onSuccess { report = it }
                .onFailure { error = it.message ?: "Unable to fetch forecast" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(activeCity) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(
            tool.name, "Open-Meteo", { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        AeroCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroTextField(value = searchQ, onValueChange = { searchQ = it }, placeholder = "Search city…", modifier = Modifier.weight(1f))
                AeroChip(if (prefs.unit == "metric") "°C" else "°F", true, {
                    val next = if (prefs.unit == "metric") "imperial" else "metric"
                    prefs = prefs.copy(unit = next).also(vm.storage::saveWeatherPrefs)
                })
                AeroButton("Find", compact = true, onClick = {
                    if (searchQ.isNotBlank()) {
                        scope.launch {
                            ProductivityLogic.searchWeatherCities(searchQ).onSuccess { searchResults = it }
                        }
                    }
                })
            }
            if (searchResults.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                searchResults.forEach { city ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable {
                            searchResults = emptyList()
                            searchQ = ""
                            load(city)
                        }.padding(vertical = 8.dp),
                    ) {
                        Text("${city.name}${city.country?.let { ", $it" }.orEmpty()}", color = c.ink, fontFamily = AeroSans, fontSize = 13.5.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ProductivityLogic.DEFAULT_WEATHER_CITIES.forEach { city ->
                    AeroChip(city.name, activeCity.name == city.name, { load(city) })
                }
            }
        }

        if (loading && report == null) {
            AeroCard { Text("Loading forecast…", color = c.muted, fontFamily = AeroMono, fontSize = 12.5.sp) }
        }
        error?.let { AeroCard { Text(it, color = c.accent, fontFamily = AeroMono, fontSize = 12.sp) } }

        report?.let { r ->
            AeroCard {
                Text(r.city.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, letterSpacing = 1.sp)
                Text(fmtTemp(r.tempC), color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 52.sp)
                Text(r.condition, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Humidity", "${r.humidity}%", Modifier.weight(1f))
                    StatTile("Wind", "${"%.0f".format(r.windKmh)} km/h", Modifier.weight(1f))
                    StatTile("Feels Like", r.feelsLikeC?.let { fmtTemp(it) } ?: "—", Modifier.weight(1f))
                }
            }
            if (r.hourly.isNotEmpty()) {
                AeroCard {
                    AeroSectionHeader("Next 12 Hours")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        r.hourly.forEach { h ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surface2)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(h.timeLabel, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(fmtTemp(h.tempC), color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                h.precipProb?.let { Text("$it%", color = c.accent, fontFamily = AeroMono, fontSize = 9.5.sp) }
                            }
                        }
                    }
                }
            }
            if (r.daily.isNotEmpty()) {
                AeroCard {
                    AeroSectionHeader("7-Day Forecast")
                    Spacer(Modifier.height(8.dp))
                    r.daily.forEachIndexed { i, d ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text(d.dayLabel, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, modifier = Modifier.width(64.dp))
                            Text(ProductivityLogic.weatherCodeToLabel(d.weatherCode), color = c.muted, fontFamily = AeroSans, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text("${fmtTemp(d.lowC)} / ${fmtTemp(d.highC)}", color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        }
                        if (i < r.daily.lastIndex) HorizontalDivider(color = c.divider)
                    }
                }
            }
        }
    }
}

@Composable
fun StopwatchTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("stopwatch")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val sw by vm.stopwatch.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ToolScreenHeader(
            tool.name, tool.shortSubtitle, { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                Text(
                    ProductivityLogic.formatStopwatchTime(sw.elapsedMs),
                    color = if (sw.isRunning) c.ink else c.muted,
                    fontFamily = AeroDot,
                    fontWeight = FontWeight.Bold,
                    fontSize = 48.sp,
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AeroButton(
                        text = if (sw.isRunning) "Pause" else if (sw.elapsedMs > 0) "Resume" else "Start",
                        icon = if (sw.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = { if (sw.isRunning) vm.swPause() else vm.swStart() },
                        modifier = Modifier.weight(1f),
                    )
                    AeroButton("Lap", icon = Icons.Outlined.Flag, variant = AeroButtonVariant.SECONDARY, enabled = sw.elapsedMs > 0, onClick = { vm.swLap() }, modifier = Modifier.weight(1f))
                    AeroButton("Reset", icon = Icons.Outlined.RestartAlt, variant = AeroButtonVariant.GHOST, enabled = sw.elapsedMs > 0 || sw.laps.isNotEmpty(), onClick = { vm.swReset() })
                }
            }
        }

        if (sw.laps.isNotEmpty()) {
            val best = sw.laps.minByOrNull { it.lapDurationMs }?.lapNumber
            val worst = sw.laps.maxByOrNull { it.lapDurationMs }?.lapNumber
            AeroCard(modifier = Modifier.weight(1f)) {
                AeroSectionHeader(
                    title = "Laps",
                    count = "${sw.laps.size}",
                    trailing = {
                        CopyButton(ProductivityLogic.buildLapExportText(sw.laps), onCopy = { vm.copyText(it) }, label = "Export")
                    },
                )
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    sw.laps.forEachIndexed { idx, l ->
                        val color = when {
                            sw.laps.size >= 2 && l.lapNumber == best -> c.ok
                            sw.laps.size >= 2 && l.lapNumber == worst -> c.accent
                            else -> c.ink
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text("LAP ${l.lapNumber}", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                            Text("+${ProductivityLogic.formatStopwatchTime(l.lapDurationMs)}", color = color, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(ProductivityLogic.formatStopwatchTime(l.totalElapsedMs), color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                        }
                        if (idx < sw.laps.lastIndex) HorizontalDivider(color = c.divider)
                    }
                }
            }
        }
    }
}

@Composable
fun CountdownTimerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("countdown_timer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val cd by vm.countdown.collectAsStateWithLifecycle()

    val progress = if (cd.configuredMs > 0) (cd.remainingMs.toFloat() / cd.configuredMs.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, cd.tag, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(c.surface2, style = Stroke(12.dp.toPx()))
                        drawArc(if (cd.finished) c.ok else c.accent, -90f, 360f * progress, false, style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ProductivityLogic.formatCountdownTime(cd.remainingMs), color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 42.sp)
                        Text(if (cd.finished) "COMPLETE" else cd.tag.uppercase(), color = if (cd.finished) c.ok else c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AeroButton(
                        text = when {
                            cd.finished -> "Dismiss"
                            cd.isRunning -> "Pause"
                            cd.remainingMs < cd.configuredMs -> "Resume"
                            else -> "Start"
                        },
                        icon = if (cd.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = {
                            when {
                                cd.finished -> vm.cdDismissFinished()
                                cd.isRunning -> vm.cdPause()
                                else -> vm.cdStart()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AeroButton("Reset", icon = Icons.Outlined.RestartAlt, variant = AeroButtonVariant.SECONDARY, onClick = { vm.cdReset() })
                }
            }
        }

        AeroCard {
            AeroSectionHeader("Presets")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ProductivityLogic.COUNTDOWN_PRESETS.forEach { p ->
                    AeroChip(p.label, cd.configuredMs == p.ms, { vm.cdSetDuration(p.ms) })
                }
            }
            Spacer(Modifier.height(14.dp))
            AeroSectionHeader("Label")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ProductivityLogic.COUNTDOWN_TAGS.forEach { t ->
                    AeroChip(t, cd.tag == t, { vm.cdSetTag(t) })
                }
            }
        }
    }
}

@Composable
fun PomodoroTimerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("pomodoro_timer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val pm by vm.pomodoro.collectAsStateWithLifecycle()

    val progress = (pm.remainingSec.toFloat() / pm.phase.durationSec.toFloat()).coerceIn(0f, 1f)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, "${pm.sessions} sessions done", { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            PomodoroPhase.entries.forEach { phase ->
                AeroChip(phase.label, pm.phase == phase, { vm.pmSwitchPhase(phase) })
            }
        }

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(c.surface2, style = Stroke(12.dp.toPx()))
                        drawArc(c.accent, -90f, 360f * progress, false, style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ProductivityLogic.formatPomodoroTime(pm.remainingSec), color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 52.sp)
                        Text(pm.phase.label.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, letterSpacing = 1.sp)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AeroButton(
                        text = if (pm.isRunning) "Pause" else "Start ${pm.phase.label}",
                        icon = if (pm.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = { vm.pmToggle() },
                        modifier = Modifier.weight(1f),
                    )
                    AeroButton("Reset", icon = Icons.Outlined.RestartAlt, variant = AeroButtonVariant.SECONDARY, onClick = { vm.pmReset() })
                }
            }
        }
    }
}

@Composable
fun CalendarTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("calendar")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var offset by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)) }
    val snap = remember(offset, selectedDay) { ProductivityLogic.buildCalendarMonth(offset, selectedDay) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { offset-- }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month", tint = c.ink) }
                Text(snap.monthTitle, color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                IconButton(onClick = { offset++ }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month", tint = c.ink) }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { d ->
                    Text(d.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            snap.rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEach { day ->
                        val isToday = snap.isCurrentMonthDisplayed && day == snap.todayDayOfMonth
                        val isSel = day == snap.clampedSelectedDay
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) c.accent else if (isToday) c.surface2 else androidx.compose.ui.graphics.Color.Transparent)
                                .let { if (day != null) it.clickable { selectedDay = day } else it },
                        ) {
                            if (day != null) {
                                Text(
                                    text = "$day",
                                    color = if (isSel) c.onAccent else c.ink,
                                    fontFamily = AeroMono,
                                    fontWeight = if (isToday || isSel) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        AeroCard {
            Text(snap.selectedDateFormatted, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Week of Year", "W${snap.weekOfYear}", Modifier.weight(1f))
                StatTile("Day of Year", "D${snap.dayOfYear}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun DailyTasksTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("daily_tasks")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var todos by remember { mutableStateOf(vm.storage.loadTodos()) }
    var draft by remember { mutableStateOf("") }

    fun persist(next: List<TodoItem>) {
        todos = next
        vm.storage.saveTodos(next)
    }

    val doneCount = todos.count { it.isDone }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, "$doneCount/${todos.size} completed", { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroTextField(value = draft, onValueChange = { draft = it.take(ProductivityLogic.MAX_TASK_LENGTH) }, placeholder = "Add a task…", modifier = Modifier.weight(1f))
                AeroButton("Add", icon = Icons.Outlined.Add, variant = AeroButtonVariant.ACCENT, compact = true, onClick = {
                    val t = draft.trim()
                    if (t.isNotEmpty()) {
                        persist(listOf(TodoItem(UUID.randomUUID().toString(), t, false)) + todos)
                        draft = ""
                        vm.haptic(8L)
                    }
                })
            }
        }

        if (todos.isEmpty()) {
            AeroEmptyState(Icons.Outlined.CheckBox, "No tasks yet", "Add tasks to stay focused today.")
        } else {
            AeroCard(contentPadding = PaddingValues(0.dp)) {
                todos.forEachIndexed { idx, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                persist(todos.map { if (it.id == item.id) it.copy(isDone = !it.isDone) else it })
                                vm.haptic(8L)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Checkbox(
                            checked = item.isDone,
                            onCheckedChange = { checked ->
                                persist(todos.map { if (it.id == item.id) it.copy(isDone = checked) else it })
                                vm.haptic(8L)
                            },
                            colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = c.onAccent),
                        )
                        Text(
                            text = item.text,
                            color = if (item.isDone) c.muted else c.ink,
                            fontFamily = AeroSans,
                            fontSize = 14.sp,
                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { persist(todos.filterNot { it.id == item.id }) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < todos.lastIndex) HorizontalDivider(color = c.divider)
                }
            }
            if (doneCount > 0) {
                AeroButton("Clear Completed ($doneCount)", variant = AeroButtonVariant.SECONDARY, onClick = {
                    persist(todos.filterNot { it.isDone })
                })
            }
        }
    }
}
