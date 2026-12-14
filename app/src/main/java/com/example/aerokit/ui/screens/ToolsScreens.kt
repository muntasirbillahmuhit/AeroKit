package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import kotlinx.coroutines.delay

@Composable
fun NetworkScreen() {
    var speed by remember { mutableStateOf("--") }
    var testing by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AeroToolIcon(tool = AeroTool.NETWORK_TOOLS, size = 48.dp, cornerRadius = 15.dp)
                Column {
                    Text(
                        text = "Network tools",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Check your connection and network details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AeroToolIcon(tool = AeroTool.SPEED_TEST, size = 44.dp, cornerRadius = 14.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("INTERNET SPEED TEST", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(RoundedCornerShape(80.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = speed,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp
                                )
                            )
                            Text(text = "Mbps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            if (!testing) {
                                testing = true
                                speed = "94.5"
                                testing = false
                            }
                        },
                        enabled = !testing,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (testing) "Testing..." else "Start speed test")
                    }
                }
            }
        }

        item {
            val networkUtilities = remember {
                listOf(
                    Triple("Weather Forecast", "Conditions & humidity", AeroTool.WEATHER),
                    Triple("IP Information", "Public IP & DNS info", AeroTool.NETWORK_TOOLS)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                networkUtilities.forEach { (title, subtitle, iconTool) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AeroToolIcon(tool = iconTool, size = 42.dp, cornerRadius = 13.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            AeroActionIcon(vector = AeroVectors.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageScreen() {
    val imageTools = remember {
        listOf(
            Triple("Image Compressor", "Reduce file size with high clarity", AeroTool.IMAGE_TOOLS),
            Triple("Image Resizer", "Resize dimensions accurately", AeroTool.IMAGE_TOOLS),
            Triple("Color Picker", "Extract hex & RGB palettes", AeroTool.COLOR_PICKER)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AeroToolIcon(tool = AeroTool.IMAGE_TOOLS, size = 48.dp, cornerRadius = 15.dp)
                Column {
                    Text(
                        text = "Image tools",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Simple tools for everyday image tasks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AeroToolIcon(tool = AeroTool.IMAGE_TOOLS, size = 58.dp, cornerRadius = 18.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Select an image", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("Choose a photo to begin compressor, resizer, or cropper.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { }, shape = RoundedCornerShape(14.dp)) {
                        Text("Select image")
                    }
                }
            }
        }

        items(imageTools, key = { it.first }) { (name, desc, toolIcon) ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AeroToolIcon(tool = toolIcon, size = 42.dp, cornerRadius = 13.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PdfScreen() {
    val pdfTools = remember { listOf("Merge PDF", "Split PDF", "Compress PDF", "Images to PDF", "Rotate PDF") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AeroToolIcon(tool = AeroTool.PDF_TOOLS, size = 48.dp, cornerRadius = 15.dp)
                Column {
                    Text(
                        text = "PDF tools",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Manage documents in one place.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(pdfTools, key = { it }) { tool ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AeroToolIcon(tool = AeroTool.PDF_TOOLS, size = 42.dp, cornerRadius = 13.dp)
                    Text(
                        text = tool,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    AeroActionIcon(vector = AeroVectors.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
fun ProductivityScreen() {
    var secondsLeft by remember { mutableIntStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        while (isRunning && secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
            if (secondsLeft == 0) {
                isRunning = false
            }
        }
    }

    val timerDisplay = String.format(java.util.Locale.US, "%02d:%02d", secondsLeft / 60, secondsLeft % 60)

    val suiteTools = remember {
        listOf(
            Triple("Digital & World Clock", "Time zones and live time", AeroTool.CLOCK),
            Triple("Stopwatch", "Precision lap timing", AeroTool.STOPWATCH),
            Triple("Calendar", "Schedule & upcoming dates", AeroTool.CALENDAR),
            Triple("Daily Tasks", "Synced with home screen widget", AeroTool.TASKS)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AeroToolIcon(tool = AeroTool.STOPWATCH, size = 48.dp, cornerRadius = 15.dp)
                Column {
                    Text(
                        text = "Time & productivity",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Make every minute count.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AeroToolIcon(tool = AeroTool.TIMER, size = 44.dp, cornerRadius = 14.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("FOCUS TIMER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = timerDisplay,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 48.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { isRunning = !isRunning },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (isRunning) "Pause" else "Start focus")
                        }
                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                secondsLeft = 25 * 60
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }

        items(suiteTools, key = { it.first }) { (title, subtitle, toolIcon) ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AeroToolIcon(tool = toolIcon, size = 42.dp, cornerRadius = 13.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun DeveloperScreen() {
    val devTools = remember {
        listOf(
            Triple("JSON Formatter", "Validate & pretty-print JSON", AeroTool.JSON_FORMATTER),
            Triple("QR Generator", "Create QR codes cleanly", AeroTool.QR_GENERATOR),
            Triple("Password Generator", "Cryptographic random strings", AeroTool.PASSWORD_GENERATOR),
            Triple("UUID Generator", "Generate v4 unique IDs", AeroTool.UUID_GENERATOR),
            Triple("Timestamp Converter", "Epoch seconds to ISO dates", AeroTool.TIMESTAMP_CONVERTER),
            Triple("Base64 Encoder", "Encode and decode payloads", AeroTool.BASE64),
            Triple("Quick Notes", "Local persistent scratchpad", AeroTool.NOTES),
            Triple("Battery Information", "Charge rate & telemetry", AeroTool.BATTERY_INFO),
            Triple("Device Information", "RAM, storage & hardware", AeroTool.DEVICE_INFO)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AeroToolIcon(tool = AeroTool.DEVELOPER_TOOLS, size = 48.dp, cornerRadius = 15.dp)
                Column {
                    Text(
                        text = "Developer tools",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Utilities for developers and engineers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(devTools, key = { it.first }) { (tool, subtitle, iconTool) ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AeroToolIcon(tool = iconTool, size = 42.dp, cornerRadius = 13.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tool, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AeroActionIcon(vector = AeroVectors.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}
