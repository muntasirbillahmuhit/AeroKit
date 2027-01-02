# Changelog

All notable changes to AeroKit are documented in this file.

## [Unreleased] — Encryption Upgrade & Tool Consolidation (88 Tools)

### Security
- **Upgraded Text Encryption** (`TextToolsLogic.kt`, `TextEncryptionTool.kt`):
  - Replaced zero-padded/truncated keys with **PBKDF2-HMAC-SHA256** (random 16-byte salt, 600,000 iterations), with an RFC 2898 HMAC-SHA256 fallback for API 24–25.
  - Switched encryption to **AES-GCM** (`AES/GCM/NoPadding`, random 12-byte IV, 128-bit auth tag) with a `v2:` envelope prefix.
  - Preserved decryption for legacy unprefixed AES-CBC payloads, labelled clearly as legacy in the UI.
  - Executed encrypt/decrypt work off the main thread with a progress indicator.

### Changed
- Merged 8 overlapping utilities into unified tabbed tools (preserving all functions and search keywords):
  - `text_integrity_checker` → `text_diff_checker` (Line Diff / Integrity Check)
  - `qr_safety_checker` → `qr_scanner` (risk inspection & confirm-before-open dialog preserved)
  - `wifi_qr_generator` → `qr_generator` (Text / URL / Wi-Fi)
  - `exif_viewer` → `metadata_cleaner` (Clean Metadata / View EXIF)
  - `image_color_extractor` → `color_picker` (Pick & Blend / Extract Palette)
  - `compass_calibrator` → `compass` (Heading / Calibration)
  - `proximity_tester` → `sensor_tester` (All Sensors / Proximity)
  - `connection_monitor` → `wifi_analyzer` (Overview / Live Events)
- Added centralized `ToolRegistry.DELETED_TOOL_IDS`, `TOOL_REDIRECTS`, and `resolveToolTarget()` so navigation, favorites, recents, quick access, and JSON backup restore redirect merged IDs and safely ignore deleted IDs.
- Moved the educational **Secure Deletion Guide** content into **Settings → About → Secure Deletion Guide**.
- Final tool count: **88 tools** across 10 categories.

### Removed
- Deleted `ocr_text_extractor` (OCR Text Extractor) and removed the `com.google.mlkit:text-recognition` dependency and version catalog entry.
- Deleted `clear_cache` along with `CacheClearAccessibilityService`, `CacheClearSession`, `CacheNodeMatcher`, `CacheScanner`, `cache_clear_accessibility_service.xml`, `PACKAGE_USAGE_STATS`, cache history storage/model, and related strings/tests. (`QUERY_ALL_PACKAGES` is retained because `AppManagerTool` requires it.)
- Deleted `text_repeater` and its logic/tests.
- Deleted standalone `secure_deletion_guide` tool (content moved to About).

## Earlier — Architecture Reorganization & Refactoring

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
