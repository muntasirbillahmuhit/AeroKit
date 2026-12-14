package com.example.aerokit.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.TodoItem
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ClockScreen(onBackClick: () -> Unit) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val zones = remember {
        listOf(
            "UTC" to "UTC",
            "New York" to "America/New_York",
            "London" to "Europe/London",
            "Dubai" to "Asia/Dubai",
            "Dhaka" to "Asia/Dhaka",
            "Tokyo" to "Asia/Tokyo",
            "Sydney" to "Australia/Sydney"
        )
    }

    val localTime = remember(nowMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(nowMillis))
    }
    val localDate = remember(nowMillis) {
        SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    ToolScreenScaffold(
        title = "World Clock",
        subtitle = "Live local time & global zones",
        tool = AeroTool.CLOCK,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                tintColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = localTime,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = localDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(zones, key = { it.first }) { (city, tzId) ->
            val formatted = remember(nowMillis, tzId) {
                SimpleDateFormat("HH:mm  ·  EEE, MMM d", Locale.getDefault()).apply {
                    timeZone = TimeZone.getTimeZone(tzId)
                }.format(Date(nowMillis))
            }
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(city, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(formatted, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun StopwatchScreen(onBackClick: () -> Unit) {
    var running by remember { mutableStateOf(false) }
    var accumulatedMs by remember { mutableLongStateOf(0L) }
    var startRealtime by remember { mutableLongStateOf(0L) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf(listOf<String>()) }

    LaunchedEffect(running) {
        if (running) {
            startRealtime = SystemClock.elapsedRealtime()
            while (running) {
                elapsedMs = accumulatedMs + (SystemClock.elapsedRealtime() - startRealtime)
                delay(40L)
            }
        }
    }

    fun formatElapsed(ms: Long): String {
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        val centis = (ms % 1000) / 10
        return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
    }

    ToolScreenScaffold(
        title = "Stopwatch",
        subtitle = "Precision timing with lap splits",
        tool = AeroTool.STOPWATCH,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = formatElapsed(elapsedMs),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (running) {
                                    accumulatedMs = elapsedMs
                                    running = false
                                } else {
                                    running = true
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (running) "Pause" else "Start")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (elapsedMs > 0) {
                                    laps = listOf("Lap ${laps.size + 1} — ${formatElapsed(elapsedMs)}") + laps
                                }
                            },
                            enabled = elapsedMs > 0,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Lap")
                        }
                        OutlinedButton(
                            onClick = {
                                running = false
                                accumulatedMs = 0L
                                elapsedMs = 0L
                                laps = emptyList()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }

        items(laps, key = { it }) { lap ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = lap,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}

@Composable
fun CountdownTimerScreen(onBackClick: () -> Unit) {
    var totalSeconds by rememberSaveable { mutableIntStateOf(5 * 60) }
    var remainingSeconds by rememberSaveable { mutableIntStateOf(5 * 60) }
    var isRunning by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                isRunning = false
            }
        }
    }

    val display = String.format(Locale.US, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)

    ToolScreenScaffold(
        title = "Countdown Timer",
        subtitle = "Custom presets & quick countdown",
        tool = AeroTool.TIMER,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 5, 10, 15, 30).forEach { mins ->
                    LiquidGlassChip(
                        label = "${mins}m",
                        selected = !isRunning && totalSeconds == mins * 60 && remainingSeconds == mins * 60,
                        onClick = {
                            isRunning = false
                            totalSeconds = mins * 60
                            remainingSeconds = mins * 60
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = display,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 52.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { isRunning = !isRunning },
                            enabled = remainingSeconds > 0,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (isRunning) "Pause" else "Start")
                        }
                        FilledTonalButton(
                            onClick = {
                                remainingSeconds += 60
                                totalSeconds = maxOf(totalSeconds, remainingSeconds)
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("+1m")
                        }
                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                remainingSeconds = totalSeconds
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PomodoroTimerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    var remainingSecs by remember { mutableIntStateOf(WidgetDataRepository.getPomodoroRemaining(context)) }
    var isRunning by remember { mutableStateOf(WidgetDataRepository.isPomodoroRunning(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            remainingSecs = WidgetDataRepository.getPomodoroRemaining(context)
            isRunning = WidgetDataRepository.isPomodoroRunning(context)
            delay(500L)
        }
    }

    val timerDisplay = String.format(Locale.US, "%02d:%02d", remainingSecs / 60, remainingSecs % 60)

    ToolScreenScaffold(
        title = "Pomodoro Timer",
        subtitle = "Synced with Home Screen widget",
        tool = AeroTool.POMODORO,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isRunning) "FOCUS SESSION ACTIVE" else "READY TO FOCUS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = timerDisplay,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 52.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                WidgetDataRepository.togglePomodoro(context)
                                isRunning = WidgetDataRepository.isPomodoroRunning(context)
                                remainingSecs = WidgetDataRepository.getPomodoroRemaining(context)
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (isRunning) "Pause" else "Start Focus")
                        }
                        OutlinedButton(
                            onClick = {
                                WidgetDataRepository.resetPomodoro(context)
                                isRunning = false
                                remainingSecs = WidgetDataRepository.getPomodoroRemaining(context)
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarScreen(onBackClick: () -> Unit) {
    val today = remember { Calendar.getInstance() }
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    var selectedDay by rememberSaveable { mutableIntStateOf(today.get(Calendar.DAY_OF_MONTH)) }

    val displayCal = remember(monthOffset) {
        (today.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val monthTitle = remember(displayCal) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(displayCal.time)
    }
    val daysInMonth = displayCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = displayCal.get(Calendar.DAY_OF_WEEK) - 1 // 0..6 (Sun..Sat)

    val selectedDateInfo = remember(displayCal, selectedDay) {
        val clamped = selectedDay.coerceIn(1, daysInMonth)
        val cal = (displayCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, clamped) }
        val formatted = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(cal.time)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        Triple(formatted, week, dayOfYear)
    }

    ToolScreenScaffold(
        title = "Calendar",
        subtitle = "Monthly date & week inspector",
        tool = AeroTool.CALENDAR,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { monthOffset -= 1 }) { Text("← Prev") }
                        Text(monthTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        TextButton(onClick = { monthOffset += 1 }) { Text("Next →") }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { wd ->
                            Text(
                                text = wd,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val cells = List(firstDayOfWeek) { null } + (1..daysInMonth).toList()
                    for (row in cells.chunked(7)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (i in 0 until 7) {
                                val day = row.getOrNull(i)
                                if (day == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(42.dp))
                                } else {
                                    val isToday = monthOffset == 0 && day == today.get(Calendar.DAY_OF_MONTH)
                                    val isSelected = day == selectedDay.coerceIn(1, daysInMonth)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                            )
                                            .clickable { selectedDay = day },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = day.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                tintColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column {
                    Text(selectedDateInfo.first, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Week ${selectedDateInfo.second}  ·  Day ${selectedDateInfo.third} of year",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DailyTasksScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    var todos by remember { mutableStateOf(WidgetDataRepository.getTodos(context)) }
    var newTaskText by rememberSaveable { mutableStateOf("") }

    ToolScreenScaffold(
        title = "Daily Tasks",
        subtitle = "Synced with Home Screen To-Do widget",
        tool = AeroTool.TASKS,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTaskText,
                    onValueChange = { newTaskText = it },
                    label = { Text("Add a new task") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (newTaskText.isNotBlank()) {
                            WidgetDataRepository.addTodo(context, newTaskText)
                            todos = WidgetDataRepository.getTodos(context)
                            newTaskText = ""
                        }
                    },
                    enabled = newTaskText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text("Add")
                }
            }
        }

        items(todos, key = { it.id }) { todo: TodoItem ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                onClick = {
                    WidgetDataRepository.toggleTodo(context, todo.id)
                    todos = WidgetDataRepository.getTodos(context)
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = todo.isDone,
                        onCheckedChange = {
                            WidgetDataRepository.toggleTodo(context, todo.id)
                            todos = WidgetDataRepository.getTodos(context)
                        }
                    )
                    Text(
                        text = todo.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDecoration = if (todo.isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (todo.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            WidgetDataRepository.removeTodo(context, todo.id)
                            todos = WidgetDataRepository.getTodos(context)
                        }
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
