# AeroKit — Android Utility Toolbox

AeroKit is a fast, offline-first, all-in-one utility toolbox built natively for Android using **Kotlin**, **Jetpack Compose**, and **Material Design 3**. It bundles **56 precision tools** across **10 categories**, **16 home-screen widgets**, a centralized **Smart Permission Manager**, and Room-backed local cache maintenance.

## Features

- **Calculators**: Standard scientific calculator, basic calculator, percentage calculator, and age calculator.
- **Unit Converters**: Bidirectional length, weight, temperature, and currency converters.
- **Text Tools**: Word counter, case converter, text cleaner, and quick notes.
- **Image Tools**: Image compressor, resizer, cropper, and color picker (using the zero-permission Android Photo Picker).
- **PDF Tools**: Merge PDF, split PDF, images to PDF, and rotate PDF.
- **Network Tools**: Network dashboard, Wi-Fi analyzer, speed test, ping test, DNS lookup, weather, IP info, connection monitor, and report export.
- **Productivity**: World clock, stopwatch, countdown timer, Pomodoro focus timer, calendar, and daily tasks.
- **Sensors & Hardware**: Compass, bubble level, sound meter, light meter, magnetometer, barometric altimeter, and flashlight (with strobe & SOS modes).
- **Developer Tools**: JSON formatter, QR generator & scanner, password generator, UUID generator, timestamp converter, and Base64 encoder.
- **Device & System**: Device info, battery monitor, haptic tester, storage analyzer, sensor tester, and Clear Cache utility (Room database).
- **Home-Screen Widgets**: 16 configurable Glance/AppWidget receivers refreshed via `WorkManager`.
- **Smart Permission Manager**: Requests permissions contextually on first tool use via direct native Android permission dialogs (no custom pre-permission popups), checks hardware availability and version-specific requirements, respects denials, routes permanently denied permissions to App Settings when needed, and displays a live permissions overview inside Settings.
- **Catalog & Theme Polish**: Uniform 2-column catalog grids with section headers, truthful active-tool badges, Favorites & History tracking, Material You dynamic color, Light/Dark/System theme modes, and reduced-motion support.

## Project Structure

```text
app/src/main/java/com/example/aerokit/
├── MainActivity.kt               # Edge-to-edge host, theme wiring, startup, deep links, bottom bar
├── data/                         # ToolRegistry, repositories, timer engine, Room-free preferences
├── device/                       # Hardware, sensor, and telemetry helpers
├── features/cache/               # Clear Cache feature (data/Room, service, UI)
├── notifications/                # Timer and utility notification helpers
├── permissions/                  # SmartPermissionModels & SmartPermissionManager
├── ui/
│   ├── components/               # Reusable Aero design system components, dialogs, AeroPermissionHost, AeroTabHeader
│   ├── icons/                    # Custom vector icons (AeroVectors) and icon mapping
│   ├── navigation/               # Screen routes, AeroRouteResolver, AeroNavHost
│   ├── screens/                  # Modular feature & tab screens (Favorites, History, Settings, tools)
│   └── theme/                    # AeroKitTheme, color palettes, typography, motion tokens
├── util/                         # Shared Context extensions & allowlisted external URI helpers
├── viewmodel/                    # Feature ViewModels
└── widgets/                      # AppWidget providers, Glance UI, configure activities, shortcuts, WorkManager
```

## Configuration & Specs

- **Namespace**: `com.example.aerokit`
- **Application ID**: `com.tools.aerokit`
- **Min / Target / Compile SDK**: `24` / `34` / `34`
- **Tech Stack**: Kotlin `1.9.22`, AGP `8.3.0`, KSP `1.9.22-1.0.17`, Jetpack Compose (M3), Navigation Compose, Room `2.6.1`, Retrofit `2.9.0`, Robolectric `4.11.1`

## Development & Build

### Prerequisites
- Android Studio (or JDK 17 + Android SDK 34 with `ANDROID_SDK_ROOT` configured)

### Build Debug APK
```bash
./gradlew :app:assembleDebug
```

### Run Unit & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest --console=plain
```

Test reports are written under `app/build/test-results/testDebugUnitTest/`.

## Security & Privacy Notes

- **No hardcoded secrets**: No API keys or credentials are embedded in source files or assets.
- **Safe URI & WebView handling**: External action intents validate URI schemes against an explicit allowlist (`https`, `http`, `mailto`, `tel`, `geo`, `sms`). Built-in WebViews disable cross-file access and scope CORS origins to their target host.
- **Backup exclusions**: `aerokit_permission_prefs.xml` is excluded from cloud backup and device transfer rules so device-specific permission prompt states are never restored across devices.
- **Least-privilege permissions**: Tools like Flashlight (`setTorchMode`), Compass, Device Info, and Image/PDF pickers operate without requesting unnecessary runtime permissions.