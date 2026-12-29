export type ThemeMode = 'system' | 'light' | 'dark';

export interface ThemePreferences {
  themeMode: ThemeMode;
  dynamicColor: boolean;
  hapticFeedback: boolean;
  reducedMotion: boolean;
}

export interface RecentToolEntry {
  toolId: string;
  timestampMillis: number;
  openCount: number;
}

export interface NoteItem {
  id: string;
  title: string;
  content: string;
  updatedAt: number;
}

export interface TodoItem {
  id: string;
  text: string;
  isDone: boolean;
}

export interface SpeedTestRecord {
  id: string;
  timestampMillis: number;
  downloadMbps: number;
  uploadMbps: number;
  pingMs: number;
  jitterMs: number;
  serverName: string;
}

export interface CacheCleanHistoryItem {
  id: string;
  timestampMillis: number;
  mode: string;
  itemsCleared: number;
  freedBytes: number;
  summary: string;
}

export interface ToolHandoffPayload {
  targetToolId: string;
  text: string;
  titleHint?: string;
  base64DecodeHint?: boolean;
}

export interface AeroBackupBundle {
  app: string;
  schemaVersion: number;
  exportedAtMillis: number;
  favoriteToolIds: string[];
  recentTools: RecentToolEntry[];
  speedTestRecords: SpeedTestRecord[];
  notes: NoteItem[];
  todos: TodoItem[];
  themePreferences?: {
    themeMode: ThemeMode;
    dynamicColor: boolean;
    hapticFeedback: boolean;
    reducedMotion?: boolean;
  };
}

export interface StopwatchLap {
  lapNumber: number;
  lapDurationMs: number;
  totalElapsedMs: number;
}

export interface CityCoord {
  name: string;
  lat: number;
  lon: number;
  region?: string;
  country?: string;
  timezoneId?: string;
}

export interface HourlyForecastItem {
  timeLabel: string;
  tempC: number;
  weatherCode: number;
  precipProb: number | null;
}

export interface DailyForecastItem {
  dateIso: string;
  dayLabel: string;
  weatherCode: number;
  highC: number;
  lowC: number;
  precipProb: number | null;
}

export interface WeatherReport {
  city: string;
  tempC: number;
  humidity: number;
  windKmh: number;
  condition: string;
  fetchedAtMillis: number;
  feelsLikeC: number | null;
  weatherCode: number;
  isDay: boolean;
  timezoneId: string;
  utcOffsetSeconds: number;
  todayHighC: number | null;
  todayLowC: number | null;
  sunrise: string | null;
  sunset: string | null;
  hourly: HourlyForecastItem[];
  daily: DailyForecastItem[];
}

export interface IpLookupDetails {
  ip: string;
  ipVersion: string;
  city?: string;
  region?: string;
  country?: string;
  countryCode?: string;
  continent?: string;
  postal?: string;
  latitude?: number;
  longitude?: number;
  isp?: string;
  organization?: string;
  asn?: string;
  domain?: string;
  hostname?: string;
  timezoneId?: string;
  timezoneOffset?: string;
  currencyCode?: string;
  providerName: string;
  fetchedAtMillis: number;
}

export interface DnsRecord {
  name: string;
  type: number;
  typeName: string;
  TTL: number;
  data: string;
}

export interface PingResult {
  host: string;
  avgMs: number | null;
  minMs: number | null;
  maxMs: number | null;
  jitterMs: number | null;
  packetLossPct: number;
  samples: Array<{ seq: number; ms: number | null; ok: boolean }>;
  timestampMillis: number;
}

export interface NetworkSessionSnapshot {
  ipDetails?: IpLookupDetails;
  lastPing?: PingResult;
  lastDns?: { domain: string; recordType: string; records: DnsRecord[]; latencyMs: number; provider: string; timestampMillis: number };
  lastSpeed?: SpeedTestRecord;
}

export type AppView =
  | { kind: 'tab'; tab: 'home' | 'explore' | 'favorites' | 'history' | 'settings' }
  | { kind: 'category'; categoryId: string }
  | { kind: 'settings-sub'; section: 'appearance' | 'general' | 'tools' | 'storage' | 'about' }
  | { kind: 'tool'; toolId: string; initialTab?: string };
