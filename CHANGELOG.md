# Changelog

All notable changes to AeroKit are documented in this file.

## [Unreleased] — Architecture Reorganization & Refactoring

### Added
- `ui/navigation/AeroRouteResolver.kt`: Centralized deep-link validation (`STATIC_VALID_ROUTES`, category and converter tab resolution) and back-stack tool mapping.
- `ui/navigation/AeroNavHost.kt`: Extracted the 56-tool Jetpack Compose `NavHost` graph and animated screen transitions out of `MainActivity.kt`.
- `ui/components/AeroTabHeader.kt`: Extracted reusable top header component for top-level tab screens.
- `ui/screens/FavoritesScreen.kt`, `ui/screens/HistoryScreen.kt`, `ui/screens/SettingsScreen.kt`: Split from monolithic `OtherScreens.kt` into focused single-responsibility screen files.
- `util/ContextExtensions.kt`: Shared `Context.findHostActivity()`, `isSafeExternalUri()`, and `Context.openSafeExternalUri()` helpers.
- `test/.../util/SafeUriAndRouteResolverTest.kt`: Unit tests covering external URI scheme allowlisting and deep-link route validation.
- Updated `README.md` with accurate feature inventory, folder structure, build/test instructions, and privacy/security notes.

### Changed
- Streamlined `MainActivity.kt` from 665 lines to a thin host delegating navigation and route validation to `AeroNavHost` and `AeroRouteResolver` (preserving `MainActivity.resolveSafeNavigationRoute` compatibility).
- Deduplicated `ContextWrapper` activity unwrapping across `SmartPermissionManager`, `SoundMeterScreen`, `WifiAnalyzerScreen`, `PrecisionTimerScreen`, and `SettingsScreen`.
- Hardened `QrScannerScreen` external URI launching with `isSafeExternalUri()`.
- Hardened `SpeedTestScreen` WebView settings (disabled `allowFileAccessFromFileURLs` and `allowUniversalAccessFromFileURLs`, scoped `Access-Control-Allow-Origin` to the SpeedTest host).
- Excluded `aerokit_permission_prefs.xml` from `backup_rules.xml` and `data_extraction_rules.xml` (cloud backup & device transfer).

### Removed
- Deleted unused `ui/components/AeroCategoryItem.kt` (zero references in `app/src/`).
- Deleted unused `res/drawable/widget_button_nothing_light.xml` (zero references in `app/src/`).
- Deleted monolithic `ui/screens/OtherScreens.kt` after splitting into dedicated screen and component files.

## Earlier in Session

### Added
- **Smart First-Time Permission Management System**: Centralized `SmartPermissionManager`, `AeroPermissionHost`, `AeroPermissionDialogs`, Android 13+ notification intro, tool-specific rationale dialogs, multi-permission Wi-Fi analyzer flow, Settings permissions overview, and 10 unit/Robolectric tests (`SmartPermissionManagerTest`).
- **Dedicated Sensors Category**: Added magnetometer, barometric altimeter, and flashlight (with strobe & SOS modes) under a dedicated Sensors category.
- **Keep Screen Awake**: Kept the screen awake while live sensor tools are active.

### Changed
- **Catalog Grid Polish**: Removed Categories section from Home, unified tool catalogs into uniform 2-column grids with section headers and truthful `ACTIVE` badges backed by live timer state.
