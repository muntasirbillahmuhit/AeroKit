package com.example.data

object ToolRegistry {
    const val CATEGORY_CALCULATOR = "calculator"
    const val CATEGORY_CONVERTER = "converter"
    const val CATEGORY_TEXT = "text"
    const val CATEGORY_IMAGE = "image"
    const val CATEGORY_PDF = "pdf"
    const val CATEGORY_NETWORK = "network"
    const val CATEGORY_PRODUCTIVITY = "productivity"
    const val CATEGORY_SENSORS = "sensors"
    const val CATEGORY_DEVELOPER = "developer"
    const val CATEGORY_SYSTEM = "system"

    data class AeroCategoryInfo(
        val id: String,
        val name: String,
        val description: String,
    )

    data class AeroToolItem(
        val id: String,
        val name: String,
        val description: String,
        val categoryId: String,
        val shortSubtitle: String,
        val keywords: List<String>,
        val initialTab: String? = null,
    )

    data class ToolBadge(val label: String, val highlighted: Boolean)

    val FULLSCREEN_TOOL_IDS = setOf(
        "basic_calculator",
        "scientific_calculator",
        "stopwatch",
        "countdown_timer",
    )

    val CATEGORIES: List<AeroCategoryInfo> = listOf(
        AeroCategoryInfo(CATEGORY_CALCULATOR, "Calculators", "Everyday arithmetic, scientific math, percentages, and age calculation."),
        AeroCategoryInfo(CATEGORY_CONVERTER, "Converters", "Convert length, weight, temperature, and live exchange rates."),
        AeroCategoryInfo(CATEGORY_TEXT, "Text Tools", "Count words, transform letter case, clean text, and save quick notes."),
        AeroCategoryInfo(CATEGORY_IMAGE, "Image Tools", "Compress, resize, crop images, pick colors, and blend palettes."),
        AeroCategoryInfo(CATEGORY_PDF, "PDF Tools", "Merge, split, rotate, and convert photos into PDF documents."),
        AeroCategoryInfo(CATEGORY_NETWORK, "Network", "Wi-Fi analyzer, speed test, ping, DNS lookup, IP info, and diagnostics reports."),
        AeroCategoryInfo(CATEGORY_PRODUCTIVITY, "Productivity", "World clock, live weather, stopwatch, countdown timer, calendar, and tasks."),
        AeroCategoryInfo(CATEGORY_SENSORS, "Sensors", "Compass, bubble level, sound meter, light meter, magnetometer, altimeter, and flashlight."),
        AeroCategoryInfo(CATEGORY_DEVELOPER, "Developer Tools", "JSON, QR codes, passwords, UUIDs, timestamps, Base64, and haptic diagnostics."),
        AeroCategoryInfo(CATEGORY_SYSTEM, "Device & System", "Explore your device hardware, monitor battery performance, analyze storage, clear cache, and test sensors."),
    )

    val TOOLS: List<AeroToolItem> = listOf(
        // CALCULATORS (7)
        AeroToolItem("basic_calculator", "Basic Calculator", "Fast everyday arithmetic with clear expression display.", CATEGORY_CALCULATOR, "Everyday math", listOf("math", "arithmetic", "add", "subtract", "multiply", "divide")),
        AeroToolItem("scientific_calculator", "Scientific Calculator", "Advanced AeroSci scientific, matrix, vector, and trigonometric calculator.", CATEGORY_CALCULATOR, "AeroSci engine", listOf("trig", "matrix", "vector", "sin", "cos", "log", "equation", "aerosci")),
        AeroToolItem("percentage_calculator", "Percentage Calculator", "Compute percentages, percentage change, and discounts.", CATEGORY_CALCULATOR, "Ratios & discounts", listOf("percent", "%", "discount", "markup", "tip", "ratio", "margin")),
        AeroToolItem("age_calculator", "Age Calculator", "Calculate exact age in years, months, days, and next birthday.", CATEGORY_CALCULATOR, "Date of birth", listOf("birthday", "dob", "birth date", "years", "anniversary")),
        AeroToolItem("bmi_calculator", "BMI Calculator", "Calculate Body Mass Index using height and weight with WHO adult categories.", CATEGORY_CALCULATOR, "Body mass index", listOf("bmi", "body mass", "weight", "height", "health", "who", "obesity")),
        AeroToolItem("unit_price_calculator", "Unit Price Calculator", "Compare product prices normalized by weight, volume, or item count.", CATEGORY_CALCULATOR, "Compare unit costs", listOf("unit price", "grocery", "compare", "best value", "price per kg", "price per liter", "shopping")),
        AeroToolItem("date_difference_calculator", "Date Difference", "Calculate exact days, weeks, months, and years between two dates.", CATEGORY_CALCULATOR, "Days between dates", listOf("date difference", "days between", "duration", "calendar math", "leap year", "countdown")),

        // CONVERTERS (4)
        AeroToolItem("length_converter", "Length Converter", "Convert meters, kilometers, miles, feet, inches, and more.", CATEGORY_CONVERTER, "Metric & imperial", listOf("distance", "meter", "km", "mile", "feet", "inch", "cm", "mm", "yard", "unit"), "length"),
        AeroToolItem("weight_converter", "Weight Converter", "Convert kilograms, grams, pounds, ounces, and stones.", CATEGORY_CONVERTER, "Mass & weight", listOf("mass", "kg", "gram", "pound", "lb", "ounce", "oz", "stone", "ton", "unit"), "weight"),
        AeroToolItem("temperature_converter", "Temperature Converter", "Convert Celsius, Fahrenheit, and Kelvin instantaneously.", CATEGORY_CONVERTER, "°C, °F & K", listOf("celsius", "fahrenheit", "kelvin", "temp", "heat", "unit"), "temperature"),
        AeroToolItem("currency_converter", "Currency Converter", "Convert 25 global currencies using live market exchange rates.", CATEGORY_CONVERTER, "Live exchange", listOf("fx", "forex", "exchange rate", "usd", "eur", "gbp", "bdt", "money", "dollar"), "currency"),

        // TEXT TOOLS (11)
        AeroToolItem("word_counter", "Word Counter", "Count words, characters, sentences, lines, and reading time.", CATEGORY_TEXT, "Words & chars", listOf("character", "char", "sentence", "paragraph", "reading time", "word count", "essay")),
        AeroToolItem("case_converter", "Case Converter", "Switch between UPPER, lower, Title, camelCase, and snake_case.", CATEGORY_TEXT, "Letter case", listOf("uppercase", "lowercase", "title case", "camelcase", "snake_case", "capitalize")),
        AeroToolItem("text_cleaner", "Text Cleaner", "Trim extra spaces, strip blank lines, deduplicate, and sort lines.", CATEGORY_TEXT, "Clean & sort", listOf("trim", "whitespace", "deduplicate", "remove duplicates", "sort lines", "strip blanks")),
        AeroToolItem("quick_notes", "Quick Notes", "Write, organize, and save quick local notes.", CATEGORY_TEXT, "Saved notes", listOf("note", "notepad", "memo", "scratchpad", "jot", "write")),
        AeroToolItem("text_to_speech", "Text to Speech", "Convert text into spoken audio, export WAV, or dictate with Speech to Text.", CATEGORY_TEXT, "TTS & speech input", listOf("tts", "stt", "voice", "speak", "read aloud", "dictate", "speech to text", "bengali", "hindi")),
        AeroToolItem("text_repeater", "Text Repeater", "Repeat any text up to 1,000 times with line break or inline spacing.", CATEGORY_TEXT, "Repeat & copy", listOf("repeat", "duplicate", "multiply text", "copy spam", "lines")),
        AeroToolItem("text_encryption", "Text Encryption", "Encrypt and decrypt text with AES-128, AES-256, Base64, or hash with SHA-256.", CATEGORY_TEXT, "AES, Base64 & SHA-256", listOf("encrypt", "decrypt", "aes", "aes-128", "aes-256", "cipher", "hash", "sha-256", "sha256", "base64", "secret key", "security")),
        AeroToolItem("translator", "Translator", "Translate text between global languages with automatic language detection.", CATEGORY_TEXT, "Multi-language translate", listOf("translate", "translator", "language", "english", "bengali", "hindi", "spanish", "french", "arabic", "auto detect")),
        AeroToolItem("text_integrity_checker", "Text Integrity Checker", "Generate SHA-256 fingerprints of text, compare two inputs, and export results.", CATEGORY_TEXT, "SHA-256 text compare", listOf("integrity", "sha256", "fingerprint", "compare text", "checksum", "verify text")),
        AeroToolItem("text_diff_checker", "Text Diff Checker", "Compare two texts line by line highlighting added, removed, and unchanged lines.", CATEGORY_TEXT, "Line-based diff", listOf("diff", "compare", "added", "removed", "changes", "patch", "lines")),
        AeroToolItem("ocr_text_extractor", "OCR Text Extractor", "Extract readable text from photos or camera captures on-device with ML Kit.", CATEGORY_TEXT, "On-device OCR", listOf("ocr", "scan text", "extract text", "image to text", "photo text", "ml kit", "document")),

        // IMAGE TOOLS (10)
        AeroToolItem("image_compressor", "Image Compressor", "Reduce JPEG or WebP image file size with adjustable quality.", CATEGORY_IMAGE, "Shrink file size", listOf("compress", "shrink", "jpeg", "webp", "reduce photo", "kb", "mb", "optimize")),
        AeroToolItem("image_resizer", "Image Resizer", "Resize images to exact pixel dimensions with aspect lock.", CATEGORY_IMAGE, "Scale pixels", listOf("resize", "dimensions", "pixels", "width", "height", "aspect ratio", "scale")),
        AeroToolItem("image_cropper", "Image Cropper", "Crop photos to 1:1, 4:3, 16:9, or custom proportions and save.", CATEGORY_IMAGE, "Crop photos", listOf("crop", "trim photo", "aspect", "square", "16:9", "4:3")),
        AeroToolItem("color_picker", "Color Picker & Blender", "Sample photo pixels or adjust sliders, then blend multiple HEX and RGB colors.", CATEGORY_IMAGE, "Pick & blend colors", listOf("hex", "rgb", "eyedropper", "palette", "swatch", "sample color", "blend", "mix", "gradient", "average")),
        AeroToolItem("image_converter", "Image Format Converter", "Convert single or multiple images between JPEG, PNG, and WebP locally.", CATEGORY_IMAGE, "JPEG, PNG & WebP", listOf("convert image", "format", "jpg", "jpeg", "png", "webp", "batch convert", "transparency")),
        AeroToolItem("metadata_cleaner", "Metadata Cleaner", "Strip EXIF metadata into a new image copy and verify removed fields.", CATEGORY_IMAGE, "Remove photo EXIF", listOf("metadata", "exif", "privacy", "sanitize", "strip", "gps remove", "clean photo")),
        AeroToolItem("exif_viewer", "EXIF Viewer", "Inspect camera model, exposure, date, orientation, and GPS tags in images.", CATEGORY_IMAGE, "Inspect image EXIF", listOf("exif", "camera", "iso", "aperture", "shutter", "gps", "metadata", "photo info")),
        AeroToolItem("image_color_extractor", "Image Color Extractor", "Extract dominant and representative color palettes in HEX, RGB, and HSL.", CATEGORY_IMAGE, "Extract palette", listOf("color extractor", "palette", "dominant colors", "hex", "rgb", "hsl", "swatch")),
        AeroToolItem("image_blur", "Image Blur Tool", "Apply adjustable blur to images and export a clean copy without modifying originals.", CATEGORY_IMAGE, "Blur & privacy", listOf("blur", "pixelate", "gaussian", "redact", "hide face", "privacy", "soften")),
        AeroToolItem("contrast_checker", "Contrast Checker", "Check WCAG AA and AAA contrast ratios between foreground and background colors.", CATEGORY_IMAGE, "WCAG AA / AAA ratio", listOf("contrast", "wcag", "accessibility", "aa", "aaa", "color ratio", "hex", "rgb")),

        // PDF TOOLS (6)
        AeroToolItem("merge_pdf", "Merge PDF", "Combine two or more PDF documents into a single file.", CATEGORY_PDF, "Combine PDFs", listOf("combine pdf", "join pdf", "append pdf", "document")),
        AeroToolItem("split_pdf", "Split PDF", "Extract a specific page range from a PDF into a new document.", CATEGORY_PDF, "Extract pages", listOf("extract pages", "cut pdf", "slice pdf", "page range", "document")),
        AeroToolItem("images_to_pdf", "Images to PDF", "Turn selected photos into a clean multi-page PDF.", CATEGORY_PDF, "Photos to PDF", listOf("photo to pdf", "jpg to pdf", "png to pdf", "scan to pdf", "pictures")),
        AeroToolItem("rotate_pdf", "Rotate PDF", "Rotate PDF pages by 90°, 180°, or 270° and export.", CATEGORY_PDF, "Fix orientation", listOf("turn pdf", "orientation", "landscape", "portrait", "90 degrees")),
        AeroToolItem("document_scanner", "Document Scanner", "Scan documents with camera or photos, adjust corners & filters, and export PDF.", CATEGORY_PDF, "Scan & export PDF", listOf("scan", "scanner", "document", "ocr", "receipt", "perspective", "crop", "camera pdf", "multipage")),
        AeroToolItem("pdf_compressor", "PDF Compressor", "Optimize PDF size by re-encoding rendered pages with adjustable quality.", CATEGORY_PDF, "Shrink PDF file size", listOf("compress pdf", "shrink pdf", "reduce pdf", "optimize pdf", "size", "mb", "kb")),

        // NETWORK (11)
        AeroToolItem("wifi_analyzer", "Wi-Fi Analyzer", "Inspect active connection type, link speed, IP, and network details.", CATEGORY_NETWORK, "Connection & link", listOf("wifi", "wlan", "ssid", "bssid", "channel", "dbm", "signal strength", "router")),
        AeroToolItem("speed_test", "Internet Speed Test", "Measure download, upload, and ping directly on device.", CATEGORY_NETWORK, "Bandwidth test", listOf("bandwidth", "mbps", "download", "upload", "internet speed")),
        AeroToolItem("ping_test", "Ping Test", "Measure HTTP latency, jitter, and reachability to any HTTPS endpoint.", CATEGORY_NETWORK, "RTT & packet loss", listOf("latency", "rtt", "icmp", "packet loss", "jitter", "host")),
        AeroToolItem("dns_lookup", "DNS Lookup", "Resolve A, AAAA, CNAME, MX, TXT, and NS records via DNS-over-HTTPS.", CATEGORY_NETWORK, "DNS records", listOf("domain", "nameserver", "ipv4", "ipv6", "a record", "aaaa", "resolve")),
        AeroToolItem("ip_info", "IP Information", "Inspect public IPv4/IPv6, ASN, ISP, timezone, and geolocation.", CATEGORY_NETWORK, "Public IP & ASN", listOf("public ip", "local ip", "geolocation", "asn", "isp", "address")),
        AeroToolItem("network_report", "Network Report", "Generate and export consolidated network diagnostics with privacy controls.", CATEGORY_NETWORK, "Export diagnostics", listOf("diagnostics", "share report", "summary")),
        AeroToolItem("subnet_calculator", "Subnet Calculator", "Calculate IPv4 CIDR network, broadcast, mask, host range, and host count.", CATEGORY_NETWORK, "IPv4 CIDR math", listOf("subnet", "cidr", "ipv4", "netmask", "broadcast", "hosts", "slash", "ip range")),
        AeroToolItem("http_header_inspector", "HTTP Header Inspector", "Inspect HTTP status, redirects, server info, and security response headers.", CATEGORY_NETWORK, "Headers & redirects", listOf("http", "headers", "hsts", "csp", "cors", "redirect", "status code", "curl")),
        AeroToolItem("connection_monitor", "Connection Monitor", "Track live network transitions, active transports, and capability flags.", CATEGORY_NETWORK, "Live network events", listOf("connection", "monitor", "connectivity", "cellular", "wifi", "vpn", "ethernet", "callback")),
        AeroToolItem("mac_address_lookup", "MAC Address Lookup", "Validate MAC addresses and identify vendors from a built-in OUI dataset.", CATEGORY_NETWORK, "Offline OUI vendor", listOf("mac", "oui", "vendor", "ethernet", "hardware address", "ieee", "lookup")),
        AeroToolItem("tls_checker", "TLS Checker", "Inspect server TLS certificates, issuer, subject, validity, and chain status.", CATEGORY_NETWORK, "SSL / TLS certs", listOf("tls", "ssl", "https", "certificate", "x509", "issuer", "expiry", "security")),

        // PRODUCTIVITY (11)
        AeroToolItem("clock", "World Clock", "View live local time alongside global city time zones.", CATEGORY_PRODUCTIVITY, "World time", listOf("timezone", "time zone", "utc", "gmt", "cities", "world time")),
        AeroToolItem("weather", "Weather", "Check live temperature, wind speed, and humidity forecasts via Open-Meteo.", CATEGORY_PRODUCTIVITY, "Live forecast", listOf("forecast", "rain", "humidity", "wind", "climate")),
        AeroToolItem("stopwatch", "Precision Stopwatch", "Millisecond precision stopwatch with lap splits, best/worst analytics, and export.", CATEGORY_PRODUCTIVITY, "Lap splits & timing", listOf("lap", "chronograph", "elapsed", "split timer")),
        AeroToolItem("countdown_timer", "Countdown Timer", "Custom H:M:S countdown timer with progress dial, presets, and audio chime.", CATEGORY_PRODUCTIVITY, "Alarms & presets", listOf("alarm", "hourglass", "countdown", "alert")),
        AeroToolItem("calendar", "Calendar", "Browse months and inspect dates, weekdays, and week numbers.", CATEGORY_PRODUCTIVITY, "Month view", listOf("dates", "month", "week number", "schedule", "day")),
        AeroToolItem("daily_tasks", "Daily Tasks", "Manage checklists and track completed daily tasks.", CATEGORY_PRODUCTIVITY, "Daily checklist", listOf("todo", "to-do", "checklist", "tasks", "reminder")),
        AeroToolItem("voice_recorder", "Voice Recorder", "Record, play back, rename, share, and manage local M4A audio recordings.", CATEGORY_PRODUCTIVITY, "M4A audio recorder", listOf("audio", "mic", "microphone", "record", "voice memo", "m4a", "aac", "sound")),
        AeroToolItem("video_to_audio", "Video to Audio", "Extract audio tracks from videos locally into M4A, AAC, MP3 (copy), or 3GP.", CATEGORY_PRODUCTIVITY, "Extract audio from video", listOf("video", "audio", "extract", "convert", "mp4", "mkv", "mov", "webm", "m4a", "aac", "mp3", "3gp", "sound", "music", "media", "rip")),
        AeroToolItem("timezone_converter", "Time Zone Converter", "Convert dates and times across global IANA time zones with daylight saving support.", CATEGORY_PRODUCTIVITY, "Global time zones", listOf("time zone", "timezone", "dst", "daylight saving", "dhaka", "utc", "gmt", "convert time")),
        AeroToolItem("audio_tag_editor", "Audio Tag Editor", "Read and edit title, artist, album, and metadata tags on supported audio copies.", CATEGORY_PRODUCTIVITY, "Edit audio tags", listOf("audio tag", "id3", "mp3", "flac", "metadata", "artist", "album", "title", "music")),
        AeroToolItem("video_thumbnail_extractor", "Video Thumbnail", "Scrub videos, preview frames at exact timestamps, and save PNG/JPEG images.", CATEGORY_PRODUCTIVITY, "Extract video frame", listOf("video", "thumbnail", "frame", "snapshot", "screenshot", "timestamp", "extract")),

        // SENSORS (12)
        AeroToolItem("compass", "Digital Compass", "Measure magnetic heading and target bearing lock via orientation sensors.", CATEGORY_SENSORS, "Heading & bearing", listOf("north", "bearing", "azimuth", "heading", "orientation")),
        AeroToolItem("bubble_level", "Bubble Level", "Measure dual-axis pitch, roll, and surface tilt using motion sensors.", CATEGORY_SENSORS, "Pitch, roll & tilt", listOf("spirit level", "inclinometer", "tilt", "pitch", "roll", "angle", "slope")),
        AeroToolItem("sound_meter", "Sound Meter", "Measure real-time ambient noise levels in approximate decibels (dB) via microphone.", CATEGORY_SENSORS, "Decibel (dB) meter", listOf("decibel", "db", "noise", "spl", "microphone", "loudness")),
        AeroToolItem("light_meter", "Light Meter", "Measure ambient illuminance using the device Ambient Light Sensor.", CATEGORY_SENSORS, "Illuminance (lux)", listOf("lux", "illuminance", "brightness", "lumen", "photometer")),
        AeroToolItem("magnetometer", "Magnetometer", "Measure 3-axis magnetic field strength in µT and mG.", CATEGORY_SENSORS, "3-axis µT & EMF", listOf("emf", "tesla", "gauss", "metal detector", "magnetic field")),
        AeroToolItem("altimeter", "Altimeter", "Measure elevation and atmospheric pressure using barometer or GPS.", CATEGORY_SENSORS, "Altitude & hPa", listOf("altitude", "barometer", "elevation", "hpa", "pressure", "height")),
        AeroToolItem("flashlight", "Flashlight", "Torch utility with camera LED, screen light, strobe, and SOS Morse mode.", CATEGORY_SENSORS, "Torch, strobe & SOS", listOf("torch", "led", "strobe", "sos", "morse", "lamp")),
        AeroToolItem("tone_generator", "Tone Generator", "Generate pure sine wave audio tones from 1 Hz to 22 kHz with waveform preview.", CATEGORY_SENSORS, "Frequency sine wave", listOf("frequency", "tone", "generator", "audio", "sound", "hz", "khz", "sine", "wave", "pitch", "a4", "440")),
        AeroToolItem("step_tracker", "Step Tracker", "Count daily steps, distance, and calories with goals and midnight reset.", CATEGORY_SENSORS, "Daily steps & goal", listOf("steps", "pedometer", "walk", "distance", "calories", "fitness", "goal", "activity", "counter")),
        AeroToolItem("proximity_tester", "Proximity Tester", "Test proximity sensor availability, live cm reading, and near/far state.", CATEGORY_SENSORS, "Near / far sensor", listOf("proximity", "near", "far", "sensor", "distance", "ear sensor")),
        AeroToolItem("compass_calibrator", "Compass Calibrator", "Check magnetometer accuracy, magnetic heading stability, and calibration steps.", CATEGORY_SENSORS, "Magnetometer accuracy", listOf("compass", "calibrate", "calibrator", "figure 8", "magnetometer", "accuracy", "heading")),
        AeroToolItem("gps_satellite_monitor", "GPS Satellite Monitor", "Inspect live GNSS satellite counts, constellations, and CN0 signal strength.", CATEGORY_SENSORS, "GNSS signal monitor", listOf("gps", "gnss", "satellite", "cn0", "snr", "glonass", "galileo", "beidou", "fix")),

        // DEVELOPER TOOLS (13)
        AeroToolItem("json_formatter", "JSON Formatter", "Validate, pretty-print, and minify JSON payloads.", CATEGORY_DEVELOPER, "Format & validate", listOf("prettify", "minify", "validate", "pretty print", "lint")),
        AeroToolItem("qr_generator", "QR Generator", "Generate QR codes from text or links and export as PNG.", CATEGORY_DEVELOPER, "QR codes", listOf("create qr", "qr code", "url to qr", "share link", "png")),
        AeroToolItem("qr_scanner", "QR Scanner & Studio", "Scan QR codes with your camera or uploaded photos and classify payloads.", CATEGORY_DEVELOPER, "Scan & decode", listOf("scan qr", "barcode", "camera scan", "decoder")),
        AeroToolItem("password_generator", "Password Generator", "Generate cryptographically strong passwords with custom rules and entropy scoring.", CATEGORY_DEVELOPER, "Secure random", listOf("passphrase", "secret", "random password", "keygen", "security")),
        AeroToolItem("uuid_generator", "UUID Generator", "Generate batch RFC 4122 version-4 unique identifiers.", CATEGORY_DEVELOPER, "UUID v4", listOf("guid", "uuid4", "unique id", "rfc 4122")),
        AeroToolItem("timestamp_converter", "Timestamp Converter", "Convert Unix epoch seconds/milliseconds to ISO & local dates.", CATEGORY_DEVELOPER, "Unix & ISO", listOf("epoch", "unix", "iso 8601", "millis", "utc date")),
        AeroToolItem("base64_encoder", "Base64 Encoder", "Encode and decode UTF-8 text and URL-safe Base64 strings.", CATEGORY_DEVELOPER, "Encode & decode", listOf("b64", "encode", "decode", "utf-8", "url safe")),
        AeroToolItem("haptic_tester", "Vibration Meter", "Measure device acceleration on an analog gauge and test vibration patterns.", CATEGORY_DEVELOPER, "Accelerometer gauge", listOf("vibration", "accelerometer", "tremor", "seismic", "shake")),
        AeroToolItem("file_hash", "File Hash Generator", "Stream MD5, SHA-1, and SHA-256 checksums for any file and compare hashes.", CATEGORY_DEVELOPER, "MD5, SHA-1 & SHA-256", listOf("hash", "checksum", "md5", "sha1", "sha-1", "sha256", "sha-256", "verify", "digest", "integrity")),
        AeroToolItem("qr_safety_checker", "QR Safety Checker", "Decode QR codes safely, inspect URL schemes & risks, and confirm before opening.", CATEGORY_DEVELOPER, "Inspect QR links", listOf("qr safety", "phishing", "suspicious url", "safe scan", "malicious", "security", "qr")),
        AeroToolItem("totp_generator", "TOTP Generator", "Generate local RFC 6238 2FA codes (SHA-1/256/512) with otpauth URI import.", CATEGORY_DEVELOPER, "Local 2FA codes", listOf("totp", "2fa", "otp", "authenticator", "rfc 6238", "otpauth", "mfa", "code")),
        AeroToolItem("random_number_generator", "Random Generator", "Generate cryptographically secure integers and hex values with range checks.", CATEGORY_DEVELOPER, "Secure RNG & hex", listOf("random", "rng", "csprng", "hex", "dice", "secure random", "integer", "range")),
        AeroToolItem("wifi_qr_generator", "Wi-Fi QR Generator", "Create local Wi-Fi QR codes with SSID, password, WPA/WEP/Open, and PNG export.", CATEGORY_DEVELOPER, "Share Wi-Fi via QR", listOf("wifi qr", "ssid", "wpa", "wep", "hotspot", "share wifi", "qr code")),

        // DEVICE & SYSTEM (15)
        AeroToolItem("device_info", "Device Information", "Inspect Android OS, model, CPU cores, memory, and display metrics.", CATEGORY_SYSTEM, "Hardware, OS & display", listOf("specs", "cpu", "ram", "model", "android", "hardware")),
        AeroToolItem("battery_monitor", "Battery Monitor", "Monitor battery level, charging state, voltage, temperature, and health.", CATEGORY_SYSTEM, "Power & charging", listOf("charging", "battery", "level", "power")),
        AeroToolItem("storage_analyzer", "Storage Analyzer", "Analyze device storage capacity and AeroKit local data breakdown.", CATEGORY_SYSTEM, "Capacity & composition", listOf("disk space", "free space", "quota", "storage", "files")),
        AeroToolItem("clear_cache", "Clear Cache", "Inspect installed app cache sizes and clear app caches safely.", CATEGORY_SYSTEM, "App cache cleaner", listOf("junk", "app cache", "clean cache", "cleaner", "free space", "storage")),
        AeroToolItem("sensor_tester", "Sensor Tester", "Probe all hardware sensors exposed by Android with live readouts.", CATEGORY_SYSTEM, "Live hardware sensors", listOf("gyro", "gyroscope", "accelerometer", "diagnostics", "probe")),
        AeroToolItem("root_checker", "Root Checker", "Run safe read-only checks to inspect root indicators on this device.", CATEGORY_SYSTEM, "Security & root check", listOf("root", "magisk", "kernelsu", "apatch", "su", "busybox", "superuser", "security")),
        AeroToolItem("location_detector", "Location Detector", "Detect live GPS or network coordinates with accuracy, altitude, and map links.", CATEGORY_SYSTEM, "GPS & coordinates", listOf("gps", "location", "coordinates", "latitude", "longitude", "map", "position")),
        AeroToolItem("apk_analyzer", "APK Analyzer", "Inspect APK package metadata, permissions, ABIs, and SHA-256 signing certificate.", CATEGORY_SYSTEM, "Inspect APK packages", listOf("apk", "package", "manifest", "permissions", "certificate", "signature", "sha256", "abi", "sdk")),
        AeroToolItem("app_manager", "App Manager", "Browse installed user and system apps, inspect versions, launch, or open App Info.", CATEGORY_SYSTEM, "Installed apps & info", listOf("apps", "packages", "installed", "system apps", "user apps", "app info", "launch")),
        AeroToolItem("file_inspector", "File Inspector", "Inspect file type signatures, MIME type, size, timestamps, and media metadata.", CATEGORY_SYSTEM, "Metadata & signatures", listOf("file", "inspector", "metadata", "mime", "magic bytes", "exif", "header", "media info")),
        AeroToolItem("refresh_rate_monitor", "Refresh Rate Monitor", "Monitor display mode Hz, supported modes, and live measured frame delivery rate.", CATEGORY_SYSTEM, "Live Hz & frame rate", listOf("refresh rate", "hz", "fps", "display", "60hz", "90hz", "120hz", "ltpo", "vrr", "screen")),
        AeroToolItem("camera_tester", "Camera Tester", "Detect front & rear cameras, supported resolutions, live preview, autofocus & flash.", CATEGORY_SYSTEM, "Cameras & flash test", listOf("camera", "lens", "megapixel", "resolution", "autofocus", "flash", "hardware test")),
        AeroToolItem("multi_touch_tester", "Multi-Touch Tester", "Visualize simultaneous touch points, live coordinates, and interaction stats.", CATEGORY_SYSTEM, "Touchscreen test", listOf("touch", "multi-touch", "multitouch", "screen test", "fingers", "pointers", "digitizer")),
        AeroToolItem("usb_otg_detector", "USB OTG Detector", "Detect connected USB devices, vendor/product IDs, interfaces, and live events.", CATEGORY_SYSTEM, "USB host diagnostics", listOf("usb", "otg", "accessory", "flash drive", "vendor id", "product id", "interfaces")),
        AeroToolItem("secure_deletion_guide", "Secure Deletion Guide", "Learn flash storage deletion limits and safe Android file-removal practices.", CATEGORY_SYSTEM, "Flash erasure guide", listOf("secure delete", "shred", "wipe", "flash storage", "trim", "encryption", "privacy", "guide")),
    )

    val FEATURED_TOOL_IDS = listOf(
        "scientific_calculator",
        "length_converter",
        "currency_converter",
        "countdown_timer",
        "speed_test",
        "json_formatter",
    )

    private val LIVE_SENSOR_TOOL_IDS = setOf(
        "compass", "bubble_level", "light_meter", "magnetometer", "altimeter", "sensor_tester", "haptic_tester", "step_tracker",
    )

    private val NETWORK_BADGE_TOOL_IDS = setOf(
        "wifi_analyzer", "speed_test", "ping_test", "dns_lookup", "ip_info", "network_report", "weather", "currency_converter", "translator",
    )

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val WORD_SPLIT_REGEX = Regex("[\\s\\-&/]+")

    private val toolMap = TOOLS.associateBy { it.id }
    private val catMap = CATEGORIES.associateBy { it.id }
    private val toolsByCategory: Map<String, List<AeroToolItem>> = TOOLS.groupBy { it.categoryId }

    private class IndexedTool(
        val tool: AeroToolItem,
        val nameLower: String,
        val nameWords: List<String>,
        val subtitleLower: String,
        val descLower: String,
        val catNameLower: String,
        val keywordsLower: List<String>,
    )

    private val searchIndex: List<IndexedTool> = TOOLS.map { tool ->
        val nameLower = tool.name.lowercase()
        IndexedTool(
            tool = tool,
            nameLower = nameLower,
            nameWords = nameLower.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() },
            subtitleLower = tool.shortSubtitle.lowercase(),
            descLower = tool.description.lowercase(),
            catNameLower = catMap[tool.categoryId]?.name?.lowercase().orEmpty(),
            keywordsLower = tool.keywords.map { it.lowercase() },
        )
    }

    private val sortedCatalog: List<AeroToolItem> = TOOLS.sortedBy { it.name }

    fun categoryById(id: String): AeroCategoryInfo? = catMap[id]
    fun toolById(id: String): AeroToolItem? = toolMap[id]
    fun toolsForCategory(categoryId: String): List<AeroToolItem> = toolsByCategory[categoryId].orEmpty()
    fun toolCountForCategory(categoryId: String): Int = toolsByCategory[categoryId]?.size ?: 0
    val FEATURED_TOOLS: List<AeroToolItem> = FEATURED_TOOL_IDS.mapNotNull { toolMap[it] }

    fun resolveToolBadge(
        tool: AeroToolItem,
        isFavorite: Boolean = false,
        isActive: Boolean = false,
    ): ToolBadge {
        if (isActive) return ToolBadge("ACTIVE", true)
        if (isFavorite) return ToolBadge("PINNED", true)
        if (tool.id == "sound_meter") return ToolBadge("MIC", true)
        if (tool.id == "flashlight" || tool.id == "qr_scanner") return ToolBadge("CAM", true)
        if (tool.id in LIVE_SENSOR_TOOL_IDS) return ToolBadge("LIVE", true)
        if (tool.id in NETWORK_BADGE_TOOL_IDS) return ToolBadge("NET", false)
        return when (tool.categoryId) {
            CATEGORY_SYSTEM -> ToolBadge("SYS", false)
            CATEGORY_CALCULATOR -> ToolBadge("CALC", false)
            CATEGORY_CONVERTER -> ToolBadge("CONV", false)
            CATEGORY_TEXT -> ToolBadge("TEXT", false)
            CATEGORY_IMAGE -> ToolBadge("IMG", false)
            CATEGORY_PDF -> ToolBadge("PDF", false)
            CATEGORY_DEVELOPER -> ToolBadge("DEV", false)
            CATEGORY_PRODUCTIVITY -> ToolBadge("TIME", false)
            else -> ToolBadge("TOOL", false)
        }
    }

    fun searchTools(query: String, categoryId: String? = null): List<AeroToolItem> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return if (categoryId != null) toolsForCategory(categoryId) else TOOLS
        val tokens = trimmed.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }

        return searchIndex.mapNotNull { entry ->
            if (categoryId != null && entry.tool.categoryId != categoryId) return@mapNotNull null
            val score: Int? = when {
                entry.nameLower == trimmed -> 0
                entry.nameLower.startsWith(trimmed) -> 1
                entry.nameWords.any { it.startsWith(trimmed) } -> 2
                entry.nameLower.contains(trimmed) || entry.keywordsLower.any { it == trimmed || it.startsWith(trimmed) } -> 3
                entry.subtitleLower.contains(trimmed) || entry.keywordsLower.any { it.contains(trimmed) } -> 4
                entry.descLower.contains(trimmed) || entry.tool.categoryId.contains(trimmed) || entry.catNameLower.contains(trimmed) -> 5
                tokens.size > 1 && tokens.all { tk ->
                    entry.nameLower.contains(tk) || entry.subtitleLower.contains(tk) || entry.descLower.contains(tk) ||
                        entry.tool.categoryId.contains(tk) || entry.catNameLower.contains(tk) || entry.keywordsLower.any { it.contains(tk) }
                } -> 6
                else -> null
            }
            score?.let { entry.tool to it }
        }.sortedWith(compareBy({ it.second }, { it.first.name })).map { it.first }
    }

    fun suggestSearchTerms(query: String, limit: Int = 5): List<String> {
        if (limit <= 0) return emptyList()
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            return CATEGORIES.map { it.name }.take(limit)
        }

        val seen = linkedSetOf<String>()
        val results = mutableListOf<String>()

        fun addCandidate(label: String) {
            val clean = label.trim()
            if (clean.isEmpty()) return
            val key = clean.lowercase()
            if (key == trimmed) return
            if (seen.add(key)) {
                results.add(clean)
            }
        }

        // 1. Matching category names (highest utility for quick filtering)
        CATEGORIES.forEach { cat ->
            val lower = cat.name.lowercase()
            if (lower.startsWith(trimmed) || lower.contains(trimmed)) {
                addCandidate(cat.name)
            }
        }

        // 2. Prefix matches on tool names
        searchIndex.forEach { entry ->
            if (results.size >= limit) return results
            if (entry.nameLower.startsWith(trimmed)) {
                addCandidate(entry.tool.name)
            }
        }

        // 3. Word-start matches on tool names
        searchIndex.forEach { entry ->
            if (results.size >= limit) return results
            if (entry.nameWords.any { it.startsWith(trimmed) }) {
                addCandidate(entry.tool.name)
            }
        }

        // 4. Matching keywords (title-cased neatly only when lowercase source token)
        searchIndex.forEach { entry ->
            if (results.size >= limit) return results
            entry.tool.keywords.forEach { kw ->
                if (results.size >= limit) return results
                val kwLower = kw.lowercase()
                if (kwLower.startsWith(trimmed) && kwLower.length >= 2) {
                    addCandidate(kw.replaceFirstChar { it.uppercase() })
                }
            }
        }

        return results.take(limit)
    }

    fun exploreTools(query: String = "", categoryId: String? = null): List<AeroToolItem> {
        val base = if (categoryId != null) toolsForCategory(categoryId).sortedBy { it.name } else sortedCatalog
        if (query.isBlank()) return base
        val matchSet = searchTools(query, categoryId).mapTo(HashSet()) { it.id }
        return base.filter { it.id in matchSet }
    }
}

