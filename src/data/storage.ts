import type {
  AeroBackupBundle,
  CacheCleanHistoryItem,
  CityCoord,
  NetworkSessionSnapshot,
  NoteItem,
  RecentToolEntry,
  SpeedTestRecord,
  ThemePreferences,
  TodoItem,
  ToolHandoffPayload,
} from './types';
import { FEATURED_TOOLS, toolById, type AeroToolItem } from './toolRegistry';

export const STORAGE_KEYS = {
  theme: 'aerokit_theme_prefs',
  favorites: 'aerokit_favorites_prefs',
  recents: 'aerokit_recent_tools_prefs',
  notes: 'aerokit_notes',
  todos: 'aerokit_todos',
  speedHistory: 'aerokit_speedtest_history',
  cacheHistory: 'aerokit_cache_history',
  currencyCache: 'aerokit_currency_cache',
  weatherPrefs: 'aerokit_weather_prefs',
  weatherCache: 'aerokit_weather_cache',
  basicCalcHistory: 'aerokit_basic_calc_history',
  colorSwatches: 'aerokit_color_swatches',
} as const;

export function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

export function writeJson<T>(key: string, value: T): void {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore quota errors
  }
}

export const DEFAULT_THEME_PREFS: ThemePreferences = {
  themeMode: 'light',
  dynamicColor: false,
  hapticFeedback: true,
  reducedMotion: false,
};

export function loadThemePrefs(): ThemePreferences {
  const saved = readJson<Partial<ThemePreferences>>(STORAGE_KEYS.theme, {});
  const mode = saved.themeMode === 'dark' || saved.themeMode === 'system' || saved.themeMode === 'light'
    ? saved.themeMode
    : 'light';
  return {
    themeMode: mode,
    dynamicColor: Boolean(saved.dynamicColor),
    hapticFeedback: saved.hapticFeedback !== false,
    reducedMotion: Boolean(saved.reducedMotion),
  };
}

export function saveThemePrefs(prefs: ThemePreferences): void {
  writeJson(STORAGE_KEYS.theme, prefs);
}

export function loadFavorites(): string[] {
  const arr = readJson<string[]>(STORAGE_KEYS.favorites, []);
  if (!Array.isArray(arr)) return [];
  return Array.from(new Set(arr.filter((id) => typeof id === 'string' && Boolean(toolById(id)))));
}

export function saveFavorites(ids: string[]): void {
  const clean = Array.from(new Set(ids.filter((id) => Boolean(toolById(id)))));
  writeJson(STORAGE_KEYS.favorites, clean);
}

export function loadRecents(): RecentToolEntry[] {
  const arr = readJson<RecentToolEntry[]>(STORAGE_KEYS.recents, []);
  if (!Array.isArray(arr)) return [];
  return arr.filter(
    (e) =>
      e &&
      typeof e.toolId === 'string' &&
      Boolean(toolById(e.toolId)) &&
      typeof e.timestampMillis === 'number' &&
      e.timestampMillis > 0,
  );
}

export function saveRecents(entries: RecentToolEntry[]): void {
  writeJson(STORAGE_KEYS.recents, entries.slice(0, 40));
}

export function resolveQuickAccessTools(entries: RecentToolEntry[], maxCount = 6): AeroToolItem[] {
  const result: AeroToolItem[] = [];
  const seen = new Set<string>();
  const sorted = [...entries].sort(
    (a, b) => b.openCount - a.openCount || b.timestampMillis - a.timestampMillis,
  );
  for (const e of sorted) {
    if (result.length >= maxCount) return result;
    const t = toolById(e.toolId);
    if (t && !seen.has(t.id)) {
      seen.add(t.id);
      result.push(t);
    }
  }
  for (const f of FEATURED_TOOLS) {
    if (result.length >= maxCount) return result;
    if (!seen.has(f.id)) {
      seen.add(f.id);
      result.push(f);
    }
  }
  return result;
}

export function loadNotes(): NoteItem[] {
  const arr = readJson<NoteItem[]>(STORAGE_KEYS.notes, []);
  return Array.isArray(arr) ? arr : [];
}
export function saveNotes(notes: NoteItem[]): void {
  writeJson(STORAGE_KEYS.notes, notes);
}

export function loadTodos(): TodoItem[] {
  const arr = readJson<TodoItem[]>(STORAGE_KEYS.todos, []);
  return Array.isArray(arr) ? arr : [];
}
export function saveTodos(todos: TodoItem[]): void {
  writeJson(STORAGE_KEYS.todos, todos);
}

export function loadSpeedHistory(): SpeedTestRecord[] {
  const arr = readJson<SpeedTestRecord[]>(STORAGE_KEYS.speedHistory, []);
  return Array.isArray(arr) ? arr : [];
}
export function saveSpeedHistory(records: SpeedTestRecord[]): void {
  writeJson(STORAGE_KEYS.speedHistory, records.slice(0, 50));
}

export function loadCacheHistory(): CacheCleanHistoryItem[] {
  const arr = readJson<CacheCleanHistoryItem[]>(STORAGE_KEYS.cacheHistory, []);
  return Array.isArray(arr) ? arr : [];
}
export function saveCacheHistory(records: CacheCleanHistoryItem[]): void {
  writeJson(STORAGE_KEYS.cacheHistory, records.slice(0, 50));
}

export interface WeatherPrefs {
  unit: 'metric' | 'imperial';
  favorites: CityCoord[];
  lastCity: CityCoord | null;
}
export function loadWeatherPrefs(): WeatherPrefs {
  const saved = readJson<Partial<WeatherPrefs>>(STORAGE_KEYS.weatherPrefs, {});
  return {
    unit: saved.unit === 'imperial' ? 'imperial' : 'metric',
    favorites: Array.isArray(saved.favorites) ? saved.favorites : [],
    lastCity: saved.lastCity ?? null,
  };
}
export function saveWeatherPrefs(prefs: WeatherPrefs): void {
  writeJson(STORAGE_KEYS.weatherPrefs, prefs);
}

// Single-shot tool handoff broker (port of AeroToolHandoff.kt)
const pendingHandoffs = new Map<string, ToolHandoffPayload>();
export function publishHandoff(payload: ToolHandoffPayload): void {
  if (!payload.targetToolId || !payload.text.trim()) return;
  pendingHandoffs.set(payload.targetToolId, payload);
}
export function consumeHandoff(targetToolId: string): ToolHandoffPayload | null {
  const item = pendingHandoffs.get(targetToolId) ?? null;
  if (item) pendingHandoffs.delete(targetToolId);
  return item;
}
export function looksLikeJson(text: string): boolean {
  const t = text.trim();
  if (t.length < 2) return false;
  return (t.startsWith('{') && t.endsWith('}')) || (t.startsWith('[') && t.endsWith(']'));
}

// In-memory network diagnostics session store (used by Network Report)
const sessionListeners = new Set<() => void>();
let networkSession: NetworkSessionSnapshot = {};
export function getNetworkSession(): NetworkSessionSnapshot {
  return networkSession;
}
export function updateNetworkSession(patch: Partial<NetworkSessionSnapshot>): void {
  networkSession = { ...networkSession, ...patch };
  sessionListeners.forEach((fn) => fn());
}
export function subscribeNetworkSession(fn: () => void): () => void {
  sessionListeners.add(fn);
  return () => {
    sessionListeners.delete(fn);
  };
}

// Backup export / import (port of AeroBackupRepository.kt)
export function createBackupBundle(): AeroBackupBundle {
  return {
    app: 'AeroKit',
    schemaVersion: 1,
    exportedAtMillis: Date.now(),
    favoriteToolIds: loadFavorites(),
    recentTools: loadRecents(),
    speedTestRecords: loadSpeedHistory(),
    notes: loadNotes(),
    todos: loadTodos(),
    themePreferences: loadThemePrefs(),
  };
}

export function parseBackupBundle(raw: string): AeroBackupBundle {
  if (!raw.trim()) throw new Error('Backup file is empty.');
  const parsed = JSON.parse(raw) as AeroBackupBundle;
  if (!parsed || String(parsed.app).toLowerCase() !== 'aerokit') {
    throw new Error('Unsupported backup source. Expected an AeroKit backup JSON file.');
  }
  if (!parsed.schemaVersion || parsed.schemaVersion < 1 || parsed.schemaVersion > 1) {
    throw new Error(`Unsupported backup schema version: ${parsed.schemaVersion}`);
  }
  return {
    ...parsed,
    favoriteToolIds: (parsed.favoriteToolIds ?? []).filter((id) => Boolean(toolById(id))),
    recentTools: (parsed.recentTools ?? []).filter((r) => r && r.timestampMillis > 0 && Boolean(toolById(r.toolId))),
    speedTestRecords: (parsed.speedTestRecords ?? []).filter(
      (s) => s && typeof s.downloadMbps === 'number' && typeof s.uploadMbps === 'number',
    ),
    notes: (parsed.notes ?? []).filter((n) => n && n.id && (n.title || n.content)),
    todos: (parsed.todos ?? []).filter((t) => t && t.id && t.text),
  };
}

export function restoreBackupBundle(bundle: AeroBackupBundle, mode: 'merge' | 'replace'): {
  notesCount: number;
  todosCount: number;
  favoritesCount: number;
  recentsCount: number;
  speedTestsCount: number;
} {
  const merge = mode === 'merge';
  const favs = merge
    ? Array.from(new Set([...loadFavorites(), ...bundle.favoriteToolIds]))
    : Array.from(new Set(bundle.favoriteToolIds));
  saveFavorites(favs);

  const recents = merge
    ? (() => {
        const map = new Map<string, RecentToolEntry>();
        for (const r of [...loadRecents(), ...bundle.recentTools]) {
          const ex = map.get(r.toolId);
          map.set(
            r.toolId,
            ex
              ? {
                  toolId: r.toolId,
                  timestampMillis: Math.max(ex.timestampMillis, r.timestampMillis),
                  openCount: Math.max(ex.openCount, r.openCount || 1),
                }
              : { ...r, openCount: Math.max(1, r.openCount || 1) },
          );
        }
        return Array.from(map.values())
          .sort((a, b) => b.timestampMillis - a.timestampMillis)
          .slice(0, 40);
      })()
    : bundle.recentTools.slice(0, 40);
  saveRecents(recents);

  const speeds = merge
    ? (() => {
        const map = new Map<string, SpeedTestRecord>();
        for (const s of [...loadSpeedHistory(), ...bundle.speedTestRecords]) {
          map.set(s.id, s);
        }
        return Array.from(map.values()).sort((a, b) => b.timestampMillis - a.timestampMillis);
      })()
    : bundle.speedTestRecords;
  saveSpeedHistory(speeds);

  const notes = merge
    ? (() => {
        const map = new Map<string, NoteItem>();
        for (const n of loadNotes()) map.set(n.id, n);
        for (const n of bundle.notes) {
          const ex = map.get(n.id);
          if (!ex || n.updatedAt > ex.updatedAt) map.set(n.id, n);
        }
        return Array.from(map.values()).sort((a, b) => b.updatedAt - a.updatedAt);
      })()
    : bundle.notes;
  saveNotes(notes);

  const todos = merge
    ? (() => {
        const map = new Map<string, TodoItem>();
        for (const t of loadTodos()) map.set(t.id, t);
        for (const t of bundle.todos) {
          if (!map.has(t.id)) map.set(t.id, t);
        }
        return Array.from(map.values());
      })()
    : bundle.todos;
  saveTodos(todos);

  if (!merge && bundle.themePreferences) {
    saveThemePrefs({
      ...DEFAULT_THEME_PREFS,
      ...bundle.themePreferences,
    });
  }

  return {
    notesCount: notes.length,
    todosCount: todos.length,
    favoritesCount: favs.length,
    recentsCount: recents.length,
    speedTestsCount: speeds.length,
  };
}

export function getLocalStorageBreakdown(): Array<{ key: string; label: string; bytes: number; isCache: boolean }> {
  const labels: Record<string, { label: string; isCache: boolean }> = {
    [STORAGE_KEYS.theme]: { label: 'Appearance & preferences', isCache: false },
    [STORAGE_KEYS.favorites]: { label: 'Pinned favorite tools', isCache: false },
    [STORAGE_KEYS.recents]: { label: 'Tool usage history', isCache: false },
    [STORAGE_KEYS.notes]: { label: 'Quick notes', isCache: false },
    [STORAGE_KEYS.todos]: { label: 'Daily tasks', isCache: false },
    [STORAGE_KEYS.speedHistory]: { label: 'Speed test history', isCache: true },
    [STORAGE_KEYS.cacheHistory]: { label: 'Cache cleaning log', isCache: false },
    [STORAGE_KEYS.currencyCache]: { label: 'Cached exchange rates', isCache: true },
    [STORAGE_KEYS.weatherPrefs]: { label: 'Saved weather cities', isCache: false },
    [STORAGE_KEYS.weatherCache]: { label: 'Cached weather data', isCache: true },
    [STORAGE_KEYS.basicCalcHistory]: { label: 'Calculator tape', isCache: true },
    [STORAGE_KEYS.colorSwatches]: { label: 'Saved color swatches', isCache: false },
  };
  const items: Array<{ key: string; label: string; bytes: number; isCache: boolean }> = [];
  try {
    for (let i = 0; i < localStorage.length; i++) {
      const k = localStorage.key(i);
      if (!k) continue;
      const val = localStorage.getItem(k) ?? '';
      const bytes = new Blob([k + val]).size;
      const meta = labels[k] ?? { label: k, isCache: false };
      items.push({ key: k, label: meta.label, bytes, isCache: meta.isCache });
    }
  } catch {
    // ignore
  }
  return items.sort((a, b) => b.bytes - a.bytes);
}

export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const idx = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  const val = bytes / Math.pow(1024, idx);
  return `${val >= 100 || idx === 0 ? val.toFixed(0) : val.toFixed(1)} ${units[idx]}`;
}

export function triggerHaptic(enabled: boolean, pattern: number | number[] = 12): void {
  if (!enabled) return;
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(pattern);
    }
  } catch {
    // ignore
  }
}

export function downloadBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function groupLabel(timestampMillis: number, nowMillis = Date.now()): string {
  const d = new Date(timestampMillis);
  const today = new Date(nowMillis);
  const yesterday = new Date(nowMillis - 86_400_000);
  const sameDay = (a: Date, b: Date) =>
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate();
  if (sameDay(d, today)) return 'Today';
  if (sameDay(d, yesterday)) return 'Yesterday';
  return 'Earlier';
}

export function formatMinimalTimestamp(timestampMillis: number): string {
  const d = new Date(timestampMillis);
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  const mon = d.toLocaleString(undefined, { month: 'short' });
  return `${hh}:${mm} · ${mon} ${d.getDate()}`;
}
