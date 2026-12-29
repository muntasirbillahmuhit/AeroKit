export function formatJson(raw: string, indentSpaces: number, minified: boolean): { output: string; error: string | null } {
  const trimmed = raw.trim();
  if (!trimmed) return { output: '', error: null };
  try {
    const parsed = JSON.parse(trimmed);
    return {
      output: minified ? JSON.stringify(parsed) : JSON.stringify(parsed, null, indentSpaces),
      error: null,
    };
  } catch (e) {
    return { output: '', error: e instanceof Error ? e.message : 'Invalid JSON' };
  }
}

export function generateUuids(count: number, uppercase: boolean, removeHyphens: boolean): string {
  const safe = Math.max(1, Math.min(50, Math.floor(count)));
  const out: string[] = [];
  for (let i = 0; i < safe; i++) {
    let id =
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
            const r = (Math.random() * 16) | 0;
            const v = c === 'x' ? r : (r & 0x3) | 0x8;
            return v.toString(16);
          });
    if (removeHyphens) id = id.replace(/-/g, '');
    if (uppercase) id = id.toUpperCase();
    out.push(id);
  }
  return out.join('\n');
}

export function parseEpochTimestamp(
  rawInput: string,
  forceMillis: boolean | null = null,
): { utc: string; local: string; millis: number; seconds: number; unitDetected: string; error: string | null } {
  const trimmed = rawInput.trim();
  if (!trimmed) {
    return { utc: '', local: '', millis: 0, seconds: 0, unitDetected: '', error: 'Enter a Unix timestamp in seconds or milliseconds.' };
  }
  if (!/^-?\d+$/.test(trimmed)) {
    return { utc: '', local: '', millis: 0, seconds: 0, unitDetected: '', error: 'Enter a valid integer Unix timestamp.' };
  }
  const num = Number(trimmed);
  if (!Number.isSafeInteger(num)) {
    return { utc: '', local: '', millis: 0, seconds: 0, unitDetected: '', error: 'Timestamp exceeds safe integer range.' };
  }
  const isMillis = forceMillis ?? (num < -99_999_999_999 || num > 99_999_999_999);
  const millis = isMillis ? num : num * 1000;
  const date = new Date(millis);
  if (Number.isNaN(date.getTime())) {
    return { utc: '', local: '', millis: 0, seconds: 0, unitDetected: '', error: 'Date out of range.' };
  }
  return {
    utc: date.toISOString().replace(/\.\d{3}Z$/, 'Z'),
    local: date.toLocaleString(undefined, {
      weekday: 'short',
      year: 'numeric',
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      timeZoneName: 'short',
    }),
    millis,
    seconds: Math.floor(millis / 1000),
    unitDetected: isMillis ? 'Milliseconds' : 'Seconds',
    error: null,
  };
}

export function transformBase64(input: string, decodeMode: boolean, urlSafe: boolean): { output: string; error: string | null } {
  try {
    if (decodeMode) {
      const compact = input.replace(/\s+/g, '');
      if (!compact) return { output: '', error: null };
      const re = urlSafe ? /^[A-Za-z0-9\-_]+=*$/ : /^[A-Za-z0-9+/]+=*$/;
      if (!re.test(compact)) {
        return { output: '', error: `Invalid Base64 characters for ${urlSafe ? 'URL-safe' : 'standard'} mode.` };
      }
      let norm = urlSafe ? compact.replace(/-/g, '+').replace(/_/g, '/') : compact;
      while (norm.length % 4 !== 0) norm += '=';
      const bin = atob(norm);
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      return { output: new TextDecoder('utf-8', { fatal: false }).decode(bytes), error: null };
    }
    const bytes = new TextEncoder().encode(input);
    let bin = '';
    for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
    let enc = btoa(bin);
    if (urlSafe) enc = enc.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
    return { output: enc, error: null };
  } catch (e) {
    return { output: '', error: e instanceof Error ? e.message : 'Invalid Base64 input' };
  }
}

// PasswordGeneratorEngine port
export const UPPERCASE_CHARS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
export const LOWERCASE_CHARS = 'abcdefghijklmnopqrstuvwxyz';
export const DIGIT_CHARS = '0123456789';
export const DEFAULT_SYMBOLS = '!@#$%^&*()-_=+[]{}?~';
const AMBIGUOUS = new Set(['0', 'O', 'o', '1', 'l', 'I']);

export interface PasswordConfig {
  length: number;
  includeUppercase: boolean;
  includeLowercase: boolean;
  includeDigits: boolean;
  includeSymbols: boolean;
  excludeAmbiguous: boolean;
  requireEachSelectedType: boolean;
  customSymbols: string;
}

export interface PasswordStrengthReport {
  entropyBits: number;
  poolSize: number;
  level: 'Weak' | 'Fair' | 'Good' | 'Strong' | 'Very Strong';
  progress: number;
  upperCount: number;
  lowerCount: number;
  digitCount: number;
  symbolCount: number;
}

function secureRandomInt(max: number): number {
  if (max <= 1) return 0;
  const buf = new Uint32Array(1);
  const limit = Math.floor(0x1_0000_0000 / max) * max;
  let val = 0;
  do {
    crypto.getRandomValues(buf);
    val = buf[0];
  } while (val >= limit);
  return val % max;
}

export function sanitizeSymbols(raw: string): string {
  const seen = new Set<string>();
  for (const ch of raw) {
    if (!/\s/.test(ch) && !/[a-zA-Z0-9]/.test(ch)) seen.add(ch);
  }
  return seen.size === 0 ? DEFAULT_SYMBOLS : Array.from(seen).join('');
}

export function generatePassword(config: PasswordConfig): { password: string; strength: PasswordStrengthReport } {
  const length = Math.max(4, Math.min(64, config.length));
  const filterAmb = (s: string) => (config.excludeAmbiguous ? s.split('').filter((c) => !AMBIGUOUS.has(c)).join('') : s);
  const pools: string[] = [];
  if (config.includeUppercase) {
    const p = filterAmb(UPPERCASE_CHARS);
    if (p) pools.push(p);
  }
  if (config.includeLowercase) {
    const p = filterAmb(LOWERCASE_CHARS);
    if (p) pools.push(p);
  }
  if (config.includeDigits) {
    const p = filterAmb(DIGIT_CHARS);
    if (p) pools.push(p);
  }
  if (config.includeSymbols) {
    const p = filterAmb(sanitizeSymbols(config.customSymbols));
    if (p) pools.push(p);
  }
  if (pools.length === 0) {
    pools.push(filterAmb(LOWERCASE_CHARS), filterAmb(DIGIT_CHARS));
  }

  const masterPool = Array.from(new Set(pools.join('').split(''))).join('');
  const chars: string[] = [];
  if (config.requireEachSelectedType) {
    const req = pools.length <= length ? pools : pools.slice(0, length);
    for (const pool of req) chars.push(pool[secureRandomInt(pool.length)]);
  }
  while (chars.length < length) {
    chars.push(masterPool[secureRandomInt(masterPool.length)]);
  }
  for (let i = chars.length - 1; i > 0; i--) {
    const j = secureRandomInt(i + 1);
    const tmp = chars[i];
    chars[i] = chars[j];
    chars[j] = tmp;
  }
  const password = chars.join('');
  return { password, strength: evaluatePasswordStrength(password, masterPool.length) };
}

export function evaluatePasswordStrength(password: string, poolSize?: number): PasswordStrengthReport {
  let upperCount = 0;
  let lowerCount = 0;
  let digitCount = 0;
  let symbolCount = 0;
  for (const ch of password) {
    if (ch >= 'A' && ch <= 'Z') upperCount++;
    else if (ch >= 'a' && ch <= 'z') lowerCount++;
    else if (ch >= '0' && ch <= '9') digitCount++;
    else symbolCount++;
  }
  let effectivePool = poolSize ?? 0;
  if (effectivePool <= 0) {
    if (upperCount) effectivePool += 26;
    if (lowerCount) effectivePool += 26;
    if (digitCount) effectivePool += 10;
    if (symbolCount) effectivePool += DEFAULT_SYMBOLS.length;
    effectivePool = Math.max(1, effectivePool);
  }
  const entropyBits = !password || effectivePool <= 1 ? 0 : password.length * Math.log2(effectivePool);
  const level =
    entropyBits < 36
      ? 'Weak'
      : entropyBits < 56
        ? 'Fair'
        : entropyBits < 76
          ? 'Good'
          : entropyBits < 100
            ? 'Strong'
            : 'Very Strong';
  const progress = Math.max(0.08, Math.min(1, entropyBits / 112));
  return { entropyBits, poolSize: effectivePool, level, progress, upperCount, lowerCount, digitCount, symbolCount };
}

export function classifyScannedPayload(rawText: string, formatName = 'QR_CODE'): { type: string; detailHint?: string } {
  const t = rawText.trim();
  if (/^https?:\/\//i.test(t)) return { type: 'Web Link' };
  if (/^WIFI:/i.test(t)) {
    const ssid = t.match(/S:([^;]+)/)?.[1];
    return { type: 'Wi-Fi Network', detailHint: ssid ? `SSID: ${ssid}` : undefined };
  }
  if (/^mailto:/i.test(t)) return { type: 'Email', detailHint: t.slice(7).split('?')[0] };
  if (/^tel:/i.test(t)) return { type: 'Phone', detailHint: t.slice(4) };
  if (['EAN_13', 'EAN_8', 'UPC_A', 'UPC_E'].includes(formatName)) {
    return { type: 'Product Barcode', detailHint: `Retail GTIN (${formatName})` };
  }
  return { type: 'Text / Data' };
}

export const BARCODE_SYMBOLOGIES = [
  { id: 'qrcode', label: 'QR Code', sample: 'https://aerokit.app', hint: 'Any text, URL, Wi-Fi, email, or UTF-8 payload', is2d: true },
  { id: 'code128', label: 'Code 128', sample: 'AEROKIT-2026', hint: 'Alphanumeric & ASCII symbols', is2d: false },
  { id: 'ean13', label: 'EAN-13', sample: '4006381333931', hint: '12 or 13 digits', is2d: false },
  { id: 'upca', label: 'UPC-A', sample: '036000291452', hint: '11 or 12 digits', is2d: false },
  { id: 'code39', label: 'Code 39', sample: 'AERO-104', hint: 'Uppercase A–Z, 0–9, - . space $ / + %', is2d: false },
  { id: 'ean8', label: 'EAN-8', sample: '96385074', hint: '7 or 8 digits', is2d: false },
  { id: 'interleaved2of5', label: 'ITF-14', sample: '12345678901231', hint: 'Even number of digits', is2d: false },
  { id: 'datamatrix', label: 'Data Matrix', sample: 'AEROKIT-DM-2026', hint: 'Compact 2D square code', is2d: true },
  { id: 'azteccode', label: 'Aztec', sample: 'AEROKIT-PASS-01', hint: 'Compact 2D bullseye code', is2d: true },
  { id: 'pdf417', label: 'PDF417', sample: 'AeroKit ID Payload 2026', hint: 'Stacked 2D barcode', is2d: false },
] as const;
