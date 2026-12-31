package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.data.AppView
import com.example.data.stateKey
import com.example.state.AeroViewModel
import com.example.ui.components.AeroEmptyState
import com.example.ui.components.AppShell
import com.example.ui.screens.*
import com.example.ui.theme.AeroKitTheme
import com.example.ui.tools.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AeroViewModel = viewModel()
            val prefs by vm.themePrefs.collectAsStateWithLifecycle()
            AeroKitTheme(themeMode = prefs.themeMode) {
                AeroApp(vm)
            }
        }
    }
}

@Composable
private fun AeroApp(vm: AeroViewModel) {
    val view by vm.view.collectAsStateWithLifecycle()
    val backStack by vm.backStack.collectAsStateWithLifecycle()
    val saveableStateHolder = rememberSaveableStateHolder()
    val trackedNonTabKeys = remember { mutableSetOf<String>() }

    val activeNonTabKeys = remember(view, backStack) {
        buildSet {
            val curKey = view.stateKey()
            if (!curKey.startsWith("tab_")) add(curKey)
            backStack.forEach {
                val k = it.stateKey()
                if (!k.startsWith("tab_")) add(k)
            }
        }
    }

    LaunchedEffect(activeNonTabKeys) {
        val evicted = trackedNonTabKeys.filterNot { it in activeNonTabKeys }
        evicted.forEach {
            saveableStateHolder.removeState(it)
            trackedNonTabKeys.remove(it)
        }
        trackedNonTabKeys.addAll(activeNonTabKeys)
    }

    BackHandler(enabled = backStack.isNotEmpty()) {
        vm.goBack()
    }

    AppShell(vm = vm) {
        saveableStateHolder.SaveableStateProvider(key = view.stateKey()) {
            when (val v = view) {
                is AppView.Tab -> when (v.tab) {
                    AppTab.HOME -> HomeScreen(vm)
                    AppTab.EXPLORE -> ExploreScreen(vm)
                    AppTab.FAVORITES -> FavoritesScreen(vm)
                    AppTab.HISTORY -> HistoryScreen(vm)
                    AppTab.SETTINGS -> SettingsScreen(vm)
                }
                is AppView.Category -> CategoryToolsScreen(vm, v.categoryId)
                is AppView.SettingsSub -> SettingsSubScreen(vm, v.section)
                is AppView.Tool -> ToolRouter(vm, v.toolId, v.initialTab)
            }
        }
    }
}

@Composable
private fun ToolRouter(vm: AeroViewModel, toolId: String, initialTab: String?) {
    when (toolId) {
        // Calculators
        "basic_calculator" -> BasicCalculatorTool(vm)
        "scientific_calculator" -> ScientificCalculatorTool(vm)
        "percentage_calculator" -> PercentageCalculatorTool(vm)
        "age_calculator" -> AgeCalculatorTool(vm)

        // Converters
        "length_converter", "weight_converter", "temperature_converter", "currency_converter" ->
            ConverterTool(vm, toolId, initialTab)

        // Text
        "word_counter" -> WordCounterTool(vm)
        "case_converter" -> CaseConverterTool(vm)
        "text_cleaner" -> TextCleanerTool(vm)
        "quick_notes" -> QuickNotesTool(vm)

        // Image
        "image_compressor" -> ImageCompressorTool(vm)
        "image_resizer" -> ImageResizerTool(vm)
        "image_cropper" -> ImageCropperTool(vm)
        "color_picker" -> ColorPickerTool(vm)

        // PDF
        "merge_pdf" -> MergePdfTool(vm)
        "split_pdf" -> SplitPdfTool(vm)
        "images_to_pdf" -> ImagesToPdfTool(vm)
        "rotate_pdf" -> RotatePdfTool(vm)

        // Network
        "wifi_analyzer" -> WifiAnalyzerTool(vm)
        "speed_test" -> SpeedTestTool(vm)
        "ping_test" -> PingTestTool(vm)
        "dns_lookup" -> DnsLookupTool(vm)
        "ip_info" -> IpInfoTool(vm)
        "network_report" -> NetworkReportTool(vm)

        // Productivity
        "clock" -> WorldClockTool(vm)
        "weather" -> WeatherTool(vm)
        "stopwatch" -> StopwatchTool(vm)
        "countdown_timer" -> CountdownTimerTool(vm)
        "pomodoro_timer" -> PomodoroTimerTool(vm)
        "calendar" -> CalendarTool(vm)
        "daily_tasks" -> DailyTasksTool(vm)

        // Sensors
        "compass" -> CompassTool(vm)
        "bubble_level" -> BubbleLevelTool(vm)
        "sound_meter" -> SoundMeterTool(vm)
        "light_meter" -> LightMeterTool(vm)
        "magnetometer" -> MagnetometerTool(vm)
        "altimeter" -> AltimeterTool(vm)
        "flashlight" -> FlashlightTool(vm)

        // Developer
        "json_formatter" -> JsonFormatterTool(vm)
        "qr_generator" -> QrGeneratorTool(vm)
        "qr_scanner" -> QrScannerTool(vm)
        "password_generator" -> PasswordGeneratorTool(vm)
        "uuid_generator" -> UuidGeneratorTool(vm)
        "timestamp_converter" -> TimestampConverterTool(vm)
        "base64_encoder" -> Base64EncoderTool(vm)
        "haptic_tester" -> VibrationMeterTool(vm)

        // System
        "device_info" -> DeviceInfoTool(vm)
        "battery_monitor" -> BatteryMonitorTool(vm)
        "storage_analyzer" -> StorageAnalyzerTool(vm)
        "clear_cache" -> ClearCacheTool(vm)
        "sensor_tester" -> SensorTesterTool(vm)

        else -> AeroEmptyState(
            icon = Icons.Outlined.Build,
            title = "Tool not found",
            message = "Unknown utility ID: $toolId",
            actionLabel = "Back to Home",
            onAction = { vm.navigateTab(AppTab.HOME) },
        )
    }
}
