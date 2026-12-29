import React, { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  BatteryCharging,
  CheckCircle2,
  Cpu,
  HardDrive,
  RefreshCw,
  Trash2,
  XCircle,
} from 'lucide-react';
import {
  STORAGE_KEYS,
  formatBytes,
  formatMinimalTimestamp,
  getLocalStorageBreakdown,
  loadCacheHistory,
  loadNotes,
  loadTodos,
  saveCacheHistory,
} from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import type { CacheCleanHistoryItem } from '../../data/types';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroSectionHeader, CopyButton, ToolScreenHeader } from '../AeroUI';

interface BatteryManager {
  level: number;
  charging: boolean;
  chargingTime: number;
  dischargingTime: number;
  addEventListener: (name: string, fn: () => void) => void;
  removeEventListener: (name: string, fn: () => void) => void;
}

function formatSeconds(sec: number): string {
  if (!Number.isFinite(sec) || sec <= 0) return '—';
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  return h > 0 ? `${h}h ${m}m` : `${m}m`;
}

// ---------------------------------------------------------------------------
// Device Info
// ---------------------------------------------------------------------------
export function DeviceInfoTool() {
  const tool = toolById('device_info');
  const [info, setInfo] = useState(() => collectDeviceInfo());

  function collectDeviceInfo() {
    const nav = navigator as Navigator & { deviceMemory?: number; connection?: { effectiveType?: string; downlink?: number } };
    return [
      { label: 'Platform', value: navigator.platform || 'Unknown' },
      { label: 'CPU Cores', value: nav.hardwareConcurrency ? `${nav.hardwareConcurrency} logical cores` : 'Unavailable' },
      { label: 'Memory (Approx)', value: nav.deviceMemory ? `${nav.deviceMemory} GB` : 'Unavailable in browser' },
      { label: 'Screen Resolution', value: `${window.screen.width} × ${window.screen.height} px` },
      { label: 'Viewport Size', value: `${window.innerWidth} × ${window.innerHeight} px` },
      { label: 'Pixel Ratio (DPR)', value: `${window.devicePixelRatio}x` },
      { label: 'Color Depth', value: `${window.screen.colorDepth}-bit` },
      { label: 'Touch Points', value: String(navigator.maxTouchPoints ?? 0) },
      { label: 'Languages', value: navigator.languages?.join(', ') || navigator.language },
      { label: 'Timezone', value: Intl.DateTimeFormat().resolvedOptions().timeZone },
      { label: 'Network Status', value: navigator.onLine ? 'Online' : 'Offline' },
      { label: 'Connection Type', value: nav.connection?.effectiveType ? nav.connection.effectiveType.toUpperCase() : 'Unavailable' },
      { label: 'User Agent', value: navigator.userAgent },
    ];
  }

  const reportText = info.map((r) => `${r.label}: ${r.value}`).join('\n');

  return (
    <div className="space-y-4">
      <ToolScreenHeader
        tool={tool}
        extra={
          <div className="flex gap-2">
            <AeroButton variant="ghost" size="sm" onClick={() => setInfo(collectDeviceInfo())}>
              <RefreshCw className="h-3.5 w-3.5" />
            </AeroButton>
            <CopyButton text={reportText} label="Copy" />
          </div>
        }
      />

      <AeroCard className="divide-y divide-aero-divider p-0">
        {info.map((row) => (
          <div key={row.label} className="flex flex-col gap-1 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
            <span className="font-mono text-xs uppercase tracking-wider text-aero-muted">{row.label}</span>
            <span className="max-w-md break-all font-mono text-xs font-medium text-aero-ink sm:text-right">
              {row.value}
            </span>
          </div>
        ))}
      </AeroCard>

      <div className="flex items-start gap-2 rounded-xl border border-aero-divider bg-aero-surface p-3 text-xs text-aero-muted">
        <Cpu className="mt-0.5 h-4 w-4 shrink-0 text-aero-muted" />
        <p>Only hardware properties exposed by your browser are displayed. Mobile-only fields such as serial numbers or thermal zones are restricted on the web.</p>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Battery Monitor
// ---------------------------------------------------------------------------
export function BatteryMonitorTool() {
  const tool = toolById('battery_monitor');
  const [supported, setSupported] = useState<boolean | null>(null);
  const [data, setData] = useState<{
    level: number;
    charging: boolean;
    chargingTime: number;
    dischargingTime: number;
  } | null>(null);

  useEffect(() => {
    const getBattery = (navigator as Navigator & { getBattery?: () => Promise<BatteryManager> }).getBattery;
    if (!getBattery) {
      setSupported(false);
      return;
    }
    let mgr: BatteryManager | null = null;
    const sync = () => {
      if (!mgr) return;
      setData({
        level: Math.round(mgr.level * 100),
        charging: mgr.charging,
        chargingTime: mgr.chargingTime,
        dischargingTime: mgr.dischargingTime,
      });
    };
    getBattery
      .call(navigator)
      .then((b) => {
        mgr = b;
        setSupported(true);
        sync();
        b.addEventListener('levelchange', sync);
        b.addEventListener('chargingchange', sync);
        b.addEventListener('chargingtimechange', sync);
        b.addEventListener('dischargingtimechange', sync);
      })
      .catch(() => setSupported(false));
    return () => {
      if (mgr) {
        mgr.removeEventListener('levelchange', sync);
        mgr.removeEventListener('chargingchange', sync);
        mgr.removeEventListener('chargingtimechange', sync);
        mgr.removeEventListener('dischargingtimechange', sync);
      }
    };
  }, []);

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      {supported === false ? (
        <AeroCard className="space-y-3 text-center">
          <AlertCircle className="mx-auto h-8 w-8 text-aero-warn" />
          <h3 className="text-base font-semibold text-aero-ink">Battery Status API Unavailable</h3>
          <p className="mx-auto max-w-md text-xs text-aero-muted">
            Your browser does not expose live battery telemetry (Safari and Firefox restrict the Battery Status API for privacy). Open AeroKit in a Chromium-based browser to view live charge percentage and charging estimates.
          </p>
        </AeroCard>
      ) : (
        <AeroCard className="space-y-5">
          <div className="flex flex-col items-center py-3">
            <BatteryCharging
              className={`mb-2 h-8 w-8 ${data?.charging ? 'text-aero-ok' : 'text-aero-accent'}`}
              strokeWidth={1.6}
            />
            <div className="font-dot text-6xl font-bold tabular-nums text-aero-ink">
              {data ? `${data.level}%` : '—'}
            </div>
            <div className="mt-1 font-mono text-xs uppercase tracking-widest text-aero-muted">
              {data ? (data.charging ? 'Charging' : 'On Battery') : 'Reading telemetry…'}
            </div>
          </div>

          <div className="h-3 w-full overflow-hidden rounded-full border border-aero-divider bg-aero-surface-2">
            <div
              className={`h-full transition-all ${
                data && data.level <= 20 ? 'bg-aero-accent' : data?.charging ? 'bg-aero-ok' : 'bg-aero-ink'
              }`}
              style={{ width: `${data?.level ?? 0}%` }}
            />
          </div>

          <div className="grid grid-cols-2 gap-3 text-center">
            <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
              <div className="font-mono text-[10px] uppercase text-aero-muted">Time to Full</div>
              <div className="mt-0.5 font-mono text-base font-bold tabular-nums text-aero-ink">
                {data?.charging ? formatSeconds(data.chargingTime) : '—'}
              </div>
            </div>
            <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
              <div className="font-mono text-[10px] uppercase text-aero-muted">Time Remaining</div>
              <div className="mt-0.5 font-mono text-base font-bold tabular-nums text-aero-ink">
                {data && !data.charging ? formatSeconds(data.dischargingTime) : '—'}
              </div>
            </div>
          </div>
        </AeroCard>
      )}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Storage Analyzer
// ---------------------------------------------------------------------------
export function StorageAnalyzerTool() {
  const tool = toolById('storage_analyzer');
  const [estimate, setEstimate] = useState<{ usage: number; quota: number } | null>(null);
  const [breakdown, setBreakdown] = useState(() => getLocalStorageBreakdown());
  const [duplicates, setDuplicates] = useState<{ notes: number; todos: number }>({ notes: 0, todos: 0 });

  const refresh = useCallback(() => {
    setBreakdown(getLocalStorageBreakdown());
    if (navigator.storage?.estimate) {
      navigator.storage
        .estimate()
        .then((e) => setEstimate({ usage: e.usage ?? 0, quota: e.quota ?? 0 }))
        .catch(() => {});
    }
    const notes = loadNotes();
    const noteTexts = new Map<string, number>();
    notes.forEach((n) => {
      const k = `${n.title.trim().toLowerCase()}|${n.content.trim().toLowerCase()}`;
      noteTexts.set(k, (noteTexts.get(k) ?? 0) + 1);
    });
    const dupNotes = Array.from(noteTexts.values()).reduce((sum, c) => sum + (c > 1 ? c - 1 : 0), 0);

    const todos = loadTodos();
    const todoTexts = new Map<string, number>();
    todos.forEach((t) => {
      const k = t.text.trim().toLowerCase();
      todoTexts.set(k, (todoTexts.get(k) ?? 0) + 1);
    });
    const dupTodos = Array.from(todoTexts.values()).reduce((sum, c) => sum + (c > 1 ? c - 1 : 0), 0);
    setDuplicates({ notes: dupNotes, todos: dupTodos });
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const totalLocal = breakdown.reduce((s, b) => s + b.bytes, 0);
  const quotaPct = estimate && estimate.quota > 0 ? Math.min(100, (estimate.usage / estimate.quota) * 100) : 0;

  return (
    <div className="space-y-4">
      <ToolScreenHeader
        tool={tool}
        extra={
          <AeroButton variant="ghost" size="sm" onClick={refresh}>
            <RefreshCw className="h-3.5 w-3.5" />
          </AeroButton>
        }
      />

      <AeroCard className="space-y-3">
        <AeroSectionHeader title="Browser Storage Quota" leadingIcon={<HardDrive className="h-3.5 w-3.5" />} />
        {estimate ? (
          <>
            <div className="flex items-baseline justify-between">
              <div className="font-dot text-3xl font-bold tabular-nums text-aero-ink">
                {formatBytes(estimate.usage)}
              </div>
              <div className="font-mono text-xs text-aero-muted tabular-nums">
                of {formatBytes(estimate.quota)} quota ({quotaPct.toFixed(2)}%)
              </div>
            </div>
            <div className="h-2.5 w-full overflow-hidden rounded-full border border-aero-divider bg-aero-surface-2">
              <div className="h-full bg-aero-accent" style={{ width: `${Math.max(1, quotaPct)}%` }} />
            </div>
          </>
        ) : (
          <p className="text-xs text-aero-muted">Storage quota estimation is unavailable in this browser.</p>
        )}
      </AeroCard>

      <AeroCard className="space-y-3">
        <AeroSectionHeader title="AeroKit Local Data Breakdown" count={formatBytes(totalLocal)} />
        {breakdown.length === 0 ? (
          <p className="text-xs text-aero-muted">No saved data yet.</p>
        ) : (
          <div className="space-y-2.5">
            {breakdown.map((item) => {
              const pct = totalLocal > 0 ? (item.bytes / totalLocal) * 100 : 0;
              return (
                <div key={item.key} className="space-y-1">
                  <div className="flex items-center justify-between text-xs">
                    <span className="truncate font-medium text-aero-ink">
                      {item.label}
                      {item.isCache && <span className="ml-1.5 font-mono text-[10px] uppercase text-aero-muted">(cache)</span>}
                    </span>
                    <span className="shrink-0 font-mono text-aero-muted tabular-nums">{formatBytes(item.bytes)}</span>
                  </div>
                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-aero-surface-2">
                    <div
                      className={item.isCache ? 'h-full bg-aero-muted' : 'h-full bg-aero-ink'}
                      style={{ width: `${Math.max(2, pct)}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </AeroCard>

      <AeroCard className="grid grid-cols-2 gap-3 text-center">
        <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
          <div className="font-mono text-[10px] uppercase text-aero-muted">Duplicate Notes</div>
          <div className="mt-0.5 font-mono text-xl font-bold tabular-nums text-aero-ink">{duplicates.notes}</div>
        </div>
        <div className="rounded-xl border border-aero-divider bg-aero-surface-2 p-3">
          <div className="font-mono text-[10px] uppercase text-aero-muted">Duplicate Tasks</div>
          <div className="mt-0.5 font-mono text-xl font-bold tabular-nums text-aero-ink">{duplicates.todos}</div>
        </div>
      </AeroCard>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Clear Cache
// ---------------------------------------------------------------------------
export function ClearCacheTool() {
  const tool = toolById('clear_cache');
  const { showToast, haptic } = useAero();
  const [cacheItems, setCacheItems] = useState(() => getLocalStorageBreakdown().filter((b) => b.isCache));
  const [browserCaches, setBrowserCaches] = useState<string[]>([]);
  const [selected, setSelected] = useState<Set<string>>(() => new Set(getLocalStorageBreakdown().filter((b) => b.isCache).map((b) => b.key)));
  const [history, setHistory] = useState<CacheCleanHistoryItem[]>(() => loadCacheHistory());

  const scan = useCallback(async () => {
    const items = getLocalStorageBreakdown().filter((b) => b.isCache);
    setCacheItems(items);
    setSelected(new Set(items.map((b) => b.key)));
    if (typeof caches !== 'undefined' && caches.keys) {
      try {
        setBrowserCaches(await caches.keys());
      } catch {
        setBrowserCaches([]);
      }
    }
  }, []);

  useEffect(() => {
    scan();
  }, [scan]);

  const toggle = (key: string) => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  };

  const cleanSelected = async () => {
    let freed = 0;
    let count = 0;
    for (const item of cacheItems) {
      if (selected.has(item.key)) {
        localStorage.removeItem(item.key);
        freed += item.bytes;
        count += 1;
      }
    }
    if (browserCaches.length > 0 && typeof caches !== 'undefined') {
      for (const name of browserCaches) {
        if (selected.has(`cache:${name}`)) {
          await caches.delete(name).catch(() => {});
          count += 1;
        }
      }
    }
    if (count === 0) {
      showToast('Select at least one cache entry to clear');
      return;
    }
    haptic(18);
    const entry: CacheCleanHistoryItem = {
      id: `clean_${Date.now()}`,
      timestampMillis: Date.now(),
      mode: 'Manual',
      itemsCleared: count,
      freedBytes: freed,
      summary: `Cleared ${count} cache store${count === 1 ? '' : 's'} (${formatBytes(freed)})`,
    };
    const nextHist = [entry, ...history].slice(0, 30);
    setHistory(nextHist);
    saveCacheHistory(nextHist);
    showToast(entry.summary, 'ok');
    await scan();
  };

  const totalSelectedBytes = cacheItems
    .filter((i) => selected.has(i.key))
    .reduce((s, i) => s + i.bytes, 0);

  return (
    <div className="space-y-4">
      <ToolScreenHeader
        tool={tool}
        extra={
          <AeroButton variant="ghost" size="sm" onClick={scan}>
            <RefreshCw className="h-3.5 w-3.5" />
          </AeroButton>
        }
      />

      <AeroCard className="space-y-3">
        <AeroSectionHeader
          title="Reclaimable Cache Stores"
          count={formatBytes(totalSelectedBytes)}
          highlightCount={totalSelectedBytes > 0}
        />

        {cacheItems.length === 0 && browserCaches.length === 0 ? (
          <p className="py-4 text-center text-sm text-aero-muted">No cached entries found — storage is clean.</p>
        ) : (
          <div className="divide-y divide-aero-divider rounded-xl border border-aero-divider">
            {cacheItems.map((item) => (
              <label key={item.key} className="flex cursor-pointer items-center justify-between gap-3 px-3.5 py-2.5 text-sm">
                <div className="flex items-center gap-3">
                  <input
                    type="checkbox"
                    checked={selected.has(item.key)}
                    onChange={() => toggle(item.key)}
                    className="h-4 w-4 accent-aero-accent"
                  />
                  <span className="font-medium text-aero-ink">{item.label}</span>
                </div>
                <span className="font-mono text-xs text-aero-muted tabular-nums">{formatBytes(item.bytes)}</span>
              </label>
            ))}
            {browserCaches.map((name) => {
              const id = `cache:${name}`;
              return (
                <label key={id} className="flex cursor-pointer items-center justify-between gap-3 px-3.5 py-2.5 text-sm">
                  <div className="flex items-center gap-3">
                    <input
                      type="checkbox"
                      checked={selected.has(id)}
                      onChange={() => toggle(id)}
                      className="h-4 w-4 accent-aero-accent"
                    />
                    <span className="font-medium text-aero-ink">CacheStorage: {name}</span>
                  </div>
                  <span className="font-mono text-xs text-aero-muted">Web Cache</span>
                </label>
              );
            })}
          </div>
        )}

        <AeroButton
          variant="accent"
          onClick={cleanSelected}
          disabled={selected.size === 0}
          className="w-full"
        >
          <Trash2 className="h-4 w-4" />
          Clear Selected Cache
        </AeroButton>
        <p className="text-[11px] text-aero-muted">
          Web browsers isolate app storage, so only AeroKit caches (exchange rates, weather cache, calculator tape, speed test history) can be cleared here.
        </p>
      </AeroCard>

      {history.length > 0 && (
        <AeroCard className="space-y-2.5">
          <div className="flex items-center justify-between">
            <AeroSectionHeader title="Cleaning Log" count={String(history.length)} />
            <AeroButton
              variant="ghost"
              size="sm"
              onClick={() => {
                localStorage.removeItem(STORAGE_KEYS.cacheHistory);
                setHistory([]);
              }}
            >
              Clear Log
            </AeroButton>
          </div>
          <div className="divide-y divide-aero-divider">
            {history.slice(0, 8).map((h) => (
              <div key={h.id} className="flex items-center justify-between py-2 text-xs">
                <span className="text-aero-ink">{h.summary}</span>
                <span className="font-mono text-aero-muted">{formatMinimalTimestamp(h.timestampMillis)}</span>
              </div>
            ))}
          </div>
        </AeroCard>
      )}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Sensor Tester
// ---------------------------------------------------------------------------
export function SensorTesterTool() {
  const tool = toolById('sensor_tester');
  const win = window as unknown as Record<string, unknown>;
  const nav = navigator as unknown as Record<string, unknown>;

  const checks: Array<{ name: string; supported: boolean; note: string }> = [
    { name: 'Device Orientation (Compass / Level)', supported: typeof DeviceOrientationEvent !== 'undefined', note: 'Gyroscope / orientation events' },
    { name: 'Device Motion (Accelerometer)', supported: typeof DeviceMotionEvent !== 'undefined', note: 'Vibration & acceleration events' },
    { name: 'Geolocation (GPS / Altimeter)', supported: Boolean(navigator.geolocation), note: 'Coordinates & altitude if provided' },
    { name: 'Microphone (Web Audio)', supported: Boolean(navigator.mediaDevices?.getUserMedia), note: 'Used by Sound Meter' },
    { name: 'Camera (MediaDevices)', supported: Boolean(navigator.mediaDevices?.getUserMedia), note: 'Used by QR Scanner & Flashlight' },
    { name: 'Web Vibration (Haptics)', supported: typeof navigator.vibrate === 'function', note: 'Tactile feedback patterns' },
    { name: 'Battery Status API', supported: typeof nav.getBattery === 'function', note: 'Chromium-only battery telemetry' },
    { name: 'Ambient Light Sensor', supported: typeof win.AmbientLightSensor === 'function', note: 'Hardware lux sensor API' },
    { name: 'Magnetometer API', supported: typeof win.Magnetometer === 'function', note: 'Raw 3-axis magnetic field' },
    { name: 'Network Information API', supported: Boolean(nav.connection), note: 'Effective connection type' },
    { name: 'Clipboard API', supported: Boolean(navigator.clipboard?.writeText), note: 'Copy & paste support' },
    { name: 'Notifications API', supported: typeof Notification !== 'undefined', note: 'Timer alert support' },
    { name: 'Cache Storage API', supported: typeof caches !== 'undefined', note: 'Offline cache inspection' },
  ];

  const okCount = checks.filter((c) => c.supported).length;

  return (
    <div className="space-y-4">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="space-y-3">
        <AeroSectionHeader
          title="Browser Capability Matrix"
          count={`${okCount} / ${checks.length} Available`}
          showAccentDot
        />
        <div className="divide-y divide-aero-divider">
          {checks.map((c) => (
            <div key={c.name} className="flex items-center justify-between gap-3 py-2.5">
              <div className="min-w-0">
                <div className="text-sm font-medium text-aero-ink">{c.name}</div>
                <div className="text-xs text-aero-muted">{c.note}</div>
              </div>
              <span
                className={`inline-flex shrink-0 items-center gap-1 font-mono text-xs font-semibold ${
                  c.supported ? 'text-aero-ok' : 'text-aero-muted'
                }`}
              >
                {c.supported ? (
                  <>
                    <CheckCircle2 className="h-4 w-4" />
                    OK
                  </>
                ) : (
                  <>
                    <XCircle className="h-4 w-4" />
                    N/A
                  </>
                )}
              </span>
            </div>
          ))}
        </div>
      </AeroCard>
    </div>
  );
}
