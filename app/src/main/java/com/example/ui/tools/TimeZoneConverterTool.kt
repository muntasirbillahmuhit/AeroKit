package com.example.ui.tools

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ToolRegistry
import com.example.data.logic.TimeZoneCity
import com.example.data.logic.TimeZoneConversionResult
import com.example.data.logic.TimeZoneLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun TimeZoneConverterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("timezone_converter")!! }

    val initialNow = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(initialNow.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(initialNow.get(Calendar.MONTH)) }
    var day by remember { mutableIntStateOf(initialNow.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableIntStateOf(initialNow.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initialNow.get(Calendar.MINUTE)) }

    var fromCity by remember { mutableStateOf(TimeZoneLogic.DEFAULT_FROM) }
    var toCity by remember { mutableStateOf(TimeZoneLogic.DEFAULT_TO) }
    var result by remember { mutableStateOf<TimeZoneConversionResult?>(null) }

    var pickingTarget by remember { mutableStateOf<String?>(null) } // "from" or "to"

    val formattedInputDate = remember(year, month, day) {
        val cal = Calendar.getInstance().apply { set(year, month, day) }
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(cal.time)
    }
    val formattedInputTime = remember(hour, minute) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    fun openDatePicker() {
        DatePickerDialog(
            ctx,
            { _, y, m, d ->
                year = y
                month = m
                day = d
                result = null
            },
            year,
            month,
            day,
        ).show()
    }

    fun openTimePicker() {
        TimePickerDialog(
            ctx,
            { _, h, min ->
                hour = h
                minute = min
                result = null
            },
            hour,
            minute,
            false,
        ).show()
    }

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        // Date & Time Pickers Card
        ImageSettingsCard(title = "Date & Time") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PickerTile(
                    label = "DATE",
                    value = formattedInputDate,
                    icon = Icons.Outlined.CalendarToday,
                    onClick = { openDatePicker() },
                    modifier = Modifier.weight(1f).testTag("tz_date_picker"),
                )
                PickerTile(
                    label = "TIME",
                    value = formattedInputTime,
                    icon = Icons.Outlined.AccessTime,
                    onClick = { openTimePicker() },
                    modifier = Modifier.weight(1f).testTag("tz_time_picker"),
                )
            }
        }

        // From / Swap / To Card
        ImageSettingsCard(title = "Time Zones") {
            CitySelectorRow(
                label = "FROM",
                city = fromCity,
                onClick = { pickingTarget = "from" },
                modifier = Modifier.testTag("tz_from_selector"),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
            ) {
                HorizontalDivider(color = c.divider)
                IconButton(
                    onClick = {
                        val tmp = fromCity
                        fromCity = toCity
                        toCity = tmp
                        result = null
                        vm.haptic(8L)
                    },
                    modifier = Modifier
                        .background(c.surface, RoundedCornerShape(24.dp))
                        .testTag("tz_swap_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapVert,
                        contentDescription = "Swap time zones",
                        tint = c.accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            CitySelectorRow(
                label = "TO",
                city = toCity,
                onClick = { pickingTarget = "to" },
                modifier = Modifier.testTag("tz_to_selector"),
            )
        }

        AeroButton(
            text = "Convert Time",
            icon = Icons.Outlined.Schedule,
            variant = AeroButtonVariant.ACCENT,
            onClick = {
                result = TimeZoneLogic.convert(
                    year = year,
                    monthZeroBased = month,
                    dayOfMonth = day,
                    hourOfDay = hour,
                    minute = minute,
                    fromZoneId = fromCity.zoneId,
                    toZoneId = toCity.zoneId,
                )
                vm.haptic(10L)
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tz_convert_button"),
        )

        // Result card shown ONLY after conversion
        result?.let { res ->
            ImageSettingsCard(title = "${toCity.flag} ${toCity.city}", count = res.targetOffsetLabel) {
                Text(
                    text = res.formattedTime,
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = res.formattedDate,
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 14.sp,
                    )
                    res.dayShiftLabel?.let { shift ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.accent.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = shift,
                                color = c.accent,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("From Offset", res.sourceOffsetLabel, Modifier.weight(1f))
                    ImageMetricTile("Difference", res.diffLabel, Modifier.weight(1f))
                }
            }
        }
    }

    pickingTarget?.let { target ->
        CityPickerDialog(
            title = if (target == "from") "Select Source Time Zone" else "Select Target Time Zone",
            selectedZoneId = if (target == "from") fromCity.zoneId else toCity.zoneId,
            onDismiss = { pickingTarget = null },
            onSelect = { chosen ->
                if (target == "from") fromCity = chosen else toCity = chosen
                result = null
                pickingTarget = null
            },
        )
    }
}

@Composable
private fun PickerTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
            Text(label, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 0.6.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            color = c.ink,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun CitySelectorRow(
    label: String,
    city: TimeZoneCity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(city.flag, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = c.muted, fontFamily = AeroMono, fontSize = 9.5.sp, letterSpacing = 0.6.sp)
            Text(
                text = city.label,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = city.zoneId,
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Select city", tint = c.muted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CityPickerDialog(
    title: String,
    selectedZoneId: String,
    onDismiss: () -> Unit,
    onSelect: (TimeZoneCity) -> Unit,
) {
    val c = AeroTheme.colors
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) { TimeZoneLogic.filterCities(query) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(title, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = c.muted, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            AeroSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search country, city, or zone",
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                items(filtered, key = { "${it.zoneId}_${it.city}" }) { city ->
                    val selected = city.zoneId == selectedZoneId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) c.accent.copy(alpha = 0.1f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { onSelect(city) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text(city.flag, fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = city.label,
                                color = if (selected) c.accent else c.ink,
                                fontFamily = AeroSans,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 13.5.sp,
                            )
                            Text(city.zoneId, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                        }
                        if (selected) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
