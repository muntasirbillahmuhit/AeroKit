# AeroKit — Remaining Issues & Limitations

No P0/P1 functional, security, build, or Lint errors remain in the codebase. The items below represent verified environment constraints, intentional platform trade-offs, and non-blocking Lint warnings retained for backward compatibility or policy reasons.

---

## 1. Environment & Testing Limitations
- **Instrumented Android Tests Not Executed (`androidTest`)**: This execution environment has no Android Emulator or ADB daemon. While JVM unit and Robolectric tests (`103/103`) verify business logic, repositories, BroadcastReceivers, alarms, and Activity configuration flows under SDK 34 shadows, on-device hardware sensors (`AudioRecord`, `CameraX`, `SensorManager`), WebView JS runtime execution, and launcher widget rendering on physical OEM launchers require verification on a physical device or Android Emulator.

## 2. Non-Blocking Lint & Build Notes (Informational / Warnings)
- **`targetSdk = 34` (`OldTargetApi`)**: Retained at `34` alongside `compileSdk = 34` to preserve tested AGP 8.3.0 / Kotlin 1.9.22 / Compose 1.5.8 toolchain compatibility.
- **Release APK Signing**: `:app:assembleRelease` produces `app/build/outputs/apk/release/app-release-unsigned.apk` cleanly; production Play Store distribution requires configuring a release upload keystore at distribution time (debug builds use AGP's default debug signing).
- **Non-Critical Lint Warnings (`138` warnings in `:app:lintDebug`)**: Primarily expected `UnusedAttribute` warnings for API 25+/28+/31+ XML attributes (widget `targetCellWidth`/`maxResizeWidth`, `shortcuts.xml`, `dataExtractionRules`) when supporting `minSdk = 24`, plus upstream dependency/Compose lint advisories. Zero Lint errors remain.

## 3. Hardware & Calibration Inherent Constraints
- **Microphone Decibel Estimation (`SoundMeterScreen`)**: Android consumer devices do not expose factory SPL calibration curves via `AudioRecord`; uncalibrated readings remain relative estimates around a `94 dBFS` reference until matched by the user against a reference SPL meter.
- **Battery Charge/Current Counters (`BatteryMonitorScreen`)**: Certain OEM kernels omit optional `BatteryManager` properties (`CHARGE_COUNTER`, `CURRENT_NOW`, `ENERGY_COUNTER`); these are surfaced honestly as `"Unavailable"` on affected devices.
