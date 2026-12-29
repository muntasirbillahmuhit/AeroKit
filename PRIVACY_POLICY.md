# Privacy Policy — AeroKit

**Effective Date:** `[EFFECTIVE_DATE]`  
**Developer:** `[YOUR_DEVELOPER_NAME]`  
**Contact Email:** `[YOUR_CONTACT_EMAIL]`  
**Website:** `[YOUR_WEBSITE_URL]`  

AeroKit is designed as an offline-first utility toolkit. We do not operate proprietary tracking servers, do not require user accounts, do not sell personal data, and do not include advertising or third-party analytics SDKs.

---

## 1. Data Stored Locally on Your Device

The following data stays exclusively on your device (in `SharedPreferences`, local Room databases, or app files) unless you explicitly export or share it:

- Favorites, recently used tools, theme, haptic, and sound preferences
- To-do tasks, notes, timer/stopwatch state, and calculator definitions
- Clear Cache cleaning session history (Room database)
- Exported files (compressed/resized/cropped images, PDFs, QR/barcode images) saved to destinations you choose using Android's system document picker

You can clear saved preferences from **Settings → Storage & Data** or uninstall the app to remove all locally stored data.

---

## 2. Device Permissions Used

Permissions are requested only when needed by the specific tool you choose to use:

| Permission | Purpose |
| --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Used only when you invoke network utilities (Weather, Currency, IP Info, Speed Test, Ping, DNS Lookup). |
| `CAMERA` | Used only by QR & Barcode Scanner and flashlight control. Camera frames are processed locally on-device and never uploaded. |
| `RECORD_AUDIO` | Used only by Sound Meter to compute live decibel levels locally. Audio is never recorded to storage or transmitted. |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `NEARBY_WIFI_DEVICES`, `CHANGE_WIFI_STATE` | Required by Android to read connected Wi-Fi SSID/BSSID and scan nearby Wi-Fi networks in Wi-Fi Analyzer. Location is never tracked in the background or uploaded. |
| `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED` | Used to deliver countdown timer alerts and restore home-screen widgets after device reboot. |
| `VIBRATE` | Used for optional haptic feedback and the Haptic Tester tool. |
| `PACKAGE_USAGE_STATS` *(optional, user-granted)* | Used only if you explicitly grant Usage Access inside Clear Cache or Storage Analyzer to measure app sizes and cache sizes via Android's `StorageStatsManager`. AeroKit does **not** use Accessibility Services or overlay permissions. |
| `MANAGE_EXTERNAL_STORAGE` *(Android 11+, optional, user-granted)*, `READ_EXTERNAL_STORAGE` *(Android 7–10, optional, user-granted)* | Used only by Storage Analyzer in read-only mode to scan shared storage folders (Download, DCIM, Pictures, Movies, Music, Documents, and other public folders) and compute real category totals and largest files. AeroKit does **not** access other apps' private directories, does **not** delete files in Storage Analyzer, and keeps all scanned data strictly on your device. |

For media selection (Image Compressor, Resizer, Cropper, Color Picker, PDF tools), AeroKit uses Android's zero-permission Photo Picker and Storage Access Framework (SAF).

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
  - Connects directly to the host/domain you enter or choose (for example, `1.1.1.1`, `8.8.8.8`, `cloudflare.com`, `google.com`, `dns.google`).

No personal files, notes, tasks, camera frames, microphone audio, or device identifiers beyond standard HTTPS/network headers are shared with any third party.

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
