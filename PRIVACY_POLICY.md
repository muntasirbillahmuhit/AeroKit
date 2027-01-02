# Privacy Policy — AeroKit

**Effective Date:** `[EFFECTIVE_DATE]`  
**Developer:** `[YOUR_DEVELOPER_NAME]`  
**Contact Email:** `[YOUR_CONTACT_EMAIL]`  
**Website:** `[YOUR_WEBSITE_URL]`  

AeroKit is designed as an offline-first utility toolkit. We do not operate proprietary tracking servers, do not require user accounts, do not sell personal data, and do not include advertising or third-party analytics SDKs.

---

## 1. Data Stored Locally on Your Device

The following data stays exclusively on your device (in `SharedPreferences` or app files) unless you explicitly export or share it:

- Favorites, recently used tools, recent searches, theme, haptic, and reduced-motion preferences
- To-do tasks, notes, timer/stopwatch state, step tracker state, and calculator history
- Text encrypted via Text Encryption is processed locally on-device using PBKDF2-HMAC-SHA256 (600,000 iterations, random salt) and AES-GCM (`v2:` prefix, random 12-byte IV). Legacy AES-CBC ciphertexts remain decryptable locally and are labelled as legacy.
- Exported files (compressed/resized/cropped images, PDFs, QR/barcode images, extracted audio/thumbnails) saved to destinations you choose using Android's system document picker

You can clear saved preferences from **Settings → Storage** or uninstall the app to remove all locally stored data.

---

## 2. Device Permissions Used

Permissions are requested only when needed by the specific tool you choose to use:

| Permission | Purpose |
| --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Used only when you invoke network utilities (Weather, Currency, IP Info, Speed Test, Ping, DNS Lookup, Translator). |
| `CAMERA` | Used only by QR Scanner & Safety, Camera Tester, Document Scanner, and flashlight control. Camera frames are processed locally on-device and never uploaded. |
| `RECORD_AUDIO` | Used only by Sound Meter (to compute live decibel levels locally), Speech to Text (to transcribe speech when you tap Start Listening), and Voice Recorder (to save M4A audio recordings locally inside app storage). |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` | Required by Android to read location coordinates in Location Detector, GPS Satellite Monitor, and optional local lookups when you request them. Location is never tracked in the background or uploaded by AeroKit. |
| `ACTIVITY_RECOGNITION` | Used only by Step Tracker to read on-device step sensor counts when tracking is enabled. |
| `VIBRATE` | Used for optional haptic feedback and the Vibration Meter tool. |
| `QUERY_ALL_PACKAGES` | Used only by App Manager to list installed user and system apps, inspect version metadata, launch apps, or open Android App Info. |

For media selection (Image Compressor, Resizer, Cropper, Color Picker & Palette, EXIF & Metadata Cleaner, Image Blur, PDF tools), AeroKit uses Android's zero-permission Photo Picker and Storage Access Framework (SAF).

---

## 3. Third-Party Services & Network Requests

AeroKit sends network requests **only** when you actively open or run a network-dependent tool. When you do, your device IP address and the request parameters below are sent directly to the respective third-party provider under their own privacy policies:

- **Weather** (`ProductivityToolsScreens`):
  - **Open-Meteo** — `https://api.open-meteo.com/v1/forecast` (receives selected city latitude/longitude to fetch forecast data)
- **Currency Converter** (`CurrencyRepository`):
  - **ExchangeRate-API (Open Access)** — `https://open.er-api.com/`
  - **Frankfurter** — `https://api.frankfurter.app/` (fallback exchange rate source)
- **IP Info** (`IpInfoRepository`):
  - **ipwho.is** — `https://ipwho.is/`
  - **ipinfo.io** — `https://ipinfo.io/`
  - **ipify** — `https://api64.ipify.org/`, `https://api.ipify.org/`, `https://api6.ipify.org/`
- **Internet Speed Test** (`speedtest.html` inside WebView, based on LibreSpeed):
  - Server discovery: `https://librespeed.org/backend-servers/servers.php` and `https://raw.githubusercontent.com/librespeed/speedtest/master/server-list.json`
  - Measurement endpoints (HTTPS only):
    - **Clouvider** — `https://ams.speedtest.clouvider.net/backend/`, `https://lon.speedtest.clouvider.net/backend/`, `https://fra.speedtest.clouvider.net/backend/`, `https://nyc.speedtest.clouvider.net/backend/`, `https://la.speedtest.clouvider.net/backend/`
    - **OpenSpeed** — `https://finew.openspeed.org/`
    - **Riverside Rocks** — `https://speed.riverside.rocks/`
    - **Cloudflare** — `https://speed.cloudflare.com/`
- **Ping & DNS Lookup**:
  - Connects directly to the host/domain you enter.
- **Translator** (requires an internet connection):
  - **Google Translate endpoint** (`https://translate.googleapis.com/translate_a/single`) with **MyMemory** (`https://api.mymemory.translated.net/`) as fallback for explicit language pairs.

No personal files, notes, tasks, camera frames, or device identifiers beyond standard HTTPS/network headers are shared with any third party.

---

## 4. Children's Privacy

AeroKit is a general-purpose utility app and does not knowingly collect personal information from children under 13 (or the applicable age of consent in your jurisdiction).

---

## 5. Changes to This Policy

We may update this Privacy Policy as AeroKit evolves. Any updates will be published at `[YOUR_WEBSITE_URL]` with a revised effective date.

---

## 6. Contact Us

If you have questions about this Privacy Policy or AeroKit's data practices, please contact:

- **Developer:** `[YOUR_DEVELOPER_NAME]`
- **Email:** `[YOUR_CONTACT_EMAIL]`
- **Privacy Policy URL:** `[YOUR_WEBSITE_URL]`
