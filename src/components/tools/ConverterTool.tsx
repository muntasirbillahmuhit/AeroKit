import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { ArrowLeftRight, RefreshCw } from 'lucide-react';
import {
  SUPPORTED_CURRENCIES,
  USD_BASELINE_RATES,
  convertUnit,
  formatValue,
  unitsFor,
  type ConverterCategoryId,
  type CurrencyRatesSnapshot,
} from '../../data/logic/unitConverter';
import { STORAGE_KEYS, readJson, writeJson } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToolScreenHeader } from '../AeroUI';

export function ConverterTool({
  toolId,
  initialTab,
}: {
  toolId: string;
  initialTab?: string;
}) {
  const tool = toolById(toolId) ?? toolById('length_converter')!;
  const resolveTab = (t?: string): ConverterCategoryId =>
    t === 'weight' || t === 'temperature' || t === 'currency' ? t : 'length';

  const [tab, setTab] = useState<ConverterCategoryId>(() => resolveTab(initialTab ?? tool.initialTab));
  const [amount, setAmount] = useState('1');
  const [fromCode, setFromCode] = useState<string>(() => {
    const t = resolveTab(initialTab ?? tool.initialTab);
    if (t === 'weight') return 'kg';
    if (t === 'temperature') return 'C';
    if (t === 'currency') return 'USD';
    return 'km';
  });
  const [toCode, setToCode] = useState<string>(() => {
    const t = resolveTab(initialTab ?? tool.initialTab);
    if (t === 'weight') return 'lb';
    if (t === 'temperature') return 'F';
    if (t === 'currency') return 'EUR';
    return 'mi';
  });

  // Currency live rates state
  const [ratesSnap, setRatesSnap] = useState<CurrencyRatesSnapshot | null>(() => {
    const cached = readJson<Record<string, CurrencyRatesSnapshot>>(STORAGE_KEYS.currencyCache, {});
    return cached.USD ?? null;
  });
  const [loadingRates, setLoadingRates] = useState(false);
  const [rateError, setRateError] = useState<string | null>(null);

  const switchTab = (next: ConverterCategoryId) => {
    setTab(next);
    if (next === 'length') {
      setFromCode('km');
      setToCode('mi');
    } else if (next === 'weight') {
      setFromCode('kg');
      setToCode('lb');
    } else if (next === 'temperature') {
      setFromCode('C');
      setToCode('F');
    } else {
      setFromCode('USD');
      setToCode('EUR');
    }
  };

  const fetchRates = useCallback(async (base = 'USD') => {
    setLoadingRates(true);
    setRateError(null);
    try {
      const res = await fetch(`https://open.er-api.com/v6/latest/${encodeURIComponent(base)}`);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      if (data?.result === 'success' && data?.rates) {
        const snap: CurrencyRatesSnapshot = {
          baseCode: base,
          rates: { ...data.rates, [base]: 1 },
          updatedAtMillis: Date.now(),
          source: 'Live Market Rates',
        };
        setRatesSnap(snap);
        const cache = readJson<Record<string, CurrencyRatesSnapshot>>(STORAGE_KEYS.currencyCache, {});
        writeJson(STORAGE_KEYS.currencyCache, { ...cache, [base]: { ...snap, source: 'Cached Rates' } });
        return;
      }
      throw new Error('Incomplete exchange response');
    } catch {
      try {
        const res2 = await fetch(`https://api.frankfurter.app/latest?from=${encodeURIComponent(base)}`);
        if (!res2.ok) throw new Error(`HTTP ${res2.status}`);
        const data2 = await res2.json();
        if (data2?.rates) {
          const snap: CurrencyRatesSnapshot = {
            baseCode: base,
            rates: { ...data2.rates, [base]: 1 },
            updatedAtMillis: Date.now(),
            source: 'Live Market Rates',
          };
          setRatesSnap(snap);
          const cache = readJson<Record<string, CurrencyRatesSnapshot>>(STORAGE_KEYS.currencyCache, {});
          writeJson(STORAGE_KEYS.currencyCache, { ...cache, [base]: { ...snap, source: 'Cached Rates' } });
          return;
        }
        throw new Error('Secondary provider empty');
      } catch {
        setRateError('Unable to reach live FX APIs. Using reference rates if no cache exists.');
        setRatesSnap((prev) =>
          prev ?? {
            baseCode: 'USD',
            rates: USD_BASELINE_RATES,
            updatedAtMillis: 0,
            source: 'Offline Reference Rates',
          },
        );
      }
    } finally {
      setLoadingRates(false);
    }
  }, []);

  useEffect(() => {
    if (tab === 'currency' && (!ratesSnap || ratesSnap.source === 'Offline Reference Rates')) {
      fetchRates('USD');
    }
  }, [tab, ratesSnap, fetchRates]);

  const numericAmount = amount.trim() === '' ? 0 : Number(amount);

  const computed = useMemo(() => {
    if (!Number.isFinite(numericAmount)) return null;
    if (tab !== 'currency') {
      const val = convertUnit(tab, numericAmount, fromCode, toCode);
      const unitRate = convertUnit(tab, 1, fromCode, toCode);
      return { value: val, rateText: `1 ${fromCode} = ${formatValue(unitRate, 6)} ${toCode}` };
    }
    const rates = ratesSnap?.rates ?? USD_BASELINE_RATES;
    const fromRate = rates[fromCode] ?? USD_BASELINE_RATES[fromCode];
    const toRate = rates[toCode] ?? USD_BASELINE_RATES[toCode];
    if (!fromRate || !toRate) return null;
    const cross = toRate / fromRate;
    return {
      value: numericAmount * cross,
      rateText: `1 ${fromCode} = ${formatValue(cross, 4)} ${toCode}`,
    };
  }, [numericAmount, tab, fromCode, toCode, ratesSnap]);

  const options =
    tab === 'currency'
      ? SUPPORTED_CURRENCIES.map((c) => ({ code: c.code, label: `${c.code} — ${c.name} (${c.symbol})` }))
      : unitsFor(tab).map((u) => ({ code: u.code, label: `${u.name} (${u.symbol})` }));

  const swap = () => {
    setFromCode(toCode);
    setToCode(fromCode);
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader
        tool={tool}
        extra={
          tab === 'currency' ? (
            <AeroButton variant="secondary" size="sm" onClick={() => fetchRates('USD')} disabled={loadingRates}>
              <RefreshCw className={`h-3.5 w-3.5 ${loadingRates ? 'animate-spin' : ''}`} />
              Refresh
            </AeroButton>
          ) : undefined
        }
      />

      <div className="flex flex-wrap gap-2">
        <AeroChip label="Length" selected={tab === 'length'} onClick={() => switchTab('length')} />
        <AeroChip label="Weight" selected={tab === 'weight'} onClick={() => switchTab('weight')} />
        <AeroChip label="Temperature" selected={tab === 'temperature'} onClick={() => switchTab('temperature')} />
        <AeroChip label="Currency" selected={tab === 'currency'} onClick={() => switchTab('currency')} />
      </div>

      <div className="grid gap-4 lg:grid-cols-[1.1fr_1fr]">
        <AeroCard className="space-y-4">
          <label className="block space-y-1.5">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Amount</span>
            <input
              type="number"
              inputMode="decimal"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-3 font-mono text-lg font-semibold tabular-nums text-aero-ink focus:border-aero-accent focus:outline-none"
            />
          </label>

          <div className="grid items-end gap-3 sm:grid-cols-[1fr_auto_1fr]">
            <label className="block space-y-1.5">
              <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">From</span>
              <select
                value={fromCode}
                onChange={(e) => setFromCode(e.target.value)}
                className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3 py-2.5 text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
              >
                {options.map((o) => (
                  <option key={o.code} value={o.code}>
                    {o.label}
                  </option>
                ))}
              </select>
            </label>

            <button
              type="button"
              onClick={swap}
              aria-label="Swap units"
              className="flex h-10 w-10 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface-2 text-aero-ink transition-colors hover:border-aero-accent/50"
            >
              <ArrowLeftRight className="h-4 w-4" />
            </button>

            <label className="block space-y-1.5">
              <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">To</span>
              <select
                value={toCode}
                onChange={(e) => setToCode(e.target.value)}
                className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3 py-2.5 text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
              >
                {options.map((o) => (
                  <option key={o.code} value={o.code}>
                    {o.label}
                  </option>
                ))}
              </select>
            </label>
          </div>
        </AeroCard>

        <AeroCard className="flex flex-col justify-between">
          <div>
            <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Converted Result</div>
            <div className="mt-2 break-all font-mono text-4xl font-bold tabular-nums text-aero-ink">
              {computed ? formatValue(computed.value, tab === 'currency' ? 4 : 6) : '—'}
              <span className="ml-2 text-lg font-medium text-aero-muted">{toCode}</span>
            </div>
            {computed && (
              <div className="mt-2 font-mono text-xs text-aero-muted tabular-nums">{computed.rateText}</div>
            )}
            {tab === 'currency' && ratesSnap && (
              <div className="mt-3 text-xs text-aero-muted">
                Source: <span className="font-medium text-aero-ink">{ratesSnap.source}</span>
                {ratesSnap.updatedAtMillis > 0 && (
                  <> · {new Date(ratesSnap.updatedAtMillis).toLocaleTimeString()}</>
                )}
              </div>
            )}
            {rateError && <div className="mt-2 text-xs text-aero-warn">{rateError}</div>}
          </div>

          <div className="mt-5">
            <CopyButton
              text={computed ? formatValue(computed.value, tab === 'currency' ? 4 : 6) : ''}
              label="Copy Value"
            />
          </div>
        </AeroCard>
      </div>

      {/* Quick comparison table */}
      {tab !== 'currency' && Number.isFinite(numericAmount) && (
        <AeroCard className="overflow-hidden p-0">
          <div className="border-b border-aero-divider px-4 py-2.5 font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
            All {tab} equivalents for {amount || '0'} {fromCode}
          </div>
          <div className="grid divide-y divide-aero-divider sm:grid-cols-2 sm:divide-y-0">
            {unitsFor(tab).map((u) => (
              <div
                key={u.code}
                className="flex items-center justify-between border-b border-aero-divider px-4 py-2.5 text-sm last:border-b-0"
              >
                <span className="text-aero-muted">
                  {u.name} ({u.symbol})
                </span>
                <span className="font-mono font-semibold tabular-nums text-aero-ink">
                  {formatValue(convertUnit(tab, numericAmount, fromCode, u.code), 6)}
                </span>
              </div>
            ))}
          </div>
        </AeroCard>
      )}
    </div>
  );
}
