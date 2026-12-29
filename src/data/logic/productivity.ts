import type { CityCoord, StopwatchLap } from '../types';

export const MAX_TASK_LENGTH = 160;

export const DEFAULT_WORLD_ZONES = [
  { city: 'UTC', timeZoneId: 'UTC', country: 'Coordinated Universal Time' },
  { city: 'New York', timeZoneId: 'America/New_York', country: 'United States' },
  { city: 'London', timeZoneId: 'Europe/London', country: 'United Kingdom' },
  { city: 'Dubai', timeZoneId: 'Asia/Dubai', country: 'United Arab Emirates' },
  { city: 'Dhaka', timeZoneId: 'Asia/Dhaka', country: 'Bangladesh' },
  { city: 'Tokyo', timeZoneId: 'Asia/Tokyo', country: 'Japan' },
  { city: 'Sydney', timeZoneId: 'Australia/Sydney', country: 'Australia' },
];

export const COUNTDOWN_PRESETS: Array<{ label: string; ms: number }> = [
  { label: '30s', ms: 30_000 },
  { label: '1m', ms: 60_000 },
  { label: '3m', ms: 3 * 60_000 },
  { label: '5m', ms: 5 * 60_000 },
  { label: '10m', ms: 10 * 60_000 },
  { label: '15m', ms: 15 * 60_000 },
  { label: '25m', ms: 25 * 60_000 },
  { label: '45m', ms: 45 * 60_000 },
  { label: '1h', ms: 60 * 60_000 },
];

export const COUNTDOWN_TAGS = ['Countdown Timer', 'Focus', 'Cooking', 'Workout', 'Break'];

export const DEFAULT_WEATHER_CITIES: CityCoord[] = [
  { name: 'Dhaka', lat: 23.8103, lon: 90.4125, region: 'Dhaka Division', country: 'Bangladesh' },
  { name: 'London', lat: 51.5072, lon: -0.1276, region: 'England', country: 'United Kingdom' },
  { name: 'New York', lat: 40.7128, lon: -74.006, region: 'New York', country: 'United States' },
  { name: 'Tokyo', lat: 35.6762, lon: 139.6503, region: 'Tokyo', country: 'Japan' },
  { name: 'Dubai', lat: 25.2048, lon: 55.2708, region: 'Dubai', country: 'United Arab Emirates' },
];

export function formatStopwatchTime(ms: number): string {
  const safe = Math.max(0, Math.floor(ms));
  const hours = Math.floor(safe / 3_600_000);
  const mins = Math.floor((safe % 3_600_000) / 60_000);
  const secs = Math.floor((safe % 60_000) / 1000);
  const centis = Math.floor((safe % 1000) / 10);
  const p = (n: number) => String(n).padStart(2, '0');
  return hours > 0 ? `${p(hours)}:${p(mins)}:${p(secs)}.${p(centis)}` : `${p(mins)}:${p(secs)}.${p(centis)}`;
}

export function formatCountdownTime(ms: number): string {
  const totalSecs = Math.max(0, Math.ceil(ms / 1000));
  const h = Math.floor(totalSecs / 3600);
  const m = Math.floor((totalSecs % 3600) / 60);
  const s = totalSecs % 60;
  const p = (n: number) => String(n).padStart(2, '0');
  return h > 0 ? `${p(h)}:${p(m)}:${p(s)}` : `${p(m)}:${p(s)}`;
}

export function formatPomodoroTime(remainingSecs: number): string {
  const safe = Math.max(0, Math.floor(remainingSecs));
  return `${String(Math.floor(safe / 60)).padStart(2, '0')}:${String(safe % 60).padStart(2, '0')}`;
}

export function buildLapExportText(laps: StopwatchLap[]): string {
  const header = 'AeroKit Precision Stopwatch Laps\n';
  const body = [...laps]
    .reverse()
    .map((l) => `Lap ${l.lapNumber}: +${formatStopwatchTime(l.lapDurationMs)}  (Total ${formatStopwatchTime(l.totalElapsedMs)})`)
    .join('\n');
  return header + body;
}

export function weatherCodeToLabel(code: number): string {
  switch (code) {
    case 0: return 'Clear sky';
    case 1: return 'Mainly clear';
    case 2: return 'Partly cloudy';
    case 3: return 'Overcast';
    case 45:
    case 48: return 'Foggy';
    case 51:
    case 53:
    case 55: return 'Drizzle';
    case 56:
    case 57: return 'Freezing drizzle';
    case 61:
    case 63:
    case 65: return 'Rain';
    case 66:
    case 67: return 'Freezing rain';
    case 71:
    case 73:
    case 75:
    case 77: return 'Snow';
    case 80:
    case 81:
    case 82: return 'Rain showers';
    case 85:
    case 86: return 'Snow showers';
    case 95:
    case 96:
    case 99: return 'Thunderstorm';
    default: return 'Variable conditions';
  }
}

export function playChimeTone(repeat = 2): void {
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const now = ctx.currentTime;
    for (let i = 0; i < repeat; i++) {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(i % 2 === 0 ? 880 : 1046.5, now + i * 0.28);
      gain.gain.setValueAtTime(0.001, now + i * 0.28);
      gain.gain.exponentialRampToValueAtTime(0.18, now + i * 0.28 + 0.03);
      gain.gain.exponentialRampToValueAtTime(0.001, now + i * 0.28 + 0.24);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now + i * 0.28);
      osc.stop(now + i * 0.28 + 0.26);
    }
    setTimeout(() => ctx.close().catch(() => {}), repeat * 320 + 200);
  } catch {
    // ignore audio block
  }
}

export interface CalendarMonthSnapshot {
  monthTitle: string;
  rows: Array<Array<number | null>>;
  daysInMonth: number;
  clampedSelectedDay: number;
  selectedDateFormatted: string;
  weekOfYear: number;
  dayOfYear: number;
  isCurrentMonthDisplayed: boolean;
  todayDayOfMonth: number;
}

export function buildCalendarMonth(monthOffset: number, selectedDay: number): CalendarMonthSnapshot {
  const today = new Date();
  const display = new Date(today.getFullYear(), today.getMonth() + monthOffset, 1);
  const monthTitle = display.toLocaleString(undefined, { month: 'long', year: 'numeric' });
  const daysInMonth = new Date(display.getFullYear(), display.getMonth() + 1, 0).getDate();
  const firstDow = display.getDay();
  const cells: Array<number | null> = [...Array(firstDow).fill(null), ...Array.from({ length: daysInMonth }, (_, i) => i + 1)];
  const rows: Array<Array<number | null>> = [];
  for (let i = 0; i < cells.length; i += 7) {
    const chunk = cells.slice(i, i + 7);
    while (chunk.length < 7) chunk.push(null);
    rows.push(chunk);
  }
  const clampedSelectedDay = Math.max(1, Math.min(daysInMonth, selectedDay));
  const selectedDate = new Date(display.getFullYear(), display.getMonth(), clampedSelectedDay);
  const startOfYear = new Date(selectedDate.getFullYear(), 0, 1);
  const dayOfYear = Math.floor((Date.UTC(selectedDate.getFullYear(), selectedDate.getMonth(), selectedDate.getDate()) - Date.UTC(startOfYear.getFullYear(), 0, 1)) / 86_400_000) + 1;
  const weekOfYear = Math.ceil((dayOfYear + startOfYear.getDay()) / 7);
  const isCurrentMonthDisplayed =
    display.getFullYear() === today.getFullYear() && display.getMonth() === today.getMonth();

  return {
    monthTitle,
    rows,
    daysInMonth,
    clampedSelectedDay,
    selectedDateFormatted: selectedDate.toLocaleDateString(undefined, {
      weekday: 'long',
      month: 'long',
      day: 'numeric',
      year: 'numeric',
    }),
    weekOfYear,
    dayOfYear,
    isCurrentMonthDisplayed,
    todayDayOfMonth: today.getDate(),
  };
}
