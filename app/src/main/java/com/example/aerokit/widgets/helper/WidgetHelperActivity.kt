package com.example.aerokit.widgets.helper

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.MainActivity
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.LiquidGlassBackdrop
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.widgets.glance.*
import com.example.aerokit.widgets.providers.*

data class WidgetInfoItem(
    val title: String,
    val description: String,
    val size: String,
    val toolIcon: AeroTool,
    val providerClass: Class<*>
)

class WidgetHelperActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val widgetList = listOf(
            WidgetInfoItem("Calculator", "Interactive quick keypad + scientific mode", "3x3", AeroTool.CALCULATOR, CalculatorWidgetReceiver::class.java),
            WidgetInfoItem("Digital Clock", "Continuous live ticking clock with full date", "2x1", AeroTool.CLOCK, DigitalClockAppWidgetProvider::class.java),
            WidgetInfoItem("Analog Clock", "Classic analog dial with live moving hands", "2x2", AeroTool.CLOCK, AnalogClockAppWidgetProvider::class.java),
            WidgetInfoItem("Stopwatch", "Live chronometer with start, stop, and reset", "3x2", AeroTool.STOPWATCH, StopwatchAppWidgetProvider::class.java),
            WidgetInfoItem("Pomodoro Focus", "Focus countdown timer with break modes", "2x2", AeroTool.POMODORO, PomodoroWidgetReceiver::class.java),
            WidgetInfoItem("Daily Tasks", "Interactive checklist with instant task toggling", "2x2", AeroTool.TASKS, TodoListWidgetReceiver::class.java),
            WidgetInfoItem("Quick Notes", "Recent note preview and fast thought capture", "2x2", AeroTool.NOTES, NotesWidgetReceiver::class.java),
            WidgetInfoItem("Battery & Device", "Battery %, charging status, storage, and RAM", "2x2", AeroTool.BATTERY_INFO, BatteryWidgetReceiver::class.java),
            WidgetInfoItem("Developer Tools", "Instant UUID generator, Unix time, and dev tools", "2x2", AeroTool.DEVELOPER_TOOLS, DevToolsWidgetReceiver::class.java),
            WidgetInfoItem("Unit Converter", "Quick unit, mass, and currency shortcuts", "2x2", AeroTool.UNIT_CONVERTER, ConverterWidgetReceiver::class.java),
            WidgetInfoItem("Weather & Network", "Current weather conditions and network speed", "2x2", AeroTool.WEATHER, WeatherWidgetReceiver::class.java),
            WidgetInfoItem("Quick Launch Grid", "Fast 1-tap launcher for top AeroKit tools", "2x1", AeroTool.WIDGETS, QuickShortcutsWidgetReceiver::class.java),
            WidgetInfoItem("Configurable Utility", "Customizable theme, accent color, and tool", "2x2", AeroTool.SETTINGS, UniversalWidgetReceiver::class.java)
        )

        setContent {
            AeroKitTheme {
                LiquidGlassBackdrop {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            cornerRadius = 22.dp,
                            elevated = true,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AeroActionIcon(
                                    vector = AeroVectors.ArrowBack,
                                    contentDescription = "Back",
                                    onClick = { finish() }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "AeroKit Widgets",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        WidgetHelperScreen(
                            widgets = widgetList,
                            modifier = Modifier.weight(1f),
                            onPinWidget = { item ->
                                pinWidget(item.providerClass)
                            },
                            onOpenMainApp = {
                                startActivity(Intent(this@WidgetHelperActivity, MainActivity::class.java))
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    private fun pinWidget(providerClass: Class<*>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = getSystemService(AppWidgetManager::class.java)
            val myProvider = ComponentName(this, providerClass)
            if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                appWidgetManager.requestPinAppWidget(myProvider, null, null)
                Toast.makeText(this, "Requesting launcher to place widget...", Toast.LENGTH_SHORT).show()
                return
            }
        }
        Toast.makeText(this, "Long-press your home screen, tap Widgets, and drag AeroKit widget.", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun WidgetHelperScreen(
    widgets: List<WidgetInfoItem>,
    modifier: Modifier = Modifier,
    onPinWidget: (WidgetInfoItem) -> Unit,
    onOpenMainApp: () -> Unit
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Step-by-step Launcher Guide Banner
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                tintColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AeroActionIcon(
                            vector = AeroVectors.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            size = 24.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "How to add widgets to Home Screen",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("1. Return to your Android Home Screen.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("2. Long-press any empty space (or long-press the AeroKit app icon).", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("3. Tap 'Widgets' from the popup menu.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("4. Select 'AeroKit' and drag your preferred widget to your screen.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("5. Resize freely (1x1, 2x1, 2x2, 3x2, 4x2) to fit your layout.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Available AeroKit Widgets (${widgets.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TextButton(onClick = onOpenMainApp) {
                    Text("Open App →")
                }
            }
        }

        items(widgets) { item ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AeroToolIcon(tool = item.toolIcon, size = 42.dp, cornerRadius = 13.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = item.size,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    FilledTonalButton(
                        onClick = { onPinWidget(item) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Pin", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
