# AeroKit

AeroKit is a local-first, monochrome utility toolbox built natively for **Android** with **Kotlin** and **Jetpack Compose** (Material 3). It organizes **53 everyday, developer, media, network, productivity, sensor, and system utilities** into 10 categories with persistent preferences, favorites, usage history, notes, tasks, and JSON backup/restore.

## Included Categories (53 Tools)

- **Calculators (4)**: Basic Calculator, Scientific Calculator (bundled AeroSci WebView engine), Percentage Calculator, Age Calculator
- **Converters (4)**: Length, Weight, Temperature, and Live Currency Converter
- **Text Tools (4)**: Word Counter, Case Converter, Text Cleaner, Quick Notes
- **Image Tools (4)**: Image Compressor, Image Resizer, Image Cropper, Color Picker
- **PDF Tools (4)**: Merge PDF, Split PDF, Images to PDF, Rotate PDF (native `PdfDocument` / `PdfRenderer`)
- **Network (6)**: Wi-Fi Analyzer, Speed Test, Ping Test, DNS Lookup (DoH), IP Info, Network Report
- **Productivity (7)**: World Clock, Live Weather (Open-Meteo), Stopwatch, Countdown Timer, Pomodoro Timer, Calendar, Daily Tasks
- **Sensors (7)**: Compass, Bubble Level, Sound Meter, Light Meter, Magnetometer, Altimeter, Flashlight
- **Developer Tools (8)**: JSON Formatter, QR/Barcode Generator (ZXing), QR Scanner (CameraX + ZXing), Password Generator, UUID Generator, Timestamp Converter, Base64 Encoder, Haptic Tester / Vibration Meter
- **Device & System (5)**: Device Info, Battery Monitor, Storage Analyzer, Clear Cache, Sensor Tester

## Design & Architecture

- **Theme**: High-contrast monochrome with signal-red accent (`#D71920` light / `#E53935` dark) and bundled fonts (`Space Grotesk`, `JetBrains Mono`, `DotGothic16`).
- **State & Storage**: MVVM with `AeroViewModel` and `StateFlow`, persistent `SharedPreferences` storage (`AeroStorage`), and JSON backup/restore.
- **Media & Files**: Uses zero broad storage permissions via Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`OpenDocument` / `CreateDocument`).
- **Hardware & Sensors**: Direct access to Android `SensorManager`, `CameraManager` torch, `AudioRecord`, `Vibrator`, `BatteryManager`, `WifiManager`, `DisplayManager`, and CameraX.

## Permissions & External APIs

- Optional runtime permissions are requested only when opening the corresponding tool: `CAMERA` (QR Scanner / Flashlight), `RECORD_AUDIO` (Sound Meter), and `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (Wi-Fi details / local weather lookup).
- Install-time permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `VIBRATE`.
- Public HTTPS APIs are queried only when invoked: `open.er-api.com` / `api.frankfurter.app` (currency), `api.open-meteo.com` / `geocoding-api.open-meteo.com` (weather), `cloudflare-dns.com` / `dns.google` (DoH DNS), `ipwho.is` / `api64.ipify.org` (IP info), and `speed.cloudflare.com` (speed & ping tests).

## Device Notes

- Sensor tools (barometer/altimeter, magnetometer, ambient light sensor, compass) and flashlight depend on the physical hardware present on your device and degrade gracefully when unavailable.
- Live network, currency, and weather tools require an active internet connection.

## Build

```bash
./gradlew :app:assembleDebug
```

GitHub Actions also builds separate debug and signed release APK artifacts on pushes to `main`, `v*` tags, and manual runs. Configure the repository Actions secrets `KEYSTORE_BASE64` (Base64-encoded JKS), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`aerokit`), and `KEY_PASSWORD` to enable release builds. The workflow verifies the signed APK before uploading it.
