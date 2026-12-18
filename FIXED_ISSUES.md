# AeroKit — Fixed Issues Log

All issues listed below were confirmed in source code, repaired surgically while preserving existing features/architecture, and verified via automated tests, builds, and Android Lint.

---

## 1. Build & Release Configuration
- **Missing ProGuard rules (`app/proguard-rules.pro`)**: Created ProGuard/R8 keep rules for `@JavascriptInterface` (`CalculatorScreen` / `SpeedTestScreen`), Gson `@SerializedName` / Retrofit models (`CurrencyRepository`, `IpInfoRepository`), and `kotlinx.serialization` classes, enabling clean `:app:assembleRelease` shrinking.

## 2. Security, Manifest, Shortcuts & WebViews
- **Exported Stopwatch Broadcast Mutation (`StopwatchAppWidgetProvider`, `AndroidManifest.xml`)**: Removed `ACTION_START`/`ACTION_STOP`/`ACTION_RESET` intent-filter actions from the exported `StopwatchAppWidgetProvider` and routed widget button `PendingIntent`s to a dedicated non-exported `StopwatchControlReceiver` (`android:exported="false"`).
- **Broken Static Shortcut Target Packages (`app/src/main/res/xml/shortcuts.xml`)**: Updated `android:targetPackage` on all 4 shortcuts from the library namespace (`com.example.aerokit`) to the real `applicationId` (`com.aistudio.aerokit.kxmpzq`).
- **Uptime-Anchored Backup Leakage (`backup_rules.xml`, `data_extraction_rules.xml`, `AndroidManifest.xml`)**: Excluded `aerokit_stopwatch_prefs.xml`, `aerokit_timer_prefs.xml`, and transient `aerokit_currency_cache.xml` from cloud/device backup extraction.
- **Over-Permissive WebViews (`CalculatorScreen.kt`, `NetworkToolsScreens.kt`)**: Disabled `allowContentAccess`, `allowFileAccessFromFileURLs`, and `allowUniversalAccessFromFileURLs`; restricted `CalculatorScreen` navigation to `file:///android_asset/` and whitelisted `speedtest.html`, `speedtest.js`, and `speedtest_worker.js` in `SpeedTestScreen`'s `shouldInterceptRequest`.

## 3. Timers, Stopwatch & Exact Alarms
- **In-Memory Loss on Process Death / Reboot (`PrecisionTimerEngine.kt`, `MainActivity.kt`, `WidgetSystemReceiver.kt`)**: Persisted stopwatch state, laps, and countdown state to `aerokit_timer_prefs`, wired `ensureLoaded` at app launch, and implemented `restoreAfterBootOrPackageUpdate` using wall-clock delta recovery on `BOOT_COMPLETED` / package replacement.
- **Unchecked Exact Alarm & Broken Cancellation (`TimerAlarmReceiver.kt`, `AndroidManifest.xml`, `PrecisionTimerScreen.kt`)**: Added `SCHEDULE_EXACT_ALARM` manifest permission, `canScheduleExactAlarms()` guard with `setAndAllowWhileIdle` fallback + UI prompt, `FLAG_NO_CREATE` cancellation in `cancelBackupAlarm`, and state synchronization (`markCountdownFinishedFromAlarm`).

## 4. Home Screen Widgets
- **Silent Config Failures & Invalid IDs (`WidgetConfigureActivity.kt`)**: Rejected invalid or unbound `appWidgetId`s with `RESULT_CANCELED`; surfaced update errors inline instead of returning `RESULT_OK` prematurely.
- **Universal Widget Theme & Live Previews (`UniversalConfigurableGlanceWidget.kt`)**: Switched to `loadWidgetConfigForGlance` + `resolveWidgetColors` for system dark/light awareness, added `"stopwatch"` and `"timer"` previews, and read `StateFlow` snapshots outside Glance composition (fixing 2 Lint `StateFlowValueCalledInComposition` errors).
- **Widget Sync & Touch Targets (`WidgetActions.kt`, `TodoListGlanceWidget.kt`, `BatteryGlanceWidget.kt`)**: Synced `CountdownTimerGlanceWidget` from `PomodoroActionCallback`, expanded todo task click targets to the full row, and added error logging in `BatteryWidgetReceiver`.

## 5. Navigation & Hardware Accuracy
- **Unvalidated Deep-Link Routes (`MainActivity.kt`)**: Added `resolveSafeNavigationRoute` with fallback to `Screen.Home.route`, guaranteed `pendingRouteFlow.value = null`, and logged navigation errors.
- **Hardcoded Fake Telemetry Fallbacks (`WidgetDataRepository.kt`, `StorageGlanceWidget.kt`, `BatteryGlanceWidget.kt`)**: Removed fake fallback metrics (`85%`, `"28 GB / 64 GB"`, `"3.2 / 6.0 GB"`) in favor of explicit unavailable states (`-1`, `"Unavailable"`, `N/A`) when system APIs cannot supply data.
- **Sound Meter Calibration Clarity (`SoundMeterScreen.kt`)**: Distinguished `"est. dB (uncalibrated)"` from `"dB SPL (calibrated)"` and added hardware calibration guidance.

## 6. Kotlin Quality & Performance
- **Unsafe `!!` Assertions (`CompassScreen.kt`, `ProductivityToolsScreens.kt`)**: Replaced `lockedHeadingDeg!!` and `report!!` with local immutable smart-cast bindings.
- **Compiler Warnings (`OtherScreens.kt`, `AeroHaptics.kt`)**: Removed unused `darkTheme`/`onThemeChanged` parameters from `SettingsScreen` and adopted `VibratorManager` on Android 12+ (`API 31+`) in `AeroHaptics`.
- **Silent Exception Swallowing (`WidgetDataRepository.kt`, `FavoritesRepository.kt`, `RecentToolsRepository.kt`)**: Added `Log.w` warnings on JSON parse and widget broadcast failures.
- **Main-Thread & Scope Optimization (`SoundMeterScreen.kt`, `WidgetDataRepository.kt`)**: Throttled `SoundMeterScreen` UI dispatches to `>= 75 ms` intervals and consolidated `notifyWidgetsChanged` onto a single `SupervisorJob() + Dispatchers.IO` debounced (`120 ms`) updater.
