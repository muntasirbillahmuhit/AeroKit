# AeroKit

AeroKit is a local-first, monochrome utility toolbox built natively for **Android** with **Kotlin** and **Jetpack Compose** (Material 3). It organizes **88 everyday, developer, media, network, productivity, sensor, and system utilities** into 10 categories with persistent preferences, favorites, usage history, notes, tasks, and JSON backup/restore.

## Included Categories (88 Tools)

- **Calculators (7)**: Basic Calculator, Scientific Calculator (bundled AeroSci WebView engine), Percentage Calculator, Age Calculator, BMI Calculator, Unit Price Calculator, Date Difference
- **Converters (4)**: Length, Weight, Temperature, and Live Currency Converter
- **Text Tools (8)**: Word Counter, Case Converter, Text Cleaner, Quick Notes, Text to Speech & Speech to Text, Text Encryption (PBKDF2 + AES-GCM v2, legacy AES-CBC decrypt, Base64, SHA-256), Translator, Text Diff & Integrity (line diff + SHA-256 check)
- **Image Tools (8)**: Image Compressor, Image Resizer, Image Cropper, Color Picker & Palette (picker, blender, and palette extractor), Image Format Converter, EXIF & Metadata Cleaner (view EXIF + sanitize copy), Image Blur Tool, Contrast Checker
- **PDF Tools (6)**: Merge PDF, Split PDF, Images to PDF, Rotate PDF, Document Scanner, PDF Compressor
- **Network (10)**: Wi-Fi Analyzer (overview + live connectivity events), Speed Test, Ping Test, DNS Lookup (DoH), IP Info, Network Report, Subnet Calculator, HTTP Header Inspector, MAC Address Lookup, TLS Checker
- **Productivity (11)**: World Clock, Live Weather (Open-Meteo), Precision Stopwatch, Countdown Timer, Calendar, Daily Tasks, Voice Recorder (M4A/AAC), Video to Audio, Time Zone Converter, Audio Tag Editor, Video Thumbnail
- **Sensors (10)**: Digital Compass (heading + magnetometer calibration), Bubble Level, Sound Meter, Light Meter, Magnetometer, Altimeter, Flashlight (Rear / Screen / Strobe / SOS), Tone Generator, Step Tracker, GPS Satellite Monitor
- **Developer Tools (11)**: JSON Formatter, QR Generator (text/URL + Wi-Fi QR), QR Scanner & Safety (with risk inspection and confirm-before-open), Password Generator, UUID Generator, Timestamp Converter, Base64 Encoder, Vibration Meter, File Hash Generator, TOTP Generator, Random Generator
- **Device & System (13)**: Device Information, Battery Monitor, Storage Analyzer, Sensor Tester (all sensors + proximity tester), Root Checker, Location Detector, APK Analyzer, App Manager, File Inspector, Refresh Rate Monitor, Camera Tester, Multi-Touch Tester, USB OTG Detector

The educational **Secure Deletion Guide** is available under **Settings → About → Secure Deletion Guide**.

## Design & Architecture

- **Theme**: High-contrast monochrome with signal-red accent (`#D71920` light / `#E53935` dark) and bundled fonts (`Space Grotesk`, `JetBrains Mono`, `DotGothic16`).
- **Shared Layout & Components**: Unified `StandardToolScreen`, `StandardToolHeader`, and `ToolInfoBanner` in `ui/components/StandardToolLayout.kt`, plus shared MIME constants in `data/AeroConstants.kt`.
- **Encryption**: `TextToolsLogic` derives keys using PBKDF2-HMAC-SHA256 (random 16-byte salt, 600,000 iterations) and encrypts with AES-GCM (random 12-byte IV, 128-bit authentication tag) prefixed with `v2:`. Legacy unprefixed AES-CBC payloads can still be decrypted and are explicitly labelled as legacy.
- **State & Storage**: MVVM with `AeroViewModel` and `StateFlow`, persistent `SharedPreferences` storage (`AeroStorage`), and JSON backup/restore. Legacy merged tool IDs redirect cleanly to their target tools (and optional tabs); deleted tool IDs are safely ignored.
- **Media & Files**: Uses zero broad storage permissions via Android Photo Picker (`PickVisualMedia`), Storage Access Framework (`OpenDocument` / `CreateDocument`), and `FileProvider` for sharing recorded audio.
- **Hardware & Sensors**: Direct access to Android `SensorManager`, `CameraManager` torch, `AudioRecord`, `MediaRecorder`, `Vibrator`, `BatteryManager`, `WifiManager`, `ConnectivityManager`, `DisplayManager`, and CameraX.

## Permissions & External APIs

- Optional runtime permissions are requested only when opening the corresponding tool: `CAMERA` (QR Scanner / Camera Tester), `RECORD_AUDIO` (Sound Meter / Speech to Text / Voice Recorder), `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (Wi-Fi details / local weather / Location Detector / GPS Satellite Monitor), and `ACTIVITY_RECOGNITION` (Step Tracker).
- Install-time permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `VIBRATE`, `QUERY_ALL_PACKAGES` (used by App Manager to list installed user and system apps).
- Public HTTPS APIs are queried only when invoked: `open.er-api.com` / `api.frankfurter.app` (currency), `api.open-meteo.com` / `geocoding-api.open-meteo.com` (weather), `cloudflare-dns.com` / `dns.google` (DoH DNS), `ipwho.is` / `api64.ipify.org` (IP info), `speed.cloudflare.com` (speed & ping tests), and Google Translate / MyMemory (online translation).

## Device Notes

- Sensor tools (barometer/altimeter, magnetometer, ambient light sensor, proximity, compass, step counter) and flashlight depend on the physical hardware present on your device and degrade gracefully when unavailable.
- Live network, currency, weather, and online translation tools require an active internet connection.
- Offline time zone conversion uses Android's built-in IANA `TimeZone` / `Calendar` database (API 24+).

## Build & Test

```bash
./gradlew :app:testDebugUnitTest :app:lint :app:assembleDebug
```

GitHub Actions builds, verifies, and uploads the Debug APK on pushes to `main`, `v*` tags, and manual runs even when signing secrets are not set. Configure the repository Actions secrets `KEYSTORE_BASE64` (Base64-encoded JKS), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`aerokit`), and `KEY_PASSWORD` to also enable signed release APK builds and R8 verification.

## License

AeroKit is licensed under the [MIT License](LICENSE).
