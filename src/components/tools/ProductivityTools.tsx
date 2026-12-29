import React, { useEffect, useMemo, useState } from 'react';
import {
  ChevronLeft,
  ChevronRight,
  Flag,
  Pause,
  Play,
  Plus,
  RotateCcw,
  Search,
  SlidersHorizontal,
  Star,
  Trash2,
  X,
} from 'lucide-react';
import {
  COUNTDOWN_PRESETS,
  COUNTDOWN_TAGS,
  DEFAULT_WEATHER_CITIES,
  DEFAULT_WORLD_ZONES,
  MAX_TASK_LENGTH,
  buildCalendarMonth,
  buildLapExportText,
  formatCountdownTime,
  formatPomodoroTime,
  formatStopwatchTime,
  playChimeTone,
  weatherCodeToLabel,
} from '../../data/logic/productivity';
import { loadTodos, loadWeatherPrefs, saveTodos, saveWeatherPrefs } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import type { CityCoord, TodoItem, WeatherReport } from '../../data/types';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToolScreenHeader } from '../AeroUI';

export function WorldClockTool() {
  const tool = toolById('clock')!;
  const [now, setNow] = useState(() => new Date());
  const [search, setSearch] = useState('');
  const [showAll, setShowAll] = useState(false);

  useEffect(() => {
    const id = window.setInterval(() => setNow(new Date()), 1000);
    return () => window.clearInterval(id);
  }, []);

  const allTimeZones = useMemo(() => {
    try {
      const supported = (Intl as unknown as { supportedValuesOf?: (k: string) => string[] }).supportedValuesOf?.('timeZone');
      if (supported?.length) {
        return supported.map((tz) => ({
          city: tz.split('/').pop()?.replace(/_/g, ' ') ?? tz,
          timeZoneId: tz,
          country: tz.split('/')[0]?.replace(/_/g, ' ') ?? '',
        }));
      }
    } catch {
      // ignore
    }
    return DEFAULT_WORLD_ZONES;
  }, []);

  const zones = useMemo(() => {
    const list = search.trim() || showAll ? allTimeZones : DEFAULT_WORLD_ZONES;
    if (!search.trim()) return list.slice(0, showAll ? 120 : 20);
    const q = search.trim().toLowerCase();
    return list
      .filter(
        (z) =>
          z.city.toLowerCase().includes(q) ||
          z.timeZoneId.toLowerCase().includes(q) ||
          z.country.toLowerCase().includes(q),
      )
      .slice(0, 60);
  }, [allTimeZones, search, showAll]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="text-center">
        <div className="font-mono text-[11px] uppercase tracking-[0.12em] text-aero-muted">Local Time</div>
        <div className="mt-1 font-mono text-5xl font-bold tabular-nums tracking-tight text-aero-ink">
          {now.toLocaleTimeString(undefined, { hour12: false })}
        </div>
        <div className="mt-1 text-sm text-aero-muted">
          {now.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })}
        </div>
      </AeroCard>

      <div className="flex flex-wrap items-center gap-2">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-aero-muted" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search any city or IANA timezone…"
            className="w-full rounded-xl border border-aero-divider bg-aero-surface py-2.5 pl-9 pr-3 text-sm text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
          />
        </div>
        <AeroChip label={showAll ? 'Curated' : 'Browse All'} selected={showAll} onClick={() => setShowAll(!showAll)} />
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {zones.map((z) => {
          const time = now.toLocaleTimeString(undefined, {
            timeZone: z.timeZoneId,
            hour: '2-digit',
            minute: '2-digit',
            hour12: false,
          });
          const date = now.toLocaleDateString(undefined, {
            timeZone: z.timeZoneId,
            weekday: 'short',
            month: 'short',
            day: 'numeric',
          });
          return (
            <AeroCard key={z.timeZoneId} className="flex items-center justify-between gap-3">
              <div className="min-w-0">
                <div className="truncate text-sm font-semibold text-aero-ink">{z.city}</div>
                <div className="truncate font-mono text-[11px] text-aero-muted">{date} · {z.timeZoneId}</div>
              </div>
              <div className="shrink-0 font-mono text-2xl font-bold tabular-nums text-aero-ink">{time}</div>
            </AeroCard>
          );
        })}
      </div>
    </div>
  );
}

export function WeatherTool() {
  const tool = toolById('weather')!;
  const [prefs, setPrefs] = useState(() => loadWeatherPrefs());
  const [activeCity, setActiveCity] = useState<CityCoord>(
    () => loadWeatherPrefs().lastCity ?? DEFAULT_WEATHER_CITIES[0],
  );
  const [report, setReport] = useState<WeatherReport | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [results, setResults] = useState<CityCoord[]>([]);

  const fmtTemp = (c: number) =>
    prefs.unit === 'imperial' ? `${((c * 9) / 5 + 32).toFixed(1)}°F` : `${c.toFixed(1)}°C`;
  const fmtWind = (kmh: number) =>
    prefs.unit === 'imperial' ? `${(kmh * 0.621371).toFixed(1)} mph` : `${kmh.toFixed(1)} km/h`;

  const loadWeather = async (city: CityCoord) => {
    setLoading(true);
    setError(null);
    setActiveCity(city);
    const nextPrefs = { ...prefs, lastCity: city };
    setPrefs(nextPrefs);
    saveWeatherPrefs(nextPrefs);
    try {
      const url =
        `https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}` +
        `&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code,is_day` +
        `&hourly=temperature_2m,weather_code,precipitation_probability` +
        `&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max` +
        `&timezone=auto&forecast_days=7`;
      const res = await fetch(url);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const d = await res.json();
      const cur = d.current;
      const daily = (d.daily?.time ?? []).slice(0, 7).map((iso: string, i: number) => ({
        dateIso: iso,
        dayLabel: i === 0 ? 'Today' : new Date(iso + 'T12:00:00').toLocaleDateString(undefined, { weekday: 'short' }),
        weatherCode: d.daily.weather_code?.[i] ?? -1,
        highC: d.daily.temperature_2m_max?.[i] ?? 0,
        lowC: d.daily.temperature_2m_min?.[i] ?? 0,
        precipProb: d.daily.precipitation_probability_max?.[i] ?? null,
      }));
      const hourlyTimes: string[] = d.hourly?.time ?? [];
      const curHour = String(cur.time ?? '').slice(0, 13);
      const startIdx = Math.max(0, hourlyTimes.findIndex((t) => t.startsWith(curHour)));
      const hourly = hourlyTimes.slice(startIdx, startIdx + 12).map((t, i) => ({
        timeLabel: i === 0 ? 'Now' : t.slice(11, 16),
        tempC: d.hourly.temperature_2m?.[startIdx + i] ?? 0,
        weatherCode: d.hourly.weather_code?.[startIdx + i] ?? -1,
        precipProb: d.hourly.precipitation_probability?.[startIdx + i] ?? null,
      }));
      setReport({
        city: city.name,
        tempC: cur.temperature_2m,
        feelsLikeC: cur.apparent_temperature ?? null,
        humidity: cur.relative_humidity_2m,
        windKmh: cur.wind_speed_10m,
        weatherCode: cur.weather_code,
        condition: weatherCodeToLabel(cur.weather_code),
        isDay: cur.is_day !== 0,
        timezoneId: d.timezone ?? 'UTC',
        utcOffsetSeconds: d.utc_offset_seconds ?? 0,
        todayHighC: daily[0]?.highC ?? null,
        todayLowC: daily[0]?.lowC ?? null,
        sunrise: d.daily?.sunrise?.[0]?.slice(11, 16) ?? null,
        sunset: d.daily?.sunset?.[0]?.slice(11, 16) ?? null,
        hourly,
        daily,
        fetchedAtMillis: Date.now(),
      });
    } catch {
      setError('Unable to fetch live weather from Open-Meteo.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadWeather(activeCity);
  }, []);

  const searchCity = async (q: string) => {
    setSearch(q);
    if (q.trim().length < 2) {
      setResults([]);
      return;
    }
    try {
      const res = await fetch(
        `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(q.trim())}&count=6&language=en&format=json`,
      );
      const data = await res.json();
      setResults(
        (data.results ?? []).map((r: Record<string, unknown>) => ({
          name: String(r.name),
          lat: Number(r.latitude),
          lon: Number(r.longitude),
          region: String(r.admin1 ?? ''),
          country: String(r.country ?? ''),
          timezoneId: String(r.timezone ?? ''),
        })),
      );
    } catch {
      setResults([]);
    }
  };

  const toggleFavCity = (city: CityCoord) => {
    const key = (c: CityCoord) => `${c.name.toLowerCase()}_${c.lat.toFixed(2)}`;
    const exists = prefs.favorites.some((f) => key(f) === key(city));
    const nextFavs = exists
      ? prefs.favorites.filter((f) => key(f) !== key(city))
      : [city, ...prefs.favorites];
    const next = { ...prefs, favorites: nextFavs };
    setPrefs(next);
    saveWeatherPrefs(next);
  };

  const isFav = prefs.favorites.some((f) => f.name === activeCity.name);

  return (
    <div className="space-y-5">
      <ToolScreenHeader
        tool={tool}
        extra={
          <div className="flex gap-1">
            <AeroChip
              label="°C"
              selected={prefs.unit === 'metric'}
              onClick={() => {
                const next = { ...prefs, unit: 'metric' as const };
                setPrefs(next);
                saveWeatherPrefs(next);
              }}
            />
            <AeroChip
              label="°F"
              selected={prefs.unit === 'imperial'}
              onClick={() => {
                const next = { ...prefs, unit: 'imperial' as const };
                setPrefs(next);
                saveWeatherPrefs(next);
              }}
            />
          </div>
        }
      />

      <div className="relative">
        <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-aero-muted" />
        <input
          type="text"
          value={search}
          onChange={(e) => searchCity(e.target.value)}
          placeholder="Search any city worldwide…"
          className="w-full rounded-xl border border-aero-divider bg-aero-surface py-2.5 pl-10 pr-4 text-sm text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
        />
        {results.length > 0 && (
          <div className="absolute left-0 right-0 top-full z-20 mt-1 divide-y divide-aero-divider overflow-hidden rounded-xl border border-aero-divider bg-aero-surface">
            {results.map((c, i) => (
              <button
                key={`${c.name}-${i}`}
                type="button"
                onClick={() => {
                  setResults([]);
                  setSearch('');
                  loadWeather(c);
                }}
                className="flex w-full items-center justify-between px-4 py-2.5 text-left text-sm hover:bg-aero-surface-2"
              >
                <span className="font-medium text-aero-ink">{c.name}</span>
                <span className="text-xs text-aero-muted">{[c.region, c.country].filter(Boolean).join(', ')}</span>
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="flex gap-2 overflow-x-auto pb-1">
        {[...prefs.favorites, ...DEFAULT_WEATHER_CITIES.filter((c) => !prefs.favorites.some((f) => f.name === c.name))].map((c) => (
          <AeroChip key={c.name} label={c.name} selected={activeCity.name === c.name} onClick={() => loadWeather(c)} />
        ))}
      </div>

      {error && <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 p-3 text-xs text-aero-accent">{error}</div>}

      {report && (
        <div className="space-y-4">
          <AeroCard className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold text-aero-ink">{report.city}</h2>
                <button
                  type="button"
                  onClick={() => toggleFavCity(activeCity)}
                  className={isFav ? 'text-aero-accent' : 'text-aero-muted'}
                >
                  <Star className="h-4 w-4" fill={isFav ? 'currentColor' : 'none'} />
                </button>
              </div>
              <div className="mt-1 font-mono text-5xl font-bold tabular-nums text-aero-ink">
                {fmtTemp(report.tempC)}
              </div>
              <div className="mt-1 text-sm text-aero-muted">
                {report.condition}
                {report.todayHighC != null && report.todayLowC != null && (
                  <> · H {fmtTemp(report.todayHighC)} / L {fmtTemp(report.todayLowC)}</>
                )}
              </div>
            </div>
            <div className="grid grid-cols-2 gap-x-6 gap-y-2 text-sm">
              <div>
                <div className="font-mono text-[10px] uppercase text-aero-muted">Humidity</div>
                <div className="font-mono font-semibold tabular-nums text-aero-ink">{report.humidity}%</div>
              </div>
              <div>
                <div className="font-mono text-[10px] uppercase text-aero-muted">Wind</div>
                <div className="font-mono font-semibold tabular-nums text-aero-ink">{fmtWind(report.windKmh)}</div>
              </div>
              <div>
                <div className="font-mono text-[10px] uppercase text-aero-muted">Sunrise</div>
                <div className="font-mono font-semibold tabular-nums text-aero-ink">{report.sunrise ?? '—'}</div>
              </div>
              <div>
                <div className="font-mono text-[10px] uppercase text-aero-muted">Sunset</div>
                <div className="font-mono font-semibold tabular-nums text-aero-ink">{report.sunset ?? '—'}</div>
              </div>
            </div>
          </AeroCard>

          <AeroCard className="space-y-3">
            <div className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">Next 12 Hours</div>
            <div className="flex gap-3 overflow-x-auto pb-1">
              {report.hourly.map((h) => (
                <div key={h.timeLabel} className="flex min-w-[74px] flex-col items-center rounded-xl border border-aero-divider bg-aero-bg px-2.5 py-2">
                  <span className="font-mono text-[11px] text-aero-muted">{h.timeLabel}</span>
                  <span className="mt-1 font-mono text-sm font-semibold tabular-nums text-aero-ink">{fmtTemp(h.tempC)}</span>
                  {h.precipProb != null && (
                    <span className="font-mono text-[10px] tabular-nums text-aero-muted">{h.precipProb}%</span>
                  )}
                </div>
              ))}
            </div>
          </AeroCard>

          <AeroCard className="divide-y divide-aero-divider p-0">
            {report.daily.map((d) => (
              <div key={d.dateIso} className="flex items-center justify-between gap-4 px-4 py-3 text-sm">
                <span className="w-14 font-semibold text-aero-ink">{d.dayLabel}</span>
                <span className="flex-1 text-aero-muted">{weatherCodeToLabel(d.weatherCode)}</span>
                <span className="font-mono text-xs tabular-nums text-aero-ink">
                  {fmtTemp(d.lowC)} — {fmtTemp(d.highC)}
                </span>
              </div>
            ))}
          </AeroCard>
        </div>
      )}
      {loading && !report && <AeroCard className="py-10 text-center text-sm text-aero-muted">Loading live forecast…</AeroCard>}
    </div>
  );
}

export function StopwatchTool() {
  const tool = toolById('stopwatch')!;
  const { stopwatch } = useAero();

  const bestLap =
    stopwatch.laps.length > 1
      ? Math.min(...stopwatch.laps.map((l) => l.lapDurationMs))
      : null;
  const worstLap =
    stopwatch.laps.length > 1
      ? Math.max(...stopwatch.laps.map((l) => l.lapDurationMs))
      : null;

  return (
    <div className="flex h-full min-h-0 w-full flex-1 flex-col overflow-hidden">
      <div className="shrink-0 [&>div]:mb-3 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:mb-2 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:pb-2">
        <ToolScreenHeader tool={tool} />
      </div>

      <div className="flex min-h-0 flex-1 flex-col gap-3 [@media(orientation:landscape)_and_(max-height:560px)]:flex-row">
        <AeroCard className="flex min-h-0 flex-1 flex-col items-center justify-between gap-5 p-5 sm:p-8">
          <div className="font-mono text-[10px] uppercase tracking-[0.14em] text-aero-muted">
            {stopwatch.isRunning ? '● Running' : stopwatch.elapsedMs > 0 ? 'Paused' : 'Ready'}
          </div>
          <div
            className="font-mono font-bold tabular-nums tracking-tight text-aero-ink"
            style={{ fontSize: 'clamp(2.35rem, min(12vw, 13dvh), 4.75rem)' }}
          >
            {formatStopwatchTime(stopwatch.elapsedMs)}
          </div>
          <div className="grid w-full max-w-md grid-cols-3 gap-2.5">
            {!stopwatch.isRunning ? (
              <AeroButton variant="accent" size="lg" onClick={stopwatch.start} className="min-h-[52px]">
                <Play className="h-4 w-4" /> {stopwatch.elapsedMs > 0 ? 'Resume' : 'Start'}
              </AeroButton>
            ) : (
              <AeroButton variant="primary" size="lg" onClick={stopwatch.pause} className="min-h-[52px]">
                <Pause className="h-4 w-4" /> Pause
              </AeroButton>
            )}
            <AeroButton
              variant="secondary"
              size="lg"
              onClick={stopwatch.lap}
              disabled={stopwatch.elapsedMs <= 0}
              className="min-h-[52px]"
            >
              <Flag className="h-4 w-4" /> Lap
            </AeroButton>
            <AeroButton
              variant="ghost"
              size="lg"
              onClick={stopwatch.reset}
              disabled={stopwatch.elapsedMs <= 0 && stopwatch.laps.length === 0}
              className="min-h-[52px]"
            >
              <RotateCcw className="h-4 w-4" /> Reset
            </AeroButton>
          </div>
        </AeroCard>

        {stopwatch.laps.length > 0 && (
          <AeroCard className="flex max-h-[38dvh] min-h-0 flex-col overflow-hidden sm:max-h-[42dvh] [@media(orientation:landscape)_and_(max-height:560px)]:max-h-none [@media(orientation:landscape)_and_(max-height:560px)]:w-[44%]">
            <div className="mb-2.5 flex shrink-0 items-center justify-between border-b border-aero-divider pb-2">
              <span className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
                Lap Splits ({stopwatch.laps.length})
              </span>
              <CopyButton text={buildLapExportText(stopwatch.laps)} label="Copy Laps" />
            </div>
            <div className="min-h-0 flex-1 divide-y divide-aero-divider overflow-y-auto font-mono text-sm tabular-nums">
              {stopwatch.laps.map((l) => {
                const isBest = bestLap !== null && l.lapDurationMs === bestLap;
                const isWorst = worstLap !== null && l.lapDurationMs === worstLap;
                return (
                  <div key={l.lapNumber} className="flex items-center justify-between py-2.5">
                    <span className="text-aero-muted">
                      Lap {l.lapNumber}
                      {isBest && <span className="ml-2 text-[10px] text-aero-ok">BEST</span>}
                      {isWorst && <span className="ml-2 text-[10px] text-aero-accent">SLOWEST</span>}
                    </span>
                    <div className="flex gap-4">
                      <span className="font-semibold text-aero-ink">+{formatStopwatchTime(l.lapDurationMs)}</span>
                      <span className="text-aero-muted">{formatStopwatchTime(l.totalElapsedMs)}</span>
                    </div>
                  </div>
                );
              })}
            </div>
          </AeroCard>
        )}
      </div>
    </div>
  );
}

export function CountdownTimerTool() {
  const tool = toolById('countdown_timer')!;
  const { countdown } = useAero();
  const [hours, setHours] = useState(0);
  const [mins, setMins] = useState(5);
  const [secs, setSecs] = useState(0);
  const [settingsOpen, setSettingsOpen] = useState(false);

  const progress =
    countdown.configuredMs > 0
      ? Math.max(0, Math.min(1, countdown.remainingMs / countdown.configuredMs))
      : 0;
  const r = 84;
  const circ = 2 * Math.PI * r;

  const configPanel = (
    <div className="space-y-4">
      <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Presets</div>
      <div className="flex flex-wrap gap-2">
        {COUNTDOWN_PRESETS.map((p) => (
          <AeroChip
            key={p.label}
            label={p.label}
            selected={countdown.configuredMs === p.ms && !countdown.isRunning}
            onClick={() => {
              countdown.setDuration(p.ms);
              setSettingsOpen(false);
            }}
          />
        ))}
      </div>

      <div className="grid grid-cols-3 gap-2 pt-2">
        {(
          [
            { label: 'Hours', val: hours, max: 23, setter: setHours },
            { label: 'Mins', val: mins, max: 59, setter: setMins },
            { label: 'Secs', val: secs, max: 59, setter: setSecs },
          ] as const
        ).map(({ label, val, max, setter }) => (
          <label key={label} className="block space-y-1">
            <span className="font-mono text-[10px] uppercase text-aero-muted">{label}</span>
            <input
              type="number"
              min={0}
              max={max}
              value={val}
              onChange={(e) => setter(Math.max(0, Math.min(max, Number(e.target.value) || 0)))}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-2.5 py-2 text-center font-mono text-sm tabular-nums text-aero-ink"
            />
          </label>
        ))}
      </div>
      <AeroButton
        variant="secondary"
        size="sm"
        className="w-full"
        onClick={() => {
          countdown.setDuration(Math.max(1000, (hours * 3600 + mins * 60 + secs) * 1000));
          setSettingsOpen(false);
        }}
      >
        Apply Custom Time
      </AeroButton>

      <div className="space-y-1.5 border-t border-aero-divider pt-3">
        <span className="font-mono text-[10px] uppercase text-aero-muted">Label</span>
        <div className="flex flex-wrap gap-1.5">
          {COUNTDOWN_TAGS.map((t) => (
            <AeroChip key={t} label={t} selected={countdown.tag === t} onClick={() => countdown.setTag(t)} />
          ))}
        </div>
      </div>
    </div>
  );

  return (
    <div className="flex h-full min-h-0 w-full flex-1 flex-col overflow-hidden">
      <div className="shrink-0 [&>div]:mb-3 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:mb-2 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:pb-2">
        <ToolScreenHeader
          tool={tool}
          extra={
            <button
              type="button"
              onClick={() => setSettingsOpen(true)}
              aria-label="Timer presets and custom time"
              className="flex h-10 w-10 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface text-aero-muted transition-colors hover:border-aero-accent/50 hover:text-aero-ink lg:hidden"
            >
              <SlidersHorizontal className="h-4 w-4" strokeWidth={1.8} />
            </button>
          }
        />
      </div>

      <div className="flex min-h-0 flex-1 flex-col gap-3 lg:grid lg:grid-cols-[1fr_340px] lg:gap-5">
        <AeroCard className="flex min-h-0 flex-1 flex-col items-center justify-between gap-4 p-5 sm:p-8 [@media(orientation:landscape)_and_(max-height:560px)]:flex-row [@media(orientation:landscape)_and_(max-height:560px)]:justify-around">
          <div className="flex flex-wrap justify-center gap-1.5 lg:hidden [@media(orientation:landscape)_and_(max-height:560px)]:hidden">
            {COUNTDOWN_PRESETS.slice(0, 4).map((p) => (
              <AeroChip
                key={p.label}
                label={p.label}
                selected={countdown.configuredMs === p.ms && !countdown.isRunning}
                onClick={() => countdown.setDuration(p.ms)}
              />
            ))}
          </div>

          <div
            className="relative flex items-center justify-center"
            style={{
              width: 'clamp(176px, min(62vw, 44dvh), 280px)',
              height: 'clamp(176px, min(62vw, 44dvh), 280px)',
            }}
          >
            <svg className="h-full w-full -rotate-90" viewBox="0 0 200 200">
              <circle cx="100" cy="100" r={r} fill="none" stroke="var(--aero-surface-2)" strokeWidth="8" />
              <circle
                cx="100"
                cy="100"
                r={r}
                fill="none"
                stroke="var(--aero-accent)"
                strokeWidth="8"
                strokeLinecap="round"
                strokeDasharray={circ}
                strokeDashoffset={circ * (1 - progress)}
                className="transition-all duration-150"
              />
            </svg>
            <div className="absolute text-center">
              <div
                className="font-mono font-bold tabular-nums text-aero-ink"
                style={{ fontSize: 'clamp(1.75rem, min(9vw, 8dvh), 2.75rem)' }}
              >
                {formatCountdownTime(countdown.remainingMs)}
              </div>
              <div className="mt-1 font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">
                {countdown.finished ? 'Finished' : countdown.tag}
              </div>
            </div>
          </div>

          <div className="flex w-full max-w-sm flex-wrap justify-center gap-3 [@media(orientation:landscape)_and_(max-height:560px)]:max-w-[240px] [@media(orientation:landscape)_and_(max-height:560px)]:flex-col">
            {countdown.finished ? (
              <AeroButton variant="accent" size="lg" onClick={countdown.dismissFinished} className="min-h-[52px] flex-1">
                Dismiss
              </AeroButton>
            ) : !countdown.isRunning ? (
              <AeroButton variant="accent" size="lg" onClick={countdown.start} className="min-h-[52px] flex-1">
                <Play className="h-4 w-4" /> Start
              </AeroButton>
            ) : (
              <AeroButton variant="primary" size="lg" onClick={countdown.pause} className="min-h-[52px] flex-1">
                <Pause className="h-4 w-4" /> Pause
              </AeroButton>
            )}
            <AeroButton variant="secondary" size="lg" onClick={countdown.reset} className="min-h-[52px]">
              <RotateCcw className="h-4 w-4" /> Reset
            </AeroButton>
          </div>
        </AeroCard>

        <AeroCard className="hidden overflow-y-auto lg:block">{configPanel}</AeroCard>
      </div>

      {settingsOpen && (
        <div
          className="fixed inset-0 z-50 flex items-end justify-center bg-black/50 p-0 sm:items-center sm:p-4 lg:hidden"
          onClick={() => setSettingsOpen(false)}
        >
          <div
            className="aero-safe-bottom max-h-[82dvh] w-full max-w-md overflow-y-auto rounded-t-2xl border border-aero-divider bg-aero-surface p-5 sm:rounded-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mb-4 flex items-center justify-between border-b border-aero-divider pb-2.5">
              <span className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
                Timer Options
              </span>
              <button
                type="button"
                onClick={() => setSettingsOpen(false)}
                aria-label="Close timer options"
                className="flex h-8 w-8 items-center justify-center rounded-lg border border-aero-divider text-aero-muted hover:text-aero-ink"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            {configPanel}
          </div>
        </div>
      )}
    </div>
  );
}

export function PomodoroTimerTool() {
  const tool = toolById('pomodoro_timer')!;
  const { pomodoro } = useAero();
  const totalSec = pomodoro.phase === 'focus' ? 25 * 60 : pomodoro.phase === 'short' ? 5 * 60 : 15 * 60;
  const progress = totalSec > 0 ? Math.max(0, Math.min(1, pomodoro.remainingSec / totalSec)) : 0;
  const r = 84;
  const circ = 2 * Math.PI * r;

  return (
    <div className="flex h-full min-h-0 w-full flex-1 flex-col overflow-hidden">
      <div className="shrink-0 [&>div]:mb-3 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:mb-2 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:pb-2">
        <ToolScreenHeader tool={tool} />
      </div>

      <AeroCard className="flex min-h-0 flex-1 flex-col items-center justify-between gap-4 p-5 sm:p-8">
        <div className="flex flex-wrap justify-center gap-2">
          <AeroChip label="Focus (25m)" selected={pomodoro.phase === 'focus'} onClick={() => pomodoro.switchPhase('focus')} />
          <AeroChip label="Short Break (5m)" selected={pomodoro.phase === 'short'} onClick={() => pomodoro.switchPhase('short')} />
          <AeroChip label="Long Break (15m)" selected={pomodoro.phase === 'long'} onClick={() => pomodoro.switchPhase('long')} />
        </div>

        <div
          className="relative flex items-center justify-center"
          style={{
            width: 'clamp(180px, min(62vw, 44dvh), 290px)',
            height: 'clamp(180px, min(62vw, 44dvh), 290px)',
          }}
        >
          <svg className="h-full w-full -rotate-90" viewBox="0 0 200 200">
            <circle cx="100" cy="100" r={r} fill="none" stroke="var(--aero-surface-2)" strokeWidth="8" />
            <circle
              cx="100"
              cy="100"
              r={r}
              fill="none"
              stroke={pomodoro.phase === 'focus' ? 'var(--aero-accent)' : 'var(--aero-ok)'}
              strokeWidth="8"
              strokeLinecap="round"
              strokeDasharray={circ}
              strokeDashoffset={circ * (1 - progress)}
              className="transition-all duration-200"
            />
          </svg>
          <div className="absolute text-center">
            <div
              className="font-mono font-bold tabular-nums text-aero-ink"
              style={{ fontSize: 'clamp(2.1rem, min(11vw, 9.5dvh), 3.75rem)' }}
            >
              {formatPomodoroTime(pomodoro.remainingSec)}
            </div>
            <div className="mt-1 font-mono text-[10px] uppercase tracking-[0.1em] text-aero-muted">
              Sessions: {pomodoro.sessions}
            </div>
          </div>
        </div>

        <div className="flex w-full max-w-sm justify-center gap-3">
          <AeroButton variant="accent" size="lg" onClick={pomodoro.toggle} className="min-h-[52px] flex-1">
            {pomodoro.isRunning ? (
              <>
                <Pause className="h-4 w-4" /> Pause
              </>
            ) : (
              <>
                <Play className="h-4 w-4" /> Start
              </>
            )}
          </AeroButton>
          <AeroButton variant="secondary" size="lg" onClick={pomodoro.reset} className="min-h-[52px]">
            <RotateCcw className="h-4 w-4" /> Reset
          </AeroButton>
        </div>
      </AeroCard>
    </div>
  );
}

export function CalendarTool() {
  const tool = toolById('calendar')!;
  const [offset, setOffset] = useState(0);
  const [selectedDay, setSelectedDay] = useState(() => new Date().getDate());
  const snap = useMemo(() => buildCalendarMonth(offset, selectedDay), [offset, selectedDay]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <div className="grid gap-4 lg:grid-cols-[1fr_280px]">
        <AeroCard className="space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-bold text-aero-ink">{snap.monthTitle}</h2>
            <div className="flex gap-1.5">
              <AeroButton variant="secondary" size="sm" onClick={() => setOffset(offset - 1)}>
                <ChevronLeft className="h-4 w-4" />
              </AeroButton>
              <AeroButton
                variant="secondary"
                size="sm"
                onClick={() => {
                  setOffset(0);
                  setSelectedDay(new Date().getDate());
                }}
              >
                Today
              </AeroButton>
              <AeroButton variant="secondary" size="sm" onClick={() => setOffset(offset + 1)}>
                <ChevronRight className="h-4 w-4" />
              </AeroButton>
            </div>
          </div>

          <div className="grid grid-cols-7 gap-1 text-center font-mono text-[11px] uppercase text-aero-muted">
            {['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map((d) => (
              <div key={d} className="py-1">{d}</div>
            ))}
          </div>
          <div className="grid grid-cols-7 gap-1">
            {snap.rows.flat().map((day, idx) => {
              if (!day) return <div key={`empty-${idx}`} />;
              const isToday = snap.isCurrentMonthDisplayed && day === snap.todayDayOfMonth;
              const isSelected = day === snap.clampedSelectedDay;
              return (
                <button
                  key={day}
                  type="button"
                  onClick={() => setSelectedDay(day)}
                  className={`flex h-11 items-center justify-center rounded-xl border font-mono text-sm tabular-nums transition-colors ${
                    isSelected
                      ? 'border-aero-accent bg-aero-accent font-bold text-white'
                      : isToday
                        ? 'border-aero-accent/50 bg-aero-accent/10 font-semibold text-aero-accent'
                        : 'border-transparent hover:bg-aero-surface-2 text-aero-ink'
                  }`}
                >
                  {day}
                </button>
              );
            })}
          </div>
        </AeroCard>

        <AeroCard className="space-y-4">
          <div>
            <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Selected Date</div>
            <div className="mt-1 text-base font-semibold text-aero-ink">{snap.selectedDateFormatted}</div>
          </div>
          <div className="grid grid-cols-2 gap-3 border-t border-aero-divider pt-4">
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Week of Year</div>
              <div className="font-mono text-2xl font-bold tabular-nums text-aero-ink">{snap.weekOfYear}</div>
            </div>
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Day of Year</div>
              <div className="font-mono text-2xl font-bold tabular-nums text-aero-ink">{snap.dayOfYear}</div>
            </div>
          </div>
        </AeroCard>
      </div>
    </div>
  );
}

export function DailyTasksTool() {
  const tool = toolById('daily_tasks')!;
  const { showToast } = useAero();
  const [todos, setTodos] = useState<TodoItem[]>(() => loadTodos());
  const [draft, setDraft] = useState('');
  const [filter, setFilter] = useState<'all' | 'active' | 'done'>('all');

  const persist = (next: TodoItem[]) => {
    setTodos(next);
    saveTodos(next);
  };

  const add = () => {
    const t = draft.trim();
    if (!t) return;
    if (t.length > MAX_TASK_LENGTH) {
      showToast(`Task must be ${MAX_TASK_LENGTH} characters or fewer`, 'error');
      return;
    }
    persist([{ id: crypto.randomUUID(), text: t, isDone: false }, ...todos]);
    setDraft('');
  };

  const filtered = todos.filter((t) =>
    filter === 'active' ? !t.isDone : filter === 'done' ? t.isDone : true,
  );
  const doneCount = todos.filter((t) => t.isDone).length;

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="flex gap-2">
        <input
          type="text"
          value={draft}
          maxLength={MAX_TASK_LENGTH}
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && add()}
          placeholder="Add a daily task…"
          className="flex-1 rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 text-sm text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
        />
        <AeroButton variant="accent" onClick={add} disabled={!draft.trim()}>
          <Plus className="h-4 w-4" /> Add
        </AeroButton>
      </AeroCard>

      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex gap-2">
          <AeroChip label={`All (${todos.length})`} selected={filter === 'all'} onClick={() => setFilter('all')} />
          <AeroChip label={`Active (${todos.length - doneCount})`} selected={filter === 'active'} onClick={() => setFilter('active')} />
          <AeroChip label={`Done (${doneCount})`} selected={filter === 'done'} onClick={() => setFilter('done')} />
        </div>
        {doneCount > 0 && (
          <AeroButton variant="ghost" size="sm" onClick={() => persist(todos.filter((t) => !t.isDone))}>
            Clear Completed
          </AeroButton>
        )}
      </div>

      <AeroCard className="divide-y divide-aero-divider p-0">
        {filtered.length === 0 ? (
          <p className="py-10 text-center text-sm text-aero-muted">No tasks in this view.</p>
        ) : (
          filtered.map((t) => (
            <div key={t.id} className="flex items-center justify-between gap-3 px-4 py-3">
              <label className="flex min-w-0 flex-1 cursor-pointer items-center gap-3">
                <input
                  type="checkbox"
                  checked={t.isDone}
                  onChange={() =>
                    persist(todos.map((item) => (item.id === t.id ? { ...item, isDone: !item.isDone } : item)))
                  }
                  className="h-4.5 w-4.5 accent-[var(--aero-accent)]"
                />
                <span className={`truncate text-sm ${t.isDone ? 'text-aero-muted line-through' : 'text-aero-ink'}`}>
                  {t.text}
                </span>
              </label>
              <button
                type="button"
                onClick={() => persist(todos.filter((item) => item.id !== t.id))}
                className="flex h-8 w-8 items-center justify-center rounded-lg text-aero-muted hover:text-aero-accent"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            </div>
          ))
        )}
      </AeroCard>
    </div>
  );
}
