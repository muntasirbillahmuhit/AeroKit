package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.data.AppView
import com.example.data.NavDirection
import com.example.data.ToolRegistry
import com.example.data.stateKey
import com.example.state.AeroViewModel
import com.example.ui.components.AeroEmptyState
import com.example.ui.components.AeroSplashOverlay
import com.example.ui.components.AppShell
import com.example.ui.screens.*
import com.example.ui.theme.AeroKitTheme
import com.example.ui.theme.AeroTheme
import com.example.ui.tools.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Immediately hand off from the system splash window to the matching Compose launch surface.
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                runCatching { splashScreenView.remove() }
            }
        }
        enableEdgeToEdge()
        val isColdStart = savedInstanceState == null
        setContent {
            val vm: AeroViewModel = viewModel()
            val prefs by vm.themePrefs.collectAsStateWithLifecycle()
            var showSplash by rememberSaveable { mutableStateOf(isColdStart) }

            AeroKitTheme(
                themeMode = prefs.themeMode,
                reducedMotion = prefs.reducedMotion,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AeroApp(vm)
                    AeroSplashOverlay(
                        visible = showSplash,
                        onFinished = { showSplash = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun AeroApp(vm: AeroViewModel) {
    val view by vm.view.collectAsStateWithLifecycle()
    val backStack by vm.backStack.collectAsStateWithLifecycle()
    val navDirection by vm.navDirection.collectAsStateWithLifecycle()
    val reducedMotion = AeroTheme.reducedMotion
    val saveableStateHolder = rememberSaveableStateHolder()
    val trackedNonTabKeys = remember { mutableSetOf<String>() }

    val transition = updateTransition(targetState = view, label = "aero_nav_transition")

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

    // Evict popped non-tab keys only after the exit animation completes so exiting screens keep their state.
    LaunchedEffect(transition.isRunning, activeNonTabKeys) {
        if (!transition.isRunning) {
            val evicted = trackedNonTabKeys.filterNot { it in activeNonTabKeys }
            evicted.forEach {
                saveableStateHolder.removeState(it)
                trackedNonTabKeys.remove(it)
            }
            trackedNonTabKeys.addAll(activeNonTabKeys)
        }
    }

    BackHandler(enabled = backStack.isNotEmpty()) {
        vm.goBack()
    }

    AppShell(vm = vm) {
        transition.AnimatedContent(
            contentKey = { it.stateKey() },
            transitionSpec = {
                val spec = if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    when (navDirection) {
                        NavDirection.PUSH -> {
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 5 } +
                                fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 7 } +
                                    fadeOut(tween(180)))
                        }
                        NavDirection.POP -> {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 7 } +
                                fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 5 } +
                                    fadeOut(tween(180)))
                        }
                        NavDirection.TAB -> {
                            (fadeIn(tween(190, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(210, easing = FastOutSlowInEasing))) togetherWith
                                fadeOut(tween(130))
                        }
                    }
                }
                spec.using(SizeTransform(clip = false))
            },
        ) { target ->
            saveableStateHolder.SaveableStateProvider(key = target.stateKey()) {
                when (target) {
                    is AppView.Tab -> when (target.tab) {
                        AppTab.HOME -> HomeScreen(vm)
                        AppTab.EXPLORE -> ExploreScreen(vm)
                        AppTab.FAVORITES -> FavoritesScreen(vm)
                        AppTab.HISTORY -> HistoryScreen(vm)
                        AppTab.SETTINGS -> SettingsScreen(vm)
                    }
                    is AppView.Category -> CategoryToolsScreen(vm, target.categoryId)
                    is AppView.SettingsSub -> SettingsSubScreen(vm, target.section)
                    is AppView.Tool -> ToolRouter(vm, target.toolId, target.initialTab)
                }
            }
        }
    }
}

@Composable
private fun ToolRouter(vm: AeroViewModel, toolId: String, initialTab: String?) {
    val resolved = remember(toolId, initialTab) {
        val pair = ToolRegistry.resolveToolTarget(toolId) ?: return@remember null
        pair.first.id to (initialTab ?: pair.second)
    }
    if (resolved == null) {
        AeroEmptyState(
            icon = Icons.Outlined.Build,
            title = "Tool unavailable",
            message = "This utility has been removed or is not available.",
            actionLabel = "Back to Home",
            onAction = { vm.navigateTab(AppTab.HOME) },
        )
        return
    }
    val (activeToolId, activeTab) = resolved
    when (activeToolId) {
        // Calculators
        "basic_calculator" -> BasicCalculatorTool(vm)
        "scientific_calculator" -> ScientificCalculatorTool(vm)
        "percentage_calculator" -> PercentageCalculatorTool(vm)
        "age_calculator" -> AgeCalculatorTool(vm)
        "bmi_calculator" -> BmiCalculatorTool(vm)
        "unit_price_calculator" -> UnitPriceCalculatorTool(vm)
        "date_difference_calculator" -> DateDifferenceTool(vm)

        // Converters
        "length_converter", "weight_converter", "temperature_converter", "currency_converter" ->
            ConverterTool(vm, activeToolId, activeTab)

        // Text
        "word_counter" -> WordCounterTool(vm)
        "case_converter" -> CaseConverterTool(vm)
        "text_cleaner" -> TextCleanerTool(vm)
        "quick_notes" -> QuickNotesTool(vm)
        "text_to_speech" -> TextToSpeechTool(vm)
        "text_encryption" -> TextEncryptionTool(vm)
        "translator" -> TranslatorTool(vm)
        "text_diff_checker" -> TextDiffCheckerTool(vm, activeTab)

        // Image
        "image_compressor" -> ImageCompressorTool(vm)
        "image_resizer" -> ImageResizerTool(vm)
        "image_cropper" -> ImageCropperTool(vm)
        "color_picker" -> ColorPickerTool(vm, activeTab)
        "image_converter" -> ImageConverterTool(vm)
        "metadata_cleaner" -> MetadataCleanerTool(vm, activeTab)
        "image_blur" -> ImageBlurTool(vm)
        "contrast_checker" -> ContrastCheckerTool(vm)

        // PDF
        "merge_pdf" -> MergePdfTool(vm)
        "split_pdf" -> SplitPdfTool(vm)
        "images_to_pdf" -> ImagesToPdfTool(vm)
        "rotate_pdf" -> RotatePdfTool(vm)
        "document_scanner" -> DocumentScannerTool(vm)
        "pdf_compressor" -> PdfCompressorTool(vm)

        // Network
        "wifi_analyzer" -> WifiAnalyzerTool(vm, activeTab)
        "speed_test" -> SpeedTestTool(vm)
        "ping_test" -> PingTestTool(vm)
        "dns_lookup" -> DnsLookupTool(vm)
        "ip_info" -> IpInfoTool(vm)
        "network_report" -> NetworkReportTool(vm)
        "subnet_calculator" -> SubnetCalculatorTool(vm)
        "http_header_inspector" -> HttpHeaderInspectorTool(vm)
        "mac_address_lookup" -> MacAddressLookupTool(vm)
        "tls_checker" -> TlsCheckerTool(vm)

        // Productivity
        "clock" -> WorldClockTool(vm)
        "weather" -> WeatherTool(vm)
        "stopwatch" -> StopwatchTool(vm)
        "countdown_timer" -> CountdownTimerTool(vm)
        "calendar" -> CalendarTool(vm)
        "daily_tasks" -> DailyTasksTool(vm)
        "voice_recorder" -> VoiceRecorderTool(vm)
        "video_to_audio" -> VideoToAudioTool(vm)
        "timezone_converter" -> TimeZoneConverterTool(vm)
        "audio_tag_editor" -> AudioTagEditorTool(vm)
        "video_thumbnail_extractor" -> VideoThumbnailExtractorTool(vm)

        // Sensors
        "compass" -> CompassTool(vm, activeTab)
        "bubble_level" -> BubbleLevelTool(vm)
        "sound_meter" -> SoundMeterTool(vm)
        "light_meter" -> LightMeterTool(vm)
        "magnetometer" -> MagnetometerTool(vm)
        "altimeter" -> AltimeterTool(vm)
        "flashlight" -> FlashlightTool(vm)
        "tone_generator" -> ToneGeneratorTool(vm)
        "step_tracker" -> StepTrackerTool(vm)
        "gps_satellite_monitor" -> GpsSatelliteMonitorTool(vm)

        // Developer
        "json_formatter" -> JsonFormatterTool(vm)
        "qr_generator" -> QrGeneratorTool(vm, activeTab)
        "qr_scanner" -> QrScannerTool(vm)
        "password_generator" -> PasswordGeneratorTool(vm)
        "uuid_generator" -> UuidGeneratorTool(vm)
        "timestamp_converter" -> TimestampConverterTool(vm)
        "base64_encoder" -> Base64EncoderTool(vm)
        "haptic_tester" -> VibrationMeterTool(vm)
        "file_hash" -> FileHashTool(vm)
        "totp_generator" -> TotpGeneratorTool(vm)
        "random_number_generator" -> RandomNumberGeneratorTool(vm)

        // System
        "device_info" -> DeviceInfoTool(vm)
        "battery_monitor" -> BatteryMonitorTool(vm)
        "storage_analyzer" -> StorageAnalyzerTool(vm)
        "sensor_tester" -> SensorTesterTool(vm, activeTab)
        "root_checker" -> RootCheckerTool(vm)
        "location_detector" -> LocationDetectorTool(vm)
        "apk_analyzer" -> ApkAnalyzerTool(vm)
        "app_manager" -> AppManagerTool(vm)
        "file_inspector" -> FileInspectorTool(vm)
        "refresh_rate_monitor" -> RefreshRateMonitorTool(vm)
        "camera_tester" -> CameraTesterTool(vm)
        "multi_touch_tester" -> MultiTouchTesterTool(vm)
        "usb_otg_detector" -> UsbOtgDetectorTool(vm)

        else -> AeroEmptyState(
            icon = Icons.Outlined.Build,
            title = "Tool not found",
            message = "Unknown utility ID: $activeToolId",
            actionLabel = "Back to Home",
            onAction = { vm.navigateTab(AppTab.HOME) },
        )
    }
}
