import React, { useEffect, useRef, useState } from 'react';
import { Download, Play, RefreshCw, Square, Trash2 } from 'lucide-react';
import {
  downloadBlob,
  getNetworkSession,
  loadSpeedHistory,
  saveSpeedHistory,
  updateNetworkSession,
} from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import type { DnsRecord, IpLookupDetails, PingResult, SpeedTestRecord } from '../../data/types';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToggleSwitch, ToolScreenHeader } from '../AeroUI';

interface NetworkInfoLike {
  type?: string;
  effectiveType?: string;
  downlink?: number;
  rtt?: number;
  saveData?: boolean;
}

export function WifiAnalyzerTool() {
  const tool = toolById('wifi_analyzer')!;
  const [online, setOnline] = useState(navigator.onLine);
  const [info, setInfo] = useState<NetworkInfoLike | null>(() => {
    const nav = navigator as Navigator & { connection?: NetworkInfoLike };
    return nav.connection ?? null;
  });

  const refresh = () => {
    setOnline(navigator.onLine);
    const nav = navigator as Navigator & { connection?: NetworkInfoLike };
    setInfo(nav.connection ? { ...nav.connection } : null);
  };

  useEffect(() => {
    const onChange = () => refresh();
    window.addEventListener('online', onChange);
    window.addEventListener('offline', onChange);
    return () => {
      window.removeEventListener('online', onChange);
      window.removeEventListener('offline', onChange);
    };
  }, []);

  return (
    <div className="space-y-5">
      <ToolScreenHeader
        tool={tool}
        extra={
          <AeroButton variant="secondary" size="sm" onClick={refresh}>
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </AeroButton>
        }
      />
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <AeroCard>
          <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Status</div>
          <div className={`mt-1 font-mono text-2xl font-bold ${online ? 'text-aero-ok' : 'text-aero-accent'}`}>
            {online ? 'Online' : 'Offline'}
          </div>
        </AeroCard>
        <AeroCard>
          <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Effective Type</div>
          <div className="mt-1 font-mono text-2xl font-bold uppercase text-aero-ink">
            {info?.effectiveType ?? 'N/A'}
          </div>
        </AeroCard>
        <AeroCard>
          <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Downlink Est.</div>
          <div className="mt-1 font-mono text-2xl font-bold tabular-nums text-aero-ink">
            {info?.downlink != null ? `${info.downlink} Mbps` : 'N/A'}
          </div>
        </AeroCard>
        <AeroCard>
          <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">RTT Est.</div>
          <div className="mt-1 font-mono text-2xl font-bold tabular-nums text-aero-ink">
            {info?.rtt != null ? `${info.rtt} ms` : 'N/A'}
          </div>
        </AeroCard>
      </div>

      <AeroCard className="space-y-2">
        <div className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
          Browser Connection Details
        </div>
        <div className="divide-y divide-aero-divider text-sm">
          <div className="flex justify-between py-2.5">
            <span className="text-aero-muted">Connection Type</span>
            <span className="font-mono text-aero-ink">{info?.type ?? 'Not exposed by browser'}</span>
          </div>
          <div className="flex justify-between py-2.5">
            <span className="text-aero-muted">Data Saver Mode</span>
            <span className="font-mono text-aero-ink">{info?.saveData ? 'Enabled' : 'Disabled'}</span>
          </div>
        </div>
        <p className="pt-2 text-xs text-aero-muted">
          Note: Web browsers do not expose raw Wi-Fi SSID, BSSID, channel, or nearby access-point dBm scans for privacy reasons. Use Ping Test, DNS Lookup, and Speed Test for full diagnostics.
        </p>
      </AeroCard>
    </div>
  );
}

export function SpeedTestTool() {
  const tool = toolById('speed_test')!;
  const { showToast } = useAero();
  const [phase, setPhase] = useState<'idle' | 'ping' | 'download' | 'upload' | 'done' | 'error'>('idle');
  const [pingMs, setPingMs] = useState(0);
  const [jitterMs, setJitterMs] = useState(0);
  const [downloadMbps, setDownloadMbps] = useState(0);
  const [uploadMbps, setUploadMbps] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [history, setHistory] = useState<SpeedTestRecord[]>(() => loadSpeedHistory());
  const abortRef = useRef<AbortController | null>(null);

  const runTest = async () => {
    abortRef.current?.abort();
    const ctrl = new AbortController();
    abortRef.current = ctrl;
    setError(null);
    setPingMs(0);
    setJitterMs(0);
    setDownloadMbps(0);
    setUploadMbps(0);

    try {
      // 1. Ping & jitter
      setPhase('ping');
      const rtts: number[] = [];
      for (let i = 0; i < 4; i++) {
        const t0 = performance.now();
        await fetch(`https://speed.cloudflare.com/__down?bytes=0&t=${Date.now()}_${i}`, {
          cache: 'no-store',
          signal: ctrl.signal,
        });
        rtts.push(performance.now() - t0);
      }
      const avgPing = rtts.reduce((a, b) => a + b, 0) / rtts.length;
      const jit =
        rtts.length > 1
          ? rtts.slice(1).reduce((s, v, i) => s + Math.abs(v - rtts[i]), 0) / (rtts.length - 1)
          : 0;
      setPingMs(avgPing);
      setJitterMs(jit);

      // 2. Download (5 MB probe)
      setPhase('download');
      const dlBytes = 5_000_000;
      const dlStart = performance.now();
      const dlRes = await fetch(`https://speed.cloudflare.com/__down?bytes=${dlBytes}&t=${Date.now()}`, {
        cache: 'no-store',
        signal: ctrl.signal,
      });
      const buf = await dlRes.arrayBuffer();
      const dlSec = Math.max(0.05, (performance.now() - dlStart) / 1000);
      const dlMbps = (buf.byteLength * 8) / dlSec / 1_000_000;
      setDownloadMbps(dlMbps);

      // 3. Upload (1.5 MB probe)
      setPhase('upload');
      const ulBytes = 1_500_000;
      const payload = new Uint8Array(ulBytes);
      const ulStart = performance.now();
      await fetch(`https://speed.cloudflare.com/__up?t=${Date.now()}`, {
        method: 'POST',
        body: payload,
        signal: ctrl.signal,
      });
      const ulSec = Math.max(0.05, (performance.now() - ulStart) / 1000);
      const ulMbps = (ulBytes * 8) / ulSec / 1_000_000;
      setUploadMbps(ulMbps);

      const rec: SpeedTestRecord = {
        id: crypto.randomUUID(),
        timestampMillis: Date.now(),
        downloadMbps: Number(dlMbps.toFixed(2)),
        uploadMbps: Number(ulMbps.toFixed(2)),
        pingMs: Number(avgPing.toFixed(1)),
        jitterMs: Number(jit.toFixed(1)),
        serverName: 'Cloudflare Edge',
      };
      const next = [rec, ...history].slice(0, 30);
      setHistory(next);
      saveSpeedHistory(next);
      updateNetworkSession({ lastSpeed: rec });
      setPhase('done');
      showToast('Speed test complete', 'ok');
    } catch (e) {
      if (ctrl.signal.aborted) {
        setPhase('idle');
        return;
      }
      setPhase('error');
      setError('Unable to complete speed test against edge endpoint. Check CORS or network connectivity.');
    }
  };

  const running = phase === 'ping' || phase === 'download' || phase === 'upload';

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-5">
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
          <div>
            <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Download</div>
            <div className="mt-1 font-mono text-3xl font-bold tabular-nums text-aero-ink">
              {downloadMbps.toFixed(1)}
            </div>
            <div className="font-mono text-[11px] text-aero-muted">Mbps</div>
          </div>
          <div>
            <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Upload</div>
            <div className="mt-1 font-mono text-3xl font-bold tabular-nums text-aero-ink">
              {uploadMbps.toFixed(1)}
            </div>
            <div className="font-mono text-[11px] text-aero-muted">Mbps</div>
          </div>
          <div>
            <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Ping</div>
            <div className="mt-1 font-mono text-3xl font-bold tabular-nums text-aero-ink">
              {pingMs.toFixed(0)}
            </div>
            <div className="font-mono text-[11px] text-aero-muted">ms</div>
          </div>
          <div>
            <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Jitter</div>
            <div className="mt-1 font-mono text-3xl font-bold tabular-nums text-aero-ink">
              {jitterMs.toFixed(1)}
            </div>
            <div className="font-mono text-[11px] text-aero-muted">ms</div>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-3 border-t border-aero-divider pt-4">
          {!running ? (
            <AeroButton variant="accent" onClick={runTest}>
              <Play className="h-4 w-4" /> Start Speed Test
            </AeroButton>
          ) : (
            <AeroButton variant="danger" onClick={() => abortRef.current?.abort()}>
              <Square className="h-4 w-4" /> Cancel ({phase}…)
            </AeroButton>
          )}
          <span className="font-mono text-xs uppercase text-aero-muted">
            {phase === 'idle' ? 'Ready' : phase === 'done' ? 'Completed · Cloudflare Edge' : phase === 'error' ? 'Error' : `Testing ${phase}…`}
          </span>
        </div>
        {error && <div className="text-xs text-aero-accent">{error}</div>}
      </AeroCard>

      <AeroCard className="space-y-3">
        <div className="flex items-center justify-between">
          <span className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
            Speed History ({history.length})
          </span>
          {history.length > 0 && (
            <button
              type="button"
              onClick={() => {
                setHistory([]);
                saveSpeedHistory([]);
              }}
              className="flex items-center gap-1 font-mono text-xs text-aero-muted hover:text-aero-accent"
            >
              <Trash2 className="h-3.5 w-3.5" /> Clear
            </button>
          )}
        </div>
        {history.length === 0 ? (
          <p className="py-4 text-sm text-aero-muted">Completed speed tests are saved locally here.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-aero-divider font-mono text-[10px] uppercase text-aero-muted">
                  <th className="py-2 pr-3">Time</th>
                  <th className="py-2 pr-3 text-right">Down</th>
                  <th className="py-2 pr-3 text-right">Up</th>
                  <th className="py-2 pr-3 text-right">Ping</th>
                  <th className="py-2 text-right">Jitter</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-aero-divider font-mono tabular-nums">
                {history.map((r) => (
                  <tr key={r.id}>
                    <td className="py-2 pr-3 text-aero-muted">{new Date(r.timestampMillis).toLocaleString()}</td>
                    <td className="py-2 pr-3 text-right font-semibold text-aero-ink">{r.downloadMbps} Mbps</td>
                    <td className="py-2 pr-3 text-right text-aero-ink">{r.uploadMbps} Mbps</td>
                    <td className="py-2 pr-3 text-right text-aero-ink">{r.pingMs} ms</td>
                    <td className="py-2 text-right text-aero-muted">{r.jitterMs} ms</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </AeroCard>
    </div>
  );
}

export function PingTestTool() {
  const tool = toolById('ping_test')!;
  const [host, setHost] = useState('https://cloudflare.com');
  const [count, setCount] = useState(5);
  const [running, setRunning] = useState(false);
  const [result, setResult] = useState<PingResult | null>(null);

  const runPing = async () => {
    const normalized = /^https?:\/\//i.test(host.trim()) ? host.trim() : `https://${host.trim()}`;
    setRunning(true);
    const samples: PingResult['samples'] = [];
    for (let i = 1; i <= count; i++) {
      const t0 = performance.now();
      try {
        await fetch(`${normalized}${normalized.includes('?') ? '&' : '?'}_aero_ping=${Date.now()}_${i}`, {
          method: 'HEAD',
          mode: 'no-cors',
          cache: 'no-store',
        });
        samples.push({ seq: i, ms: Number((performance.now() - t0).toFixed(1)), ok: true });
      } catch {
        samples.push({ seq: i, ms: null, ok: false });
      }
      setResult(buildPingResult(normalized, [...samples]));
    }
    const finalRes = buildPingResult(normalized, samples);
    setResult(finalRes);
    updateNetworkSession({ lastPing: finalRes });
    setRunning(false);
  };

  function buildPingResult(h: string, samples: PingResult['samples']): PingResult {
    const okMs = samples.filter((s) => s.ok && s.ms !== null).map((s) => s.ms!);
    const avgMs = okMs.length ? okMs.reduce((a, b) => a + b, 0) / okMs.length : null;
    const minMs = okMs.length ? Math.min(...okMs) : null;
    const maxMs = okMs.length ? Math.max(...okMs) : null;
    const jitterMs =
      okMs.length > 1
        ? okMs.slice(1).reduce((s, v, i) => s + Math.abs(v - okMs[i]), 0) / (okMs.length - 1)
        : null;
    const loss = samples.length ? ((samples.length - okMs.length) / samples.length) * 100 : 0;
    return { host: h, avgMs, minMs, maxMs, jitterMs, packetLossPct: loss, samples, timestampMillis: Date.now() };
  }

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap gap-2">
          <input
            type="text"
            value={host}
            onChange={(e) => setHost(e.target.value)}
            placeholder="https://cloudflare.com"
            className="min-w-[220px] flex-1 rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
          />
          <select
            value={count}
            onChange={(e) => setCount(Number(e.target.value))}
            className="rounded-xl border border-aero-divider bg-aero-bg px-3 py-2 font-mono text-sm text-aero-ink"
          >
            {[4, 5, 8, 10].map((c) => (
              <option key={c} value={c}>{c} probes</option>
            ))}
          </select>
          <AeroButton variant="accent" onClick={runPing} disabled={running || !host.trim()}>
            {running ? 'Probing…' : 'Run Ping'}
          </AeroButton>
        </div>
        <div className="flex flex-wrap gap-2">
          {['https://cloudflare.com', 'https://google.com', 'https://api.github.com'].map((preset) => (
            <AeroChip key={preset} label={preset.replace('https://', '')} selected={host === preset} onClick={() => setHost(preset)} />
          ))}
        </div>
      </AeroCard>

      {result && (
        <AeroCard className="space-y-4">
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Avg RTT</div>
              <div className="font-mono text-xl font-bold tabular-nums text-aero-ink">
                {result.avgMs !== null ? `${result.avgMs.toFixed(1)} ms` : '—'}
              </div>
            </div>
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Min / Max</div>
              <div className="font-mono text-sm font-semibold tabular-nums text-aero-ink">
                {result.minMs !== null ? `${result.minMs.toFixed(0)} / ${result.maxMs?.toFixed(0)} ms` : '—'}
              </div>
            </div>
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Jitter</div>
              <div className="font-mono text-xl font-bold tabular-nums text-aero-ink">
                {result.jitterMs !== null ? `${result.jitterMs.toFixed(1)} ms` : '—'}
              </div>
            </div>
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Loss</div>
              <div className={`font-mono text-xl font-bold tabular-nums ${result.packetLossPct > 0 ? 'text-aero-accent' : 'text-aero-ok'}`}>
                {result.packetLossPct.toFixed(0)}%
              </div>
            </div>
          </div>
          <div className="divide-y divide-aero-divider border-t border-aero-divider font-mono text-xs tabular-nums">
            {result.samples.map((s) => (
              <div key={s.seq} className="flex justify-between py-2">
                <span className="text-aero-muted">Probe #{s.seq}</span>
                <span className={s.ok ? 'text-aero-ink' : 'text-aero-accent'}>
                  {s.ok ? `${s.ms} ms` : 'Failed / Timeout'}
                </span>
              </div>
            ))}
          </div>
        </AeroCard>
      )}
    </div>
  );
}

const DNS_TYPES: Array<{ label: string; code: number }> = [
  { label: 'A', code: 1 },
  { label: 'AAAA', code: 28 },
  { label: 'CNAME', code: 5 },
  { label: 'MX', code: 15 },
  { label: 'TXT', code: 16 },
  { label: 'NS', code: 2 },
];

export function DnsLookupTool() {
  const tool = toolById('dns_lookup')!;
  const [domain, setDomain] = useState('cloudflare.com');
  const [recordType, setRecordType] = useState('A');
  const [records, setRecords] = useState<DnsRecord[]>([]);
  const [latencyMs, setLatencyMs] = useState<number | null>(null);
  const [provider, setProvider] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const lookup = async () => {
    const clean = domain.trim().replace(/^https?:\/\//i, '').split('/')[0];
    if (!clean) return;
    setLoading(true);
    setError(null);
    setRecords([]);
    const t0 = performance.now();
    try {
      let data: { Answer?: Array<{ name: string; type: number; TTL: number; data: string }> } | null = null;
      let usedProvider = 'Cloudflare DoH';
      try {
        const res = await fetch(
          `https://cloudflare-dns.com/dns-query?name=${encodeURIComponent(clean)}&type=${recordType}`,
          { headers: { Accept: 'application/dns-json' } },
        );
        if (!res.ok) throw new Error('Cloudflare DoH error');
        data = await res.json();
      } catch {
        usedProvider = 'Google DoH';
        const res2 = await fetch(
          `https://dns.google/resolve?name=${encodeURIComponent(clean)}&type=${recordType}`,
        );
        if (!res2.ok) throw new Error('Google DoH error');
        data = await res2.json();
      }
      const ms = Number((performance.now() - t0).toFixed(0));
      const mapped: DnsRecord[] = (data?.Answer ?? []).map((a) => ({
        name: a.name,
        type: a.type,
        typeName: DNS_TYPES.find((t) => t.code === a.type)?.label ?? String(a.type),
        TTL: a.TTL,
        data: a.data,
      }));
      setRecords(mapped);
      setLatencyMs(ms);
      setProvider(usedProvider);
      updateNetworkSession({
        lastDns: { domain: clean, recordType, records: mapped, latencyMs: ms, provider: usedProvider, timestampMillis: Date.now() },
      });
    } catch (e) {
      setError(e instanceof Error ? e.message : 'DNS lookup failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap gap-2">
          <input
            type="text"
            value={domain}
            onChange={(e) => setDomain(e.target.value)}
            placeholder="example.com"
            onKeyDown={(e) => e.key === 'Enter' && lookup()}
            className="min-w-[200px] flex-1 rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
          />
          <AeroButton variant="accent" onClick={lookup} disabled={loading}>
            {loading ? 'Resolving…' : 'Lookup'}
          </AeroButton>
        </div>
        <div className="flex flex-wrap gap-2">
          {DNS_TYPES.map((t) => (
            <AeroChip key={t.label} label={t.label} selected={recordType === t.label} onClick={() => setRecordType(t.label)} />
          ))}
        </div>
      </AeroCard>

      {error && <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 p-3 text-xs text-aero-accent">{error}</div>}

      {(records.length > 0 || latencyMs !== null) && !error && (
        <AeroCard className="space-y-3">
          <div className="flex items-center justify-between font-mono text-xs text-aero-muted">
            <span>{records.length} record(s) · {provider}</span>
            <span className="tabular-nums">{latencyMs} ms</span>
          </div>
          {records.length === 0 ? (
            <p className="py-4 text-sm text-aero-muted">No {recordType} records returned for {domain}.</p>
          ) : (
            <div className="divide-y divide-aero-divider">
              {records.map((r, i) => (
                <div key={i} className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-sm">
                  <div className="min-w-0">
                    <div className="break-all font-mono font-semibold text-aero-ink">{r.data}</div>
                    <div className="font-mono text-[11px] text-aero-muted">
                      {r.typeName} · TTL {r.TTL}s · {r.name}
                    </div>
                  </div>
                  <CopyButton text={r.data} label="Copy" />
                </div>
              ))}
            </div>
          )}
        </AeroCard>
      )}
    </div>
  );
}

export function IpInfoTool() {
  const tool = toolById('ip_info')!;
  const [targetIp, setTargetIp] = useState('');
  const [details, setDetails] = useState<IpLookupDetails | null>(() => getNetworkSession().ipDetails ?? null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const lookup = async (ip?: string) => {
    const clean = (ip ?? targetIp).trim();
    setLoading(true);
    setError(null);
    try {
      let mapped: IpLookupDetails | null = null;
      try {
        const res = await fetch(`https://ipwho.is/${clean ? encodeURIComponent(clean) : ''}`);
        const data = await res.json();
        if (data?.success !== false && data?.ip) {
          mapped = {
            ip: data.ip,
            ipVersion: data.type || (data.ip.includes(':') ? 'IPv6' : 'IPv4'),
            city: data.city,
            region: data.region,
            country: data.country,
            countryCode: data.country_code,
            continent: data.continent,
            postal: data.postal,
            latitude: data.latitude,
            longitude: data.longitude,
            isp: data.connection?.isp,
            organization: data.connection?.org,
            asn: data.connection?.asn ? `AS${data.connection.asn}` : undefined,
            domain: data.connection?.domain,
            timezoneId: data.timezone?.id,
            timezoneOffset: data.timezone?.utc,
            currencyCode: data.currency?.code,
            providerName: 'ipwho.is',
            fetchedAtMillis: Date.now(),
          };
        }
      } catch {
        // Fallback below
      }
      if (!mapped && !clean) {
        const res2 = await fetch('https://api64.ipify.org?format=json');
        const data2 = await res2.json();
        if (data2?.ip) {
          mapped = {
            ip: data2.ip,
            ipVersion: data2.ip.includes(':') ? 'IPv6' : 'IPv4',
            providerName: 'ipify.org',
            fetchedAtMillis: Date.now(),
          };
        }
      }
      if (!mapped) throw new Error('Unable to reach IP lookup providers.');
      setDetails(mapped);
      if (!clean) updateNetworkSession({ ipDetails: mapped });
    } catch (e) {
      setError(e instanceof Error ? e.message : 'IP lookup failed.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!details) lookup('');
  }, []);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="flex flex-wrap gap-2">
        <input
          type="text"
          value={targetIp}
          onChange={(e) => setTargetIp(e.target.value)}
          placeholder="Leave blank for your public IP, or enter e.g. 8.8.8.8"
          onKeyDown={(e) => e.key === 'Enter' && lookup()}
          className="min-w-[220px] flex-1 rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
        />
        <AeroButton variant="accent" onClick={() => lookup()} disabled={loading}>
          {loading ? 'Looking up…' : 'Lookup'}
        </AeroButton>
        <AeroButton variant="secondary" onClick={() => { setTargetIp(''); lookup(''); }} disabled={loading}>
          My IP
        </AeroButton>
      </AeroCard>

      {error && <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 p-3 text-xs text-aero-accent">{error}</div>}

      {details && (
        <AeroCard className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-aero-divider pb-4">
            <div>
              <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">
                {details.ipVersion} Address · {details.providerName}
              </div>
              <div className="mt-1 break-all font-mono text-3xl font-bold text-aero-ink">{details.ip}</div>
            </div>
            <CopyButton text={details.ip} label="Copy IP" />
          </div>
          <div className="grid gap-3 text-sm sm:grid-cols-2">
            {[
              ['Location', [details.city, details.region, details.country].filter(Boolean).join(', ') || '—'],
              ['ISP', details.isp || '—'],
              ['Organization', details.organization || '—'],
              ['ASN', details.asn || '—'],
              ['Timezone', details.timezoneId ? `${details.timezoneId}${details.timezoneOffset ? ` (UTC${details.timezoneOffset})` : ''}` : '—'],
              ['Coordinates', details.latitude != null && details.longitude != null ? `${details.latitude.toFixed(4)}, ${details.longitude.toFixed(4)}` : '—'],
            ].map(([k, v]) => (
              <div key={k} className="border-b border-aero-divider pb-2">
                <div className="font-mono text-[10px] uppercase text-aero-muted">{k}</div>
                <div className="mt-0.5 font-medium text-aero-ink">{v}</div>
              </div>
            ))}
          </div>
        </AeroCard>
      )}
    </div>
  );
}

export function NetworkReportTool() {
  const tool = toolById('network_report')!;
  const [includeIp, setIncludeIp] = useState(true);
  const [includeGeo, setIncludeGeo] = useState(false);
  const session = getNetworkSession();

  const reportText = [
    'AeroKit Network Diagnostics Report',
    `Generated: ${new Date().toISOString()}`,
    `Browser Online: ${navigator.onLine ? 'Yes' : 'No'}`,
    '',
    session.ipDetails
      ? [
          '[IP Information]',
          `Public IP: ${includeIp ? session.ipDetails.ip : '[Redacted]'} (${session.ipDetails.ipVersion})`,
          includeGeo
            ? `Location: ${[session.ipDetails.city, session.ipDetails.region, session.ipDetails.country].filter(Boolean).join(', ') || 'Unavailable'}`
            : 'Location: [Redacted]',
          `ISP: ${session.ipDetails.isp ?? 'Unavailable'}`,
          `ASN: ${session.ipDetails.asn ?? 'Unavailable'}`,
        ].join('\n')
      : '[IP Information] Not run yet in this session.',
    '',
    session.lastSpeed
      ? `[Speed Test]\nDownload: ${session.lastSpeed.downloadMbps} Mbps\nUpload: ${session.lastSpeed.uploadMbps} Mbps\nPing: ${session.lastSpeed.pingMs} ms\nJitter: ${session.lastSpeed.jitterMs} ms`
      : '[Speed Test] Not run yet in this session.',
    '',
    session.lastPing
      ? `[Ping Test]\nHost: ${session.lastPing.host}\nAvg RTT: ${session.lastPing.avgMs?.toFixed(1) ?? '—'} ms\nPacket Loss: ${session.lastPing.packetLossPct.toFixed(0)}%`
      : '[Ping Test] Not run yet in this session.',
    '',
    session.lastDns
      ? `[DNS Lookup]\nDomain: ${session.lastDns.domain} (${session.lastDns.recordType})\nRecords: ${session.lastDns.records.map((r) => r.data).join(', ') || 'None'}\nLatency: ${session.lastDns.latencyMs} ms`
      : '[DNS Lookup] Not run yet in this session.',
  ].join('\n');

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="divide-y divide-aero-divider">
        <ToggleSwitch checked={includeIp} onChange={setIncludeIp} label="Include public IP address" />
        <ToggleSwitch checked={includeGeo} onChange={setIncludeGeo} label="Include approximate city & country" />
      </AeroCard>
      <AeroCard className="space-y-3">
        <pre className="overflow-x-auto whitespace-pre-wrap rounded-xl border border-aero-divider bg-aero-bg p-4 font-mono text-xs leading-relaxed text-aero-ink">
          {reportText}
        </pre>
        <div className="flex flex-wrap gap-2">
          <CopyButton text={reportText} label="Copy Report" />
          <AeroButton
            variant="accent"
            size="sm"
            onClick={() => downloadBlob(new Blob([reportText], { type: 'text/plain' }), 'aerokit_network_report.txt')}
          >
            <Download className="h-3.5 w-3.5" /> Export TXT
          </AeroButton>
        </div>
      </AeroCard>
    </div>
  );
}
