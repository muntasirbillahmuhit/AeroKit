export const CATEGORY_CALCULATOR = 'calculator';
export const CATEGORY_CONVERTER = 'converter';
export const CATEGORY_TEXT = 'text';
export const CATEGORY_IMAGE = 'image';
export const CATEGORY_PDF = 'pdf';
export const CATEGORY_NETWORK = 'network';
export const CATEGORY_PRODUCTIVITY = 'productivity';
export const CATEGORY_SENSORS = 'sensors';
export const CATEGORY_DEVELOPER = 'developer';
export const CATEGORY_SYSTEM = 'system';

export interface AeroCategoryInfo {
  id: string;
  name: string;
  description: string;
}

export interface AeroToolItem {
  id: string;
  name: string;
  description: string;
  categoryId: string;
  shortSubtitle: string;
  keywords: string[];
  initialTab?: string;
}

export const CATEGORIES: AeroCategoryInfo[] = [
  {
    id: CATEGORY_CALCULATOR,
    name: 'Calculators',
    description: 'Everyday arithmetic, scientific math, percentages, and age calculation.',
  },
  {
    id: CATEGORY_CONVERTER,
    name: 'Converters',
    description: 'Convert length, weight, temperature, and live exchange rates.',
  },
  {
    id: CATEGORY_TEXT,
    name: 'Text Tools',
    description: 'Count words, transform letter case, clean text, and save quick notes.',
  },
  {
    id: CATEGORY_IMAGE,
    name: 'Image Tools',
    description: 'Compress, resize, crop images, and extract color values.',
  },
  {
    id: CATEGORY_PDF,
    name: 'PDF Tools',
    description: 'Merge, split, rotate, and convert photos into PDF documents.',
  },
  {
    id: CATEGORY_NETWORK,
    name: 'Network',
    description: 'Wi-Fi analyzer, speed test, ping, DNS lookup, IP info, and diagnostics reports.',
  },
  {
    id: CATEGORY_PRODUCTIVITY,
    name: 'Productivity',
    description: 'World clock, live weather, stopwatch, timers, Pomodoro focus, calendar, and tasks.',
  },
  {
    id: CATEGORY_SENSORS,
    name: 'Sensors',
    description: 'Compass, bubble level, sound meter, light meter, magnetometer, altimeter, and flashlight.',
  },
  {
    id: CATEGORY_DEVELOPER,
    name: 'Developer Tools',
    description: 'JSON, QR codes, passwords, UUIDs, timestamps, Base64, and haptic diagnostics.',
  },
  {
    id: CATEGORY_SYSTEM,
    name: 'Device & System',
    description: 'Explore your device hardware, monitor battery performance, analyze storage, clear cache, and test sensors.',
  },
];

export const TOOLS: AeroToolItem[] = [
  // CALCULATORS
  {
    id: 'basic_calculator',
    name: 'Basic Calculator',
    description: 'Fast everyday arithmetic with clear expression display.',
    categoryId: CATEGORY_CALCULATOR,
    shortSubtitle: 'Everyday math',
    keywords: ['math', 'arithmetic', 'add', 'subtract', 'multiply', 'divide'],
  },
  {
    id: 'scientific_calculator',
    name: 'Scientific Calculator',
    description: 'Advanced AeroSci scientific, matrix, vector, and trigonometric calculator.',
    categoryId: CATEGORY_CALCULATOR,
    shortSubtitle: 'AeroSci engine',
    keywords: ['trig', 'matrix', 'vector', 'sin', 'cos', 'log', 'equation', 'aerosci'],
  },
  {
    id: 'percentage_calculator',
    name: 'Percentage Calculator',
    description: 'Compute percentages, percentage change, and discounts.',
    categoryId: CATEGORY_CALCULATOR,
    shortSubtitle: 'Ratios & discounts',
    keywords: ['percent', '%', 'discount', 'markup', 'tip', 'ratio', 'margin'],
  },
  {
    id: 'age_calculator',
    name: 'Age Calculator',
    description: 'Calculate exact age in years, months, days, and next birthday.',
    categoryId: CATEGORY_CALCULATOR,
    shortSubtitle: 'Date of birth',
    keywords: ['birthday', 'dob', 'birth date', 'years', 'anniversary'],
  },

  // CONVERTERS
  {
    id: 'length_converter',
    name: 'Length Converter',
    description: 'Convert meters, kilometers, miles, feet, inches, and more.',
    categoryId: CATEGORY_CONVERTER,
    shortSubtitle: 'Metric & imperial',
    keywords: ['distance', 'meter', 'km', 'mile', 'feet', 'inch', 'cm', 'mm', 'yard', 'unit'],
    initialTab: 'length',
  },
  {
    id: 'weight_converter',
    name: 'Weight Converter',
    description: 'Convert kilograms, grams, pounds, ounces, and stones.',
    categoryId: CATEGORY_CONVERTER,
    shortSubtitle: 'Mass & weight',
    keywords: ['mass', 'kg', 'gram', 'pound', 'lb', 'ounce', 'oz', 'stone', 'ton', 'unit'],
    initialTab: 'weight',
  },
  {
    id: 'temperature_converter',
    name: 'Temperature Converter',
    description: 'Convert Celsius, Fahrenheit, and Kelvin instantaneously.',
    categoryId: CATEGORY_CONVERTER,
    shortSubtitle: '°C, °F & K',
    keywords: ['celsius', 'fahrenheit', 'kelvin', 'temp', 'heat', 'unit'],
    initialTab: 'temperature',
  },
  {
    id: 'currency_converter',
    name: 'Currency Converter',
    description: 'Convert 25 global currencies using live market exchange rates.',
    categoryId: CATEGORY_CONVERTER,
    shortSubtitle: 'Live exchange',
    keywords: ['fx', 'forex', 'exchange rate', 'usd', 'eur', 'gbp', 'bdt', 'money', 'dollar'],
    initialTab: 'currency',
  },

  // TEXT TOOLS
  {
    id: 'word_counter',
    name: 'Word Counter',
    description: 'Count words, characters, sentences, lines, and reading time.',
    categoryId: CATEGORY_TEXT,
    shortSubtitle: 'Words & chars',
    keywords: ['character', 'char', 'sentence', 'paragraph', 'reading time', 'word count', 'essay'],
  },
  {
    id: 'case_converter',
    name: 'Case Converter',
    description: 'Switch between UPPER, lower, Title, camelCase, and snake_case.',
    categoryId: CATEGORY_TEXT,
    shortSubtitle: 'Letter case',
    keywords: ['uppercase', 'lowercase', 'title case', 'camelcase', 'snake_case', 'capitalize'],
  },
  {
    id: 'text_cleaner',
    name: 'Text Cleaner',
    description: 'Trim extra spaces, strip blank lines, deduplicate, and sort lines.',
    categoryId: CATEGORY_TEXT,
    shortSubtitle: 'Clean & sort',
    keywords: ['trim', 'whitespace', 'deduplicate', 'remove duplicates', 'sort lines', 'strip blanks'],
  },
  {
    id: 'quick_notes',
    name: 'Quick Notes',
    description: 'Write, organize, and save quick local notes.',
    categoryId: CATEGORY_TEXT,
    shortSubtitle: 'Saved notes',
    keywords: ['note', 'notepad', 'memo', 'scratchpad', 'jot', 'write'],
  },

  // IMAGE TOOLS
  {
    id: 'image_compressor',
    name: 'Image Compressor',
    description: 'Reduce JPEG or WebP image file size with adjustable quality.',
    categoryId: CATEGORY_IMAGE,
    shortSubtitle: 'Shrink file size',
    keywords: ['compress', 'shrink', 'jpeg', 'webp', 'reduce photo', 'kb', 'mb', 'optimize'],
  },
  {
    id: 'image_resizer',
    name: 'Image Resizer',
    description: 'Resize images to exact pixel dimensions with aspect lock.',
    categoryId: CATEGORY_IMAGE,
    shortSubtitle: 'Scale pixels',
    keywords: ['resize', 'dimensions', 'pixels', 'width', 'height', 'aspect ratio', 'scale'],
  },
  {
    id: 'image_cropper',
    name: 'Image Cropper',
    description: 'Crop photos to 1:1, 4:3, 16:9, or custom proportions and save.',
    categoryId: CATEGORY_IMAGE,
    shortSubtitle: 'Crop photos',
    keywords: ['crop', 'trim photo', 'aspect', 'square', '16:9', '4:3'],
  },
  {
    id: 'color_picker',
    name: 'Color Picker',
    description: 'Sample any photo pixel or adjust sliders to inspect HEX and RGB.',
    categoryId: CATEGORY_IMAGE,
    shortSubtitle: 'HEX & RGB',
    keywords: ['hex', 'rgb', 'eyedropper', 'palette', 'swatch', 'sample color'],
  },

  // PDF TOOLS
  {
    id: 'merge_pdf',
    name: 'Merge PDF',
    description: 'Combine two or more PDF documents into a single file.',
    categoryId: CATEGORY_PDF,
    shortSubtitle: 'Combine PDFs',
    keywords: ['combine pdf', 'join pdf', 'append pdf', 'document'],
  },
  {
    id: 'split_pdf',
    name: 'Split PDF',
    description: 'Extract a specific page range from a PDF into a new document.',
    categoryId: CATEGORY_PDF,
    shortSubtitle: 'Extract pages',
    keywords: ['extract pages', 'cut pdf', 'slice pdf', 'page range', 'document'],
  },
  {
    id: 'images_to_pdf',
    name: 'Images to PDF',
    description: 'Turn selected photos into a clean multi-page PDF.',
    categoryId: CATEGORY_PDF,
    shortSubtitle: 'Photos to PDF',
    keywords: ['photo to pdf', 'jpg to pdf', 'png to pdf', 'scan to pdf', 'pictures'],
  },
  {
    id: 'rotate_pdf',
    name: 'Rotate PDF',
    description: 'Rotate PDF pages by 90°, 180°, or 270° and export.',
    categoryId: CATEGORY_PDF,
    shortSubtitle: 'Fix orientation',
    keywords: ['turn pdf', 'orientation', 'landscape', 'portrait', '90 degrees'],
  },

  // NETWORK
  {
    id: 'wifi_analyzer',
    name: 'Wi-Fi Analyzer',
    description: 'Inspect active connection type, downlink estimate, RTT, and browser network details.',
    categoryId: CATEGORY_NETWORK,
    shortSubtitle: 'Connection & link',
    keywords: ['wifi', 'wlan', 'ssid', 'bssid', 'channel', 'dbm', 'signal strength', 'router'],
  },
  {
    id: 'speed_test',
    name: 'Internet Speed Test',
    description: 'Measure download, upload, ping, and jitter directly in the browser.',
    categoryId: CATEGORY_NETWORK,
    shortSubtitle: 'Bandwidth test',
    keywords: ['bandwidth', 'mbps', 'download', 'upload', 'librespeed', 'internet speed'],
  },
  {
    id: 'ping_test',
    name: 'Ping Test',
    description: 'Measure HTTP latency, jitter, and reachability to any HTTPS endpoint.',
    categoryId: CATEGORY_NETWORK,
    shortSubtitle: 'RTT & packet loss',
    keywords: ['latency', 'rtt', 'icmp', 'packet loss', 'jitter', 'host'],
  },
  {
    id: 'dns_lookup',
    name: 'DNS Lookup',
    description: 'Resolve A, AAAA, CNAME, MX, TXT, and NS records via DNS-over-HTTPS.',
    categoryId: CATEGORY_NETWORK,
    shortSubtitle: 'DNS records',
    keywords: ['domain', 'nameserver', 'ipv4', 'ipv6', 'a record', 'aaaa', 'resolve'],
  },
  {
    id: 'ip_info',
    name: 'IP Information',
    description: 'Inspect public IPv4/IPv6, ASN, ISP, timezone, and geolocation.',
    categoryId: CATEGORY_NETWORK,
    shortSubtitle: 'Public IP & ASN',
    keywords: ['public ip', 'local ip', 'geolocation', 'asn', 'isp', 'address'],
  },
  {
    id: 'network_report',
    name: 'Network Report',
    description: 'Generate and export consolidated network diagnostics with privacy controls.',
    categoryId: CATEGORY_NETWORK,
    shortSubtitle: 'Export diagnostics',
    keywords: ['diagnostics', 'share report', 'summary'],
  },

  // PRODUCTIVITY
  {
    id: 'clock',
    name: 'World Clock',
    description: 'View live local time alongside global city time zones.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'World time',
    keywords: ['timezone', 'time zone', 'utc', 'gmt', 'cities', 'world time'],
  },
  {
    id: 'weather',
    name: 'Weather',
    description: 'Check live temperature, wind speed, and humidity forecasts via Open-Meteo.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'Live forecast',
    keywords: ['forecast', 'rain', 'humidity', 'wind', 'climate'],
  },
  {
    id: 'stopwatch',
    name: 'Precision Stopwatch',
    description: 'Millisecond precision stopwatch with lap splits, best/worst analytics, and export.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'Lap splits & timing',
    keywords: ['lap', 'chronograph', 'elapsed', 'split timer'],
  },
  {
    id: 'countdown_timer',
    name: 'Countdown Timer',
    description: 'Custom H:M:S countdown timer with progress dial, presets, and audio chime.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'Alarms & presets',
    keywords: ['alarm', 'hourglass', 'countdown', 'alert'],
  },
  {
    id: 'pomodoro_timer',
    name: 'Pomodoro Timer',
    description: '25-minute deep focus timer with break cycles and session controls.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'Focus cycles',
    keywords: ['focus', 'study', '25 min', 'work session', 'break'],
  },
  {
    id: 'calendar',
    name: 'Calendar',
    description: 'Browse months and inspect dates, weekdays, and week numbers.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'Month view',
    keywords: ['dates', 'month', 'week number', 'schedule', 'day'],
  },
  {
    id: 'daily_tasks',
    name: 'Daily Tasks',
    description: 'Manage checklists and track completed daily tasks.',
    categoryId: CATEGORY_PRODUCTIVITY,
    shortSubtitle: 'Daily checklist',
    keywords: ['todo', 'to-do', 'checklist', 'tasks', 'reminder'],
  },

  // SENSORS
  {
    id: 'compass',
    name: 'Digital Compass',
    description: 'Measure magnetic heading and target bearing lock via device orientation sensors.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: 'Heading & bearing',
    keywords: ['north', 'bearing', 'azimuth', 'heading', 'orientation'],
  },
  {
    id: 'bubble_level',
    name: 'Bubble Level',
    description: 'Measure dual-axis pitch, roll, and surface tilt using orientation sensors.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: 'Pitch, roll & tilt',
    keywords: ['spirit level', 'inclinometer', 'tilt', 'pitch', 'roll', 'angle', 'slope'],
  },
  {
    id: 'sound_meter',
    name: 'Sound Meter',
    description: 'Measure real-time ambient noise levels in approximate decibels (dB) via microphone.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: 'Decibel (dB) meter',
    keywords: ['decibel', 'db', 'noise', 'spl', 'microphone', 'loudness'],
  },
  {
    id: 'light_meter',
    name: 'Light Meter',
    description: 'Measure ambient illuminance using the Ambient Light Sensor API or camera luminance.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: 'Illuminance (lux)',
    keywords: ['lux', 'illuminance', 'brightness', 'lumen', 'photometer'],
  },
  {
    id: 'magnetometer',
    name: 'Magnetometer',
    description: 'Measure 3-axis magnetic field strength in µT and mG where hardware sensors are exposed.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: '3-axis µT & EMF',
    keywords: ['emf', 'tesla', 'gauss', 'metal detector', 'magnetic field'],
  },
  {
    id: 'altimeter',
    name: 'Altimeter',
    description: 'Measure elevation and estimated atmospheric pressure using device geolocation.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: 'Altitude & hPa',
    keywords: ['altitude', 'barometer', 'elevation', 'hpa', 'pressure', 'height'],
  },
  {
    id: 'flashlight',
    name: 'Flashlight',
    description: 'Torch utility with camera LED when supported, screen light, strobe, and SOS Morse mode.',
    categoryId: CATEGORY_SENSORS,
    shortSubtitle: 'Torch, strobe & SOS',
    keywords: ['torch', 'led', 'strobe', 'sos', 'morse', 'lamp'],
  },

  // DEVELOPER TOOLS
  {
    id: 'json_formatter',
    name: 'JSON Formatter',
    description: 'Validate, pretty-print, and minify JSON payloads.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'Format & validate',
    keywords: ['prettify', 'minify', 'validate', 'pretty print', 'lint'],
  },
  {
    id: 'qr_generator',
    name: 'QR Generator',
    description: 'Generate QR codes and 9 barcode symbologies and export PNG.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'QR & barcodes',
    keywords: ['create qr', 'qr code', 'make barcode', 'url to qr', 'ean', 'code 128'],
  },
  {
    id: 'qr_scanner',
    name: 'QR Scanner & Studio',
    description: 'Scan QR codes with your camera or uploaded photos and classify payloads.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'Scan & decode',
    keywords: ['scan qr', 'barcode', 'camera scan', 'decoder'],
  },
  {
    id: 'password_generator',
    name: 'Password Generator',
    description: 'Generate cryptographically strong passwords with custom rules and entropy scoring.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'Secure random',
    keywords: ['passphrase', 'secret', 'random password', 'keygen', 'security'],
  },
  {
    id: 'uuid_generator',
    name: 'UUID Generator',
    description: 'Generate batch RFC 4122 version-4 unique identifiers.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'UUID v4',
    keywords: ['guid', 'uuid4', 'unique id', 'rfc 4122'],
  },
  {
    id: 'timestamp_converter',
    name: 'Timestamp Converter',
    description: 'Convert Unix epoch seconds/milliseconds to ISO & local dates.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'Unix & ISO',
    keywords: ['epoch', 'unix', 'iso 8601', 'millis', 'utc date'],
  },
  {
    id: 'base64_encoder',
    name: 'Base64 Encoder',
    description: 'Encode and decode UTF-8 text and URL-safe Base64 strings.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'Encode & decode',
    keywords: ['b64', 'encode', 'decode', 'utf-8', 'url safe'],
  },
  {
    id: 'haptic_tester',
    name: 'Vibration Meter',
    description: 'Measure device acceleration on an analog gauge and test vibration patterns.',
    categoryId: CATEGORY_DEVELOPER,
    shortSubtitle: 'Accelerometer gauge',
    keywords: ['vibration', 'accelerometer', 'tremor', 'seismic', 'shake'],
  },

  // DEVICE & SYSTEM
  {
    id: 'device_info',
    name: 'Device Information',
    description: 'Inspect browser, OS, CPU cores, memory estimate, and display metrics.',
    categoryId: CATEGORY_SYSTEM,
    shortSubtitle: 'Hardware, OS & display',
    keywords: ['specs', 'cpu', 'ram', 'model', 'browser', 'hardware'],
  },
  {
    id: 'battery_monitor',
    name: 'Battery Monitor',
    description: 'Monitor battery level, charging state, and estimated charge/discharge time.',
    categoryId: CATEGORY_SYSTEM,
    shortSubtitle: 'Power & charging',
    keywords: ['charging', 'battery', 'level', 'power'],
  },
  {
    id: 'storage_analyzer',
    name: 'Storage Analyzer',
    description: 'Analyze browser storage quota and AeroKit local data breakdown.',
    categoryId: CATEGORY_SYSTEM,
    shortSubtitle: 'Capacity & composition',
    keywords: ['disk space', 'free space', 'quota', 'localstorage', 'files'],
  },
  {
    id: 'clear_cache',
    name: 'Clear Cache',
    description: 'Inspect and clear AeroKit cached rates, browser Cache Storage, and cleaning history.',
    categoryId: CATEGORY_SYSTEM,
    shortSubtitle: 'App cache & history',
    keywords: ['junk', 'app cache', 'clean cache', 'cleaner', 'free space'],
  },
  {
    id: 'sensor_tester',
    name: 'Sensor Tester',
    description: 'Probe available browser and hardware sensor APIs with live readouts.',
    categoryId: CATEGORY_SYSTEM,
    shortSubtitle: 'Live hardware sensors',
    keywords: ['gyro', 'gyroscope', 'accelerometer', 'diagnostics', 'probe'],
  },
];

export const FEATURED_TOOL_IDS = [
  'scientific_calculator',
  'length_converter',
  'currency_converter',
  'pomodoro_timer',
  'speed_test',
  'json_formatter',
];

export const LIVE_SENSOR_TOOL_IDS = new Set([
  'compass',
  'bubble_level',
  'light_meter',
  'magnetometer',
  'altimeter',
  'sensor_tester',
  'haptic_tester',
]);

export const NETWORK_BADGE_TOOL_IDS = new Set([
  'wifi_analyzer',
  'speed_test',
  'ping_test',
  'dns_lookup',
  'ip_info',
  'network_report',
  'weather',
  'currency_converter',
]);

export function categoryById(id: string): AeroCategoryInfo | undefined {
  return CATEGORIES.find((c) => c.id === id);
}

export function toolById(id: string): AeroToolItem | undefined {
  return TOOLS.find((t) => t.id === id);
}

export function toolsForCategory(categoryId: string): AeroToolItem[] {
  return TOOLS.filter((t) => t.categoryId === categoryId);
}

export const FEATURED_TOOLS: AeroToolItem[] = FEATURED_TOOL_IDS
  .map((id) => toolById(id))
  .filter((t): t is AeroToolItem => Boolean(t));

export function resolveToolBadge(
  tool: AeroToolItem,
  opts: { isFavorite?: boolean; openCount?: number; isActive?: boolean } = {},
): { label: string; highlighted: boolean } {
  if (opts.isActive) return { label: 'ACTIVE', highlighted: true };
  if (opts.isFavorite) return { label: 'PINNED', highlighted: true };
  if ((opts.openCount ?? 0) >= 2) return { label: `${opts.openCount}×`, highlighted: true };
  if (tool.id === 'sound_meter') return { label: 'MIC', highlighted: true };
  if (tool.id === 'flashlight' || tool.id === 'qr_scanner') return { label: 'CAM', highlighted: true };
  if (LIVE_SENSOR_TOOL_IDS.has(tool.id)) return { label: 'LIVE', highlighted: true };
  if (NETWORK_BADGE_TOOL_IDS.has(tool.id)) return { label: 'NET', highlighted: false };
  switch (tool.categoryId) {
    case CATEGORY_SYSTEM:
      return { label: 'SYS', highlighted: false };
    case CATEGORY_CALCULATOR:
      return { label: 'CALC', highlighted: false };
    case CATEGORY_CONVERTER:
      return { label: 'CONV', highlighted: false };
    case CATEGORY_TEXT:
      return { label: 'TEXT', highlighted: false };
    case CATEGORY_IMAGE:
      return { label: 'IMG', highlighted: false };
    case CATEGORY_PDF:
      return { label: 'PDF', highlighted: false };
    case CATEGORY_DEVELOPER:
      return { label: 'DEV', highlighted: false };
    case CATEGORY_PRODUCTIVITY:
      return { label: 'TIME', highlighted: false };
    default:
      return { label: 'TOOL', highlighted: false };
  }
}

export function searchTools(query: string, categoryId?: string | null): AeroToolItem[] {
  const base = categoryId ? toolsForCategory(categoryId) : TOOLS;
  const trimmed = query.trim().toLowerCase();
  if (!trimmed) return base;
  const tokens = trimmed.split(/\s+/).filter(Boolean);

  const scored: Array<{ tool: AeroToolItem; score: number }> = [];
  for (const tool of base) {
    const nameLower = tool.name.toLowerCase();
    const nameWords = nameLower.split(/[\s\-&/]+/).filter(Boolean);
    const subtitleLower = tool.shortSubtitle.toLowerCase();
    const descLower = tool.description.toLowerCase();
    const catName = categoryById(tool.categoryId)?.name.toLowerCase() ?? '';
    const kws = tool.keywords.map((k) => k.toLowerCase());

    let score: number | null = null;
    if (nameLower === trimmed) score = 0;
    else if (nameLower.startsWith(trimmed)) score = 1;
    else if (nameWords.some((w) => w.startsWith(trimmed))) score = 2;
    else if (nameLower.includes(trimmed) || kws.some((k) => k === trimmed || k.startsWith(trimmed))) score = 3;
    else if (subtitleLower.includes(trimmed) || kws.some((k) => k.includes(trimmed))) score = 4;
    else if (descLower.includes(trimmed) || tool.categoryId.includes(trimmed) || catName.includes(trimmed)) score = 5;
    else if (
      tokens.length > 1 &&
      tokens.every(
        (tk) =>
          nameLower.includes(tk) ||
          subtitleLower.includes(tk) ||
          descLower.includes(tk) ||
          tool.categoryId.includes(tk) ||
          catName.includes(tk) ||
          kws.some((k) => k.includes(tk)),
      )
    ) {
      score = 6;
    }

    if (score !== null) scored.push({ tool, score });
  }

  return scored
    .sort((a, b) => a.score - b.score || a.tool.name.localeCompare(b.tool.name))
    .map((s) => s.tool);
}

export function exploreTools(query = '', categoryId?: string | null): AeroToolItem[] {
  const base = (categoryId ? toolsForCategory(categoryId) : TOOLS).slice().sort((a, b) =>
    a.name.localeCompare(b.name),
  );
  if (!query.trim()) return base;
  const matchSet = new Set(searchTools(query, categoryId).map((t) => t.id));
  return base.filter((t) => matchSet.has(t.id));
}
