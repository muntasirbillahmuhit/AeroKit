package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.TodoItem
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDisplayNumericStyle
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ClockScreen(onBackClick: () -> Unit) {
    val palette = AeroThemeTokens.palette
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
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                        Text(
                            text = "LOCAL TIME",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.2.sp
                            ),
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = localTime,
                        style = AeroDisplayNumericStyle.copy(fontSize = 48.sp),
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = localDate.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = AeroMonoFontFamily
                        ),
                        color = palette.textSecondary
                    )
                }
            }
        }

        item {
            AeroSectionHeader(
                title = "World Zones",
                count = "${zones.size}",
                showAccentDot = true
            )
        }

        items(zones, key = { it.first }) { (city, tzId) ->
            val timePart = remember(nowMillis, tzId) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                    timeZone = TimeZone.getTimeZone(tzId)
                }.format(Date(nowMillis))
            }
            val datePart = remember(nowMillis, tzId) {
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply {
                    timeZone = TimeZone.getTimeZone(tzId)
                }.format(Date(nowMillis))
            }
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = city,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = datePart.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = timePart,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun StopwatchScreen(onBackClick: () -> Unit) {
    PrecisionTimerScreen(initialTab = 0, onBackClick = onBackClick)
}

@Composable
fun CountdownTimerScreen(onBackClick: () -> Unit) {
    PrecisionTimerScreen(initialTab = 1, onBackClick = onBackClick)
}

@Composable
fun PomodoroTimerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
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
        subtitle = "25-minute deep focus timer",
        tool = AeroTool.POMODORO,
        onBackClick = onBackClick
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                borderColor = if (isRunning) palette.accent else palette.divider,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isRunning) palette.accent else palette.textSecondary)
                        )
                        Text(
                            text = if (isRunning) "FOCUS SESSION ACTIVE" else "READY TO FOCUS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isRunning) palette.accent else palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = timerDisplay,
                        style = AeroDisplayNumericStyle.copy(fontSize = 56.sp),
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = {
                                WidgetDataRepository.togglePomodoro(context)
                                isRunning = WidgetDataRepository.isPomodoroRunning(context)
                                remainingSecs = WidgetDataRepository.getPomodoroRemaining(context)
                            },
                            useAccent = isRunning,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isRunning) "Pause" else "Start Focus")
                        }
                        AeroSecondaryButton(
                            onClick = {
                                WidgetDataRepository.resetPomodoro(context)
                                isRunning = false
                                remainingSecs = WidgetDataRepository.getPomodoroRemaining(context)
                            },
                            modifier = Modifier.weight(1f)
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
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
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
    val firstDayOfWeek = displayCal.get(Calendar.DAY_OF_WEEK) - 1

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
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { monthOffset -= 1 }) {
                            Text(
                                text = "PREV",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textPrimary
                            )
                        }
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        TextButton(onClick = { monthOffset += 1 }) {
                            Text(
                                text = "NEXT",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textPrimary
                            )
                        }
                    }

                    AeroDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { wd ->
                            Text(
                                text = wd,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textSecondary,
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
                                    val bgColor = when {
                                        isSelected && isToday -> palette.accent
                                        isSelected -> palette.textPrimary
                                        isToday -> palette.surfaceSecondary
                                        else -> Color.Transparent
                                    }
                                    val textColor = when {
                                        isSelected && isToday -> Color.White
                                        isSelected -> if (darkTheme) Color(0xFF101010) else Color.White
                                        isToday -> palette.accent
                                        else -> palette.textPrimary
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bgColor)
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(1.dp, palette.accent, RoundedCornerShape(10.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { selectedDay = day },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = day.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = AeroMonoFontFamily,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = textColor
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
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = selectedDateInfo.first,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "WEEK ${selectedDateInfo.second}  ·  DAY ${selectedDateInfo.third} OF YEAR",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun DailyTasksScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var todos by remember { mutableStateOf(WidgetDataRepository.getTodos(context)) }
    var newTaskText by rememberSaveable { mutableStateOf("") }

    ToolScreenScaffold(
        title = "Daily Tasks",
        subtitle = "Organize your daily checklist",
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
                    placeholder = { Text("Add a new task...") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.textPrimary,
                        unfocusedBorderColor = palette.divider,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface
                    )
                )
                AeroPrimaryButton(
                    onClick = {
                        if (newTaskText.isNotBlank()) {
                            WidgetDataRepository.addTodo(context, newTaskText)
                            todos = WidgetDataRepository.getTodos(context)
                            newTaskText = ""
                        }
                    },
                    enabled = newTaskText.isNotBlank(),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text("Add")
                }
            }
        }

        if (todos.isEmpty()) {
            item {
                AeroEmptyState(
                    icon = AeroVectors.Tasks,
                    title = "No tasks yet",
                    message = "Add your first task above to keep track of daily items."
                )
            }
        } else {
            item {
                val doneCount = todos.count { it.isDone }
                AeroSectionHeader(
                    title = "Checklist",
                    count = "$doneCount/${todos.size}",
                    showAccentDot = true
                )
            }

            items(todos, key = { it.id }) { todo: TodoItem ->
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    onClick = {
                        WidgetDataRepository.toggleTodo(context, todo.id)
                        todos = WidgetDataRepository.getTodos(context)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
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
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.accent,
                                uncheckedColor = palette.textSecondary,
                                checkmarkColor = Color.White
                            )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = todo.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (todo.isDone) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (todo.isDone) palette.textSecondary else palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        AeroActionIcon(
                            vector = AeroVectors.Delete,
                            contentDescription = "Remove task",
                            tint = palette.accent,
                            onClick = {
                                WidgetDataRepository.removeTodo(context, todo.id)
                                todos = WidgetDataRepository.getTodos(context)
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class CityCoord(val name: String, val lat: Double, val lon: Double)

private data class WeatherReport(
    val city: String,
    val tempC: Double,
    val humidity: Int,
    val windKmh: Double,
    val condition: String
)

private fun weatherCodeToLabel(code: Int): String = when (code) {
    0 -> "Clear sky"
    1, 2, 3 -> "Partly cloudy"
    45, 48 -> "Foggy"
    51, 53, 55, 61, 63, 65 -> "Rain"
    71, 73, 75 -> "Snow"
    80, 81, 82 -> "Rain showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Variable conditions"
}

@Composable
fun WeatherScreen(onBackClick: () -> Unit) {
    val palette = AeroThemeTokens.palette
    val cities = remember {
        listOf(
            CityCoord("Dhaka", 23.8103, 90.4125),
            CityCoord("London", 51.5072, -0.1276),
            CityCoord("New York", 40.7128, -74.0060),
            CityCoord("Tokyo", 35.6762, 139.6503),
            CityCoord("Dubai", 25.2048, 55.2708)
        )
    }
    var selectedCityIndex by rememberSaveable { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<WeatherReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    LaunchedEffect(selectedCityIndex) {
        val city = cities[selectedCityIndex]
        loading = true
        errorMsg = null
        val loaded = withContext(Dispatchers.IO) {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                        "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val body = try {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val current = JSONObject(body).getJSONObject("current")
                Result.success(
                    WeatherReport(
                        city = city.name,
                        tempC = current.getDouble("temperature_2m"),
                        humidity = current.getInt("relative_humidity_2m"),
                        windKmh = current.getDouble("wind_speed_10m"),
                        condition = weatherCodeToLabel(current.optInt("weather_code", -1))
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        loading = false
        loaded.onSuccess { fetched ->
            report = fetched
            com.example.aerokit.data.WidgetDataRepository.saveCachedWeather(
                context = context,
                city = fetched.city,
                tempC = fetched.tempC,
                condition = fetched.condition,
                humidity = fetched.humidity,
                windKmh = fetched.windKmh
            )
        }.onFailure { errorMsg = "Unable to fetch live weather: ${it.message ?: "Offline"}" }
    }

    ToolScreenScaffold(
        title = "Weather",
        subtitle = "LIVE OPEN-METEO TELEMETRY",
        tool = AeroTool.WEATHER,
        onBackClick = onBackClick,
        toolId = "weather"
    ) {
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(cities) { idx, city ->
                    AeroChip(
                        label = city.name,
                        selected = selectedCityIndex == idx,
                        onClick = { selectedCityIndex = idx }
                    )
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val currentReport = report
                    if (loading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            Text(
                                text = "Loading forecast for ${cities[selectedCityIndex].name}...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else if (currentReport != null) {
                        val r = currentReport
                        Text(
                            text = r.city.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f°C", r.tempC),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = r.condition,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.accent
                        )
                        AeroDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AeroStatBox(
                                label = "Humidity",
                                value = "${r.humidity}%",
                                modifier = Modifier.weight(1f)
                            )
                            AeroStatBox(
                                label = "Wind",
                                value = String.format(Locale.US, "%.1f km/h", r.windKmh),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    errorMsg?.let {
                        AeroInfoNoticeCard(text = it, isError = true)
                    }
                }
            }
        }
    }
}

