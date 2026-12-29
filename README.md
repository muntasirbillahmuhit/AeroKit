# AeroKit

AeroKit is a local-first, monochrome utility toolbox built with **React**, **Vite**, **TypeScript**, and **Tailwind CSS v4**. It organizes **53 everyday, developer, media, network, productivity, sensor, and system utilities** into 10 categories with persistent `localStorage` preferences, favorites, usage history, notes, tasks, and JSON backup/restore.

## Included Categories (53 Tools)

- **Calculators (4)**: Basic Calculator, Scientific Calculator (AeroSci engine), Percentage Calculator, Age Calculator
- **Converters (4)**: Length, Weight, Temperature, and Live Currency Converter
- **Text Tools (4)**: Word Counter, Case Converter, Text Cleaner, Quick Notes
- **Image Tools (4)**: Image Compressor, Image Resizer, Image Cropper, Color Picker
- **PDF Tools (4)**: Merge PDF, Split PDF, Images to PDF, Rotate PDF (client-side via `pdf-lib`)
- **Network (6)**: Wi-Fi Analyzer, Speed Test, Ping Test, DNS Lookup (DoH), IP Info, Network Report
- **Productivity (7)**: World Clock, Live Weather (Open-Meteo), Stopwatch, Countdown Timer, Pomodoro Timer, Calendar, Daily Tasks
- **Sensors (7)**: Compass, Bubble Level, Sound Meter, Light Meter, Magnetometer, Altimeter, Flashlight
- **Developer Tools (8)**: JSON Formatter, QR/Barcode Generator (`bwip-js`), QR Scanner (`jsqr`), Password Generator, UUID Generator, Timestamp Converter, Base64 Encoder, Haptic Tester / Vibration Meter
- **Device & System (5)**: Device Info, Battery Monitor, Storage Analyzer, Clear Cache, Sensor Tester

## Browser Notes

- All notes, tasks, favorites, history, and preferences stay in local browser storage.
- Live external APIs (currency exchange rates, weather forecasts, DNS-over-HTTPS, IP lookup, and speed test edge probes) are queried only when you invoke those tools.
- Hardware capabilities restricted by browsers (such as raw Wi-Fi SSID/BSSID scanning, barometer hardware, iOS/Firefox Battery Status API, or unsupported Generic Sensor APIs) degrade gracefully with clear availability notices.

## Development

```bash
npm install
npm run dev
```

Build and type-check:

```bash
npm run lint
npm run build
```