# AeroKit

AeroKit is a local-first, monochrome utility toolbox built natively for **Android** with **Kotlin** and **Jetpack Compose** (Material 3). It organizes **63 everyday, developer, media, network, productivity, sensor, and system utilities** into 10 categories with persistent preferences, favorites, usage history, notes, tasks, and JSON backup/restore.

## Included Categories (63 Tools)

- **Calculators (5)**: Basic Calculator, Scientific Calculator (bundled AeroSci WebView engine), Percentage Calculator, Age Calculator, BMI Calculator
- **Converters (4)**: Length, Weight, Temperature, and Live Currency Converter
- **Text Tools (8)**: Word Counter, Case Converter, Text Cleaner, Quick Notes, Text to Speech & Speech to Text, Text Repeater, Text Encryption (AES-128 / AES-256 / Base64 / SHA-256), Translator
- **Image Tools (4)**: Image Compressor, Image Resizer, Image Cropper, Color Picker & Blender
- **PDF Tools (4)**: Merge PDF, Split PDF, Images to PDF, Rotate PDF (native `PdfDocument` / `PdfRenderer`)
- **Network (6)**: Wi-Fi Analyzer, Speed Test, Ping Test, DNS Lookup (DoH), IP Info, Network Report
- **Productivity (8)**: World Clock, Live Weather (Open-Meteo), Precision Stopwatch, Countdown Timer, Calendar, Daily Tasks, Voice Recorder (M4A/AAC), Time Zone Converter
- **Sensors (9)**: Digital Compass, Bubble Level, Sound Meter, Light Meter, Magnetometer, Altimeter, Flashlight (Rear / Screen / Strobe / SOS), Tone Generator, Step Tracker
- **Developer Tools (8)**: JSON Formatter, QR Generator (ZXing), QR Scanner & Studio (CameraX + ZXing), Password Generator, UUID Generator, Timestamp Converter, Base64 Encoder, Vibration Meter
- **Device & System (7)**: Device Information, Battery Monitor, Storage Analyzer, Clear Cache, Sensor Tester, Root Checker, Location Detector

## Design & Architecture

- **Theme**: High-contrast monochrome with signal-red accent (`#D71920` light / `#E53935` dark) and bundled fonts (`Space Grotesk`, `JetBrains Mono`, `DotGothic16`).
- **Shared Layout & Components**: Unified `StandardToolScreen`, `StandardToolHeader`, and `ToolInfoBanner` in `ui/components/StandardToolLayout.kt`, plus shared MIME constants in `data/AeroConstants.kt`.
- **State & Storage**: MVVM with `AeroViewModel` and `StateFlow`, persistent `SharedPreferences` storage (`AeroStorage`), and JSON backup/restore.
- **Media & Files**: Uses zero broad storage permissions via Android Photo Picker (`PickVisualMedia`), Storage Access Framework (`OpenDocument` / `CreateDocument`), and `FileProvider` for sharing recorded audio.
- **Hardware & Sensors**: Direct access to Android `SensorManager`, `CameraManager` torch, `AudioRecord`, `MediaRecorder`, `Vibrator`, `BatteryManager`, `WifiManager`, `DisplayManager`, `StorageStatsManager`, and CameraX.

## Permissions & External APIs

- Optional runtime permissions are requested only when opening the corresponding tool: `CAMERA` (QR Scanner), `RECORD_AUDIO` (Sound Meter / Speech to Text / Voice Recorder), `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (Wi-Fi details / local weather / Location Detector), and `ACTIVITY_RECOGNITION` (Step Tracker).
- Special system access (user-enabled in Android Settings): Usage Access (`PACKAGE_USAGE_STATS`) and optional Accessibility Service for Clear Cache.
- Install-time permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `VIBRATE`, `QUERY_ALL_PACKAGES` (Clear Cache installed-app list).
- Public HTTPS APIs are queried only when invoked: `open.er-api.com` / `api.frankfurter.app` (currency), `api.open-meteo.com` / `geocoding-api.open-meteo.com` (weather), `cloudflare-dns.com` / `dns.google` (DoH DNS), `ipwho.is` / `api64.ipify.org` (IP info), `speed.cloudflare.com` (speed & ping tests), and Google Translate / MyMemory (online translation).

## Device Notes

- Sensor tools (barometer/altimeter, magnetometer, ambient light sensor, compass, step counter) and flashlight depend on the physical hardware present on your device and degrade gracefully when unavailable.
- Live network, currency, weather, and online translation tools require an active internet connection.
- Offline time zone conversion uses Android's built-in IANA `TimeZone` / `Calendar` database (API 24+).

## Build & Test

```bash
./gradlew :app:testDebugUnitTest :app:lint :app:assembleDebug
```

GitHub Actions builds, verifies, and uploads the Debug APK on pushes to `main`, `v*` tags, and manual runs even when signing secrets are not set. Configure the repository Actions secrets `KEYSTORE_BASE64` (Base64-encoded JKS), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`aerokit`), and `KEY_PASSWORD` to also enable signed release APK builds and R8 verification.

## License

AeroKit is licensed under the [MIT License](LICENSE).
