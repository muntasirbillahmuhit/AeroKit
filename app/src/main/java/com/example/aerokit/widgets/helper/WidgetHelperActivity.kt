package com.example.aerokit.widgets.helper

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.MainActivity
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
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
            WidgetInfoItem("Calculator", "Interactive arithmetic keypad with instant result", "3x3 / 4x2", AeroTool.CALCULATOR, CalculatorWidgetReceiver::class.java),
            WidgetInfoItem("Stopwatch", "Live chronometer with zero background battery drain", "3x2", AeroTool.STOPWATCH, StopwatchAppWidgetProvider::class.java),
            WidgetInfoItem("Countdown Timer", "Countdown timer with 1m, 5m, 15m, 25m presets", "2x2", AeroTool.TIMER, CountdownTimerWidgetReceiver::class.java),
            WidgetInfoItem("Pomodoro Focus", "25-minute deep focus timer with break mode", "2x2", AeroTool.POMODORO, PomodoroWidgetReceiver::class.java),
            WidgetInfoItem("Battery Monitor", "Battery %, charging state, and system telemetry", "2x2", AeroTool.BATTERY_INFO, BatteryWidgetReceiver::class.java),
            WidgetInfoItem("Storage Analyzer", "Real device storage: used, available, and capacity", "2x2", AeroTool.STORAGE_ANALYZER, StorageWidgetReceiver::class.java),
            WidgetInfoItem("Digital Clock", "System-synced 12h/24h time and full date display", "2x1", AeroTool.CLOCK, DigitalClockAppWidgetProvider::class.java),
            WidgetInfoItem("Analog Clock", "Minimalist analog clock dial with real-time hands", "2x2", AeroTool.CLOCK, AnalogClockAppWidgetProvider::class.java),
            WidgetInfoItem("Network Monitor", "Active connection type, status, and local IP info", "2x2", AeroTool.NETWORK_TOOLS, NetworkWidgetReceiver::class.java),
            WidgetInfoItem("Weather & Net", "Cached Open-Meteo telemetry and live network status", "2x2", AeroTool.WEATHER, WeatherWidgetReceiver::class.java),
            WidgetInfoItem("Daily Tasks", "Interactive task checklist with instant checkoff", "2x2", AeroTool.TASKS, TodoListWidgetReceiver::class.java),
            WidgetInfoItem("Quick Notes", "Recent captured note preview and quick creation", "2x2", AeroTool.NOTES, NotesWidgetReceiver::class.java),
            WidgetInfoItem("Unit Converter", "Quick launch tiles for Length, Weight, Temp, and FX", "2x2", AeroTool.UNIT_CONVERTER, ConverterWidgetReceiver::class.java),
            WidgetInfoItem("DevTools", "Live UUID v4 & Epoch generator with quick studio links", "2x2", AeroTool.DEVELOPER_TOOLS, DevToolsWidgetReceiver::class.java),
            WidgetInfoItem("Quick Launch", "Fast 1-tap monochrome launcher grid for top tools", "2x1", AeroTool.WIDGETS, QuickShortcutsWidgetReceiver::class.java),
            WidgetInfoItem("Configurable Utility", "Customizable tool, theme, and title per instance", "2x2", AeroTool.SETTINGS, UniversalWidgetReceiver::class.java)
        )

        ThemePreferencesRepository.ensureLoaded(this)

        setContent {
            val themePrefs by ThemePreferencesRepository.preferencesFlow.collectAsStateWithLifecycle()
            val darkTheme = ThemePreferencesRepository.resolveDarkTheme(themePrefs.themeMode, isSystemInDarkTheme())
            AeroKitTheme(
                darkTheme = darkTheme,
                dynamicColor = themePrefs.dynamicColor
            ) {
                val palette = AeroThemeTokens.palette
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                ) {
                    AeroTopBar(
                        title = "Widget System",
                        subtitle = "HOME SCREEN INTEGRATIONS",
                        onBackClick = { finish() }
                    )

                    WidgetHelperScreen(
                        widgets = widgetList,
                        modifier = Modifier.weight(1f),
                        onPinWidget = { item ->
                            val pinned = AeroWidgetManager.requestPinWidget(this@WidgetHelperActivity, item.providerClass)
                            if (!pinned) {
                                android.widget.Toast.makeText(
                                    this@WidgetHelperActivity,
                                    "Pinning not supported by launcher. Long-press Home Screen -> Widgets -> AeroKit.",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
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

@Composable
fun WidgetHelperScreen(
    widgets: List<WidgetInfoItem>,
    modifier: Modifier = Modifier,
    onPinWidget: (WidgetInfoItem) -> Unit,
    onOpenMainApp: () -> Unit
) {
    val palette = AeroThemeTokens.palette

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Guide Card
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "HOW TO PLACE WIDGETS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Tap 'PIN' next to any widget below to place on your Home Screen.\n" +
                                "2. Or long-press any empty space on your Android Home Screen.\n" +
                                "3. Tap 'Widgets' -> 'AeroKit' -> drag to your screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AVAILABLE WIDGETS (${widgets.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.textSecondary
                )
                TextButton(onClick = onOpenMainApp) {
                    Text(
                        text = "OPEN APP ↗",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.accent
                    )
                }
            }
        }

        items(widgets) { item ->
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AeroToolIcon(tool = item.toolIcon, size = 36.dp, cornerRadius = 8.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.surfaceSecondary
                            ) {
                                Text(
                                    text = item.size,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontSize = 9.sp
                                    ),
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = { onPinWidget(item) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.surfaceSecondary,
                            contentColor = palette.textPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "PIN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}
