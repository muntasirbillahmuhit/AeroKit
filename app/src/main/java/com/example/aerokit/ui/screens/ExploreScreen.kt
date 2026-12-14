package com.example.aerokit.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors

data class ToolItem(
    val name: String,
    val desc: String,
    val category: String,
    val iconTool: AeroTool = AeroTool.resolveForName(name, category)
)

@Composable
fun ExploreScreen(
    onToolClick: (String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val tools = remember {
        listOf(
            ToolItem("Basic Calculator", "Perform quick calculations", "calculator", AeroTool.CALCULATOR),
            ToolItem("Scientific Calculator", "Advanced mathematical functions", "calculator", AeroTool.SCIENTIFIC_CALCULATOR),
            ToolItem("Percentage Calculator", "Calculate percentages and discounts", "calculator", AeroTool.PERCENTAGE),
            ToolItem("Age Calculator", "Calculate age from date of birth", "calculator", AeroTool.AGE_CALCULATOR),
            ToolItem("Length Converter", "Convert length units", "converter", AeroTool.UNIT_CONVERTER),
            ToolItem("Weight Converter", "Convert weight and mass", "converter", AeroTool.UNIT_CONVERTER),
            ToolItem("Temperature Converter", "Convert Celsius, Fahrenheit, Kelvin", "converter", AeroTool.TEMPERATURE_CONVERTER),
            ToolItem("Currency Converter", "Convert currencies with live market rates", "converter", AeroTool.CURRENCY_CONVERTER),
            ToolItem("Clock", "World time and live clock", "productivity", AeroTool.CLOCK),
            ToolItem("Stopwatch", "Measure elapsed time", "productivity", AeroTool.STOPWATCH),
            ToolItem("Countdown Timer", "Set a precise countdown", "productivity", AeroTool.TIMER),
            ToolItem("Pomodoro Timer", "Focus with work sessions", "productivity", AeroTool.POMODORO),
            ToolItem("Calendar", "Browse dates and upcoming schedules", "productivity", AeroTool.CALENDAR),
            ToolItem("Daily Tasks", "Manage to-do checklists", "productivity", AeroTool.TASKS),
            ToolItem("Quick Notes", "Capture notes and snippets", "developer", AeroTool.NOTES),
            ToolItem("Word Counter", "Count words and characters", "text", AeroTool.TEXT_TOOLS),
            ToolItem("Case Converter", "Change text letter case", "text", AeroTool.TEXT_TOOLS),
            ToolItem("Text Cleaner", "Remove extra spaces and lines", "text", AeroTool.TEXT_TOOLS),
            ToolItem("Image Compressor", "Reduce image file size", "image", AeroTool.IMAGE_TOOLS),
            ToolItem("Image Resizer", "Resize images", "image", AeroTool.IMAGE_TOOLS),
            ToolItem("Image Cropper", "Crop photos", "image", AeroTool.IMAGE_TOOLS),
            ToolItem("Color Picker", "Pick colors from images", "image", AeroTool.COLOR_PICKER),
            ToolItem("Merge PDF", "Combine multiple PDF files", "pdf", AeroTool.PDF_TOOLS),
            ToolItem("Split PDF", "Extract PDF pages", "pdf", AeroTool.PDF_TOOLS),
            ToolItem("Compress PDF", "Reduce PDF file size", "pdf", AeroTool.PDF_TOOLS),
            ToolItem("Internet Speed Test", "Measure connection speed", "network", AeroTool.SPEED_TEST),
            ToolItem("Weather", "View local forecast & conditions", "network", AeroTool.WEATHER),
            ToolItem("IP Information", "View network IP details", "network", AeroTool.NETWORK_TOOLS),
            ToolItem("Battery Information", "Check battery health & charge status", "developer", AeroTool.BATTERY_INFO),
            ToolItem("Device Information", "Inspect hardware, RAM & storage", "developer", AeroTool.DEVICE_INFO),
            ToolItem("QR Generator", "Generate scannable QR codes", "developer", AeroTool.QR_GENERATOR),
            ToolItem("Password Generator", "Create strong random passwords", "developer", AeroTool.PASSWORD_GENERATOR),
            ToolItem("JSON Formatter", "Format and validate JSON data", "developer", AeroTool.JSON_FORMATTER),
            ToolItem("Timestamp Converter", "Convert Unix timestamps & dates", "developer", AeroTool.TIMESTAMP_CONVERTER),
            ToolItem("Base64 Encoder", "Encode and decode Base64", "developer", AeroTool.BASE64),
            ToolItem("UUID Generator", "Generate unique identifiers", "developer", AeroTool.UUID_GENERATOR)
        )
    }

    val filteredTools = remember(searchQuery) {
        tools.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.desc.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Explore tools",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Everything you need, organized in one place.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input"),
                placeholder = { Text("Search tools...") },
                leadingIcon = {
                    AeroActionIcon(vector = AeroVectors.Search, contentDescription = null)
                },
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "All tools",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${filteredTools.size} tools",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(filteredTools, key = { it.name }) { tool ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onToolClick(tool.category, tool.name) },
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AeroToolIcon(
                        tool = tool.iconTool,
                        size = 44.dp,
                        cornerRadius = 13.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tool.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = tool.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AeroActionIcon(
                        vector = AeroVectors.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
