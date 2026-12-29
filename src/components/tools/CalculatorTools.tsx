import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Delete, History, Trash2, X } from 'lucide-react';
import {
  calculateAgeBreakdown,
  calculatePercentage,
  evaluateArithmeticExpression,
  evaluateForLivePreview,
} from '../../data/logic/calculator';
import { formatValue } from '../../data/logic/unitConverter';
import { STORAGE_KEYS, readJson, writeJson } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToolScreenHeader } from '../AeroUI';

interface CalcHistoryEntry {
  expr: string;
  result: string;
}

export function BasicCalculatorTool() {
  const { haptic, showToast } = useAero();
  const tool = toolById('basic_calculator')!;
  const [expr, setExpr] = useState('');
  const [justEvaluated, setJustEvaluated] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [history, setHistory] = useState<CalcHistoryEntry[]>(() =>
    readJson<CalcHistoryEntry[]>(STORAGE_KEYS.basicCalcHistory, []),
  );
  const exprScrollRef = useRef<HTMLDivElement>(null);
  const resultScrollRef = useRef<HTMLDivElement>(null);

  const preview = useMemo(() => (expr ? evaluateForLivePreview(expr) ?? '' : '0'), [expr]);
  const displayResult = error ? 'Error' : preview || '0';

  // Keep the latest typed characters and least-significant result digits in view
  useEffect(() => {
    if (exprScrollRef.current) {
      exprScrollRef.current.scrollLeft = exprScrollRef.current.scrollWidth;
    }
    if (resultScrollRef.current) {
      resultScrollRef.current.scrollLeft = resultScrollRef.current.scrollWidth;
    }
  }, [expr, displayResult]);

  const resultFontSize = useMemo(() => {
    const len = displayResult.length;
    if (len <= 7) return 'clamp(2rem, min(11vw, 10.5dvh), 3.75rem)';
    if (len <= 10) return 'clamp(1.7rem, min(8.5vw, 8.5dvh), 3.1rem)';
    if (len <= 14) return 'clamp(1.35rem, min(6.4vw, 7dvh), 2.4rem)';
    return 'clamp(1.15rem, min(5vw, 5.5dvh), 1.9rem)';
  }, [displayResult]);

  const exprFontSize = useMemo(() => {
    const len = expr.length;
    if (len <= 18) return 'clamp(0.95rem, min(4.2vw, 4.5dvh), 1.25rem)';
    if (len <= 30) return 'clamp(0.85rem, min(3.5vw, 3.8dvh), 1.08rem)';
    return '0.88rem';
  }, [expr.length]);

  const append = (token: string) => {
    haptic(8);
    setError(null);
    const isOp = ['+', '-', '×', '÷'].includes(token);
    if (justEvaluated && !isOp) {
      setExpr(token === '.' ? '0.' : token);
      setJustEvaluated(false);
      return;
    }
    setJustEvaluated(false);
    setExpr((prev) => {
      if (isOp) {
        if (!prev && token !== '-') return prev;
        if (/[+\-×÷]$/.test(prev)) return prev.slice(0, -1) + token;
        return prev + token;
      }
      if (token === '.') {
        const lastNum = prev.split(/[+\-×÷]/).pop() ?? '';
        if (lastNum.includes('.')) return prev;
        return prev + (lastNum === '' ? '0.' : '.');
      }
      if (token === '%') {
        if (!prev || /[+\-×÷%]$/.test(prev)) return prev;
        return prev + '%';
      }
      return prev + token;
    });
  };

  const evaluate = () => {
    if (!expr.trim()) return;
    try {
      const val = evaluateArithmeticExpression(expr);
      const formatted = formatValue(val, 8);
      const nextHist = [{ expr, result: formatted }, ...history].slice(0, 20);
      setHistory(nextHist);
      writeJson(STORAGE_KEYS.basicCalcHistory, nextHist);
      setExpr(formatted);
      setJustEvaluated(true);
      setError(null);
      haptic(14);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Invalid expression');
      showToast('Invalid expression', 'error');
    }
  };

  const backspace = () => {
    haptic(8);
    setError(null);
    setJustEvaluated(false);
    setExpr((prev) => prev.slice(0, -1));
  };

  const clear = () => {
    haptic(10);
    setError(null);
    setJustEvaluated(false);
    setExpr('');
  };

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return;
      if (/^[0-9.]$/.test(e.key)) append(e.key);
      else if (e.key === '+') append('+');
      else if (e.key === '-') append('-');
      else if (e.key === '*') append('×');
      else if (e.key === '/') {
        e.preventDefault();
        append('÷');
      } else if (e.key === '%') append('%');
      else if (e.key === 'Enter' || e.key === '=') {
        e.preventDefault();
        evaluate();
      } else if (e.key === 'Backspace') backspace();
      else if (e.key === 'Escape') {
        if (historyOpen) setHistoryOpen(false);
        else clear();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  });

  const keys: Array<{ label: string; action: () => void; style: string; aria?: string; isOp?: boolean }> = [
    { label: 'C', action: clear, style: 'bg-aero-surface-2 text-aero-accent' },
    { label: '⌫', action: backspace, style: 'bg-aero-surface-2 text-aero-ink', aria: 'Backspace' },
    { label: '%', action: () => append('%'), style: 'bg-aero-surface-2 text-aero-ink' },
    { label: '÷', action: () => append('÷'), style: 'bg-aero-surface-2 text-aero-ink', isOp: true },

    { label: '7', action: () => append('7'), style: 'bg-aero-surface text-aero-ink' },
    { label: '8', action: () => append('8'), style: 'bg-aero-surface text-aero-ink' },
    { label: '9', action: () => append('9'), style: 'bg-aero-surface text-aero-ink' },
    { label: '×', action: () => append('×'), style: 'bg-aero-surface-2 text-aero-ink', isOp: true },

    { label: '4', action: () => append('4'), style: 'bg-aero-surface text-aero-ink' },
    { label: '5', action: () => append('5'), style: 'bg-aero-surface text-aero-ink' },
    { label: '6', action: () => append('6'), style: 'bg-aero-surface text-aero-ink' },
    { label: '−', action: () => append('-'), style: 'bg-aero-surface-2 text-aero-ink', isOp: true },

    { label: '1', action: () => append('1'), style: 'bg-aero-surface text-aero-ink' },
    { label: '2', action: () => append('2'), style: 'bg-aero-surface text-aero-ink' },
    { label: '3', action: () => append('3'), style: 'bg-aero-surface text-aero-ink' },
    { label: '+', action: () => append('+'), style: 'bg-aero-surface-2 text-aero-ink', isOp: true },

    { label: '00', action: () => append('00'), style: 'bg-aero-surface text-aero-ink' },
    { label: '0', action: () => append('0'), style: 'bg-aero-surface text-aero-ink' },
    { label: '.', action: () => append('.'), style: 'bg-aero-surface text-aero-ink' },
    { label: '=', action: evaluate, style: 'bg-aero-accent text-white border-aero-accent', isOp: true },
  ];

  const clearHistory = () => {
    setHistory([]);
    writeJson(STORAGE_KEYS.basicCalcHistory, []);
  };

  const reuseHistory = (result: string) => {
    setExpr(result);
    setJustEvaluated(false);
    setError(null);
    setHistoryOpen(false);
  };

  const historyList =
    history.length === 0 ? (
      <p className="py-8 text-center text-sm text-aero-muted">
        Evaluated expressions appear here. Tap any entry to reuse its result.
      </p>
    ) : (
      <div className="divide-y divide-aero-divider overflow-y-auto">
        {history.map((h, i) => (
          <button
            key={`${h.expr}-${i}`}
            type="button"
            onClick={() => reuseHistory(h.result)}
            className="flex w-full items-center justify-between gap-3 py-2.5 text-left hover:text-aero-accent"
          >
            <span className="truncate font-mono text-xs text-aero-muted">{h.expr}</span>
            <span className="shrink-0 font-mono text-sm font-semibold tabular-nums text-aero-ink">
              = {h.result}
            </span>
          </button>
        ))}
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
              onClick={() => setHistoryOpen(true)}
              aria-label="Open tape history"
              className="relative flex h-10 w-10 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface text-aero-muted transition-colors hover:border-aero-accent/50 hover:text-aero-ink lg:hidden"
            >
              <History className="h-4 w-4" strokeWidth={1.8} />
              {history.length > 0 && (
                <span className="absolute right-1.5 top-1.5 h-1.5 w-1.5 rounded-full bg-aero-accent" />
              )}
            </button>
          }
        />
      </div>

      {/* Main full-screen workspace: stacked on portrait, side-by-side on short landscape phones and desktop */}
      <div className="flex min-h-0 w-full flex-1 flex-col gap-3 sm:items-center lg:grid lg:grid-cols-[minmax(0,520px)_1fr] lg:items-stretch lg:gap-5">
        <div className="flex min-h-0 w-full flex-1 flex-col gap-3 sm:max-w-[540px] [@media(orientation:landscape)_and_(max-height:560px)]:max-w-none [@media(orientation:landscape)_and_(max-height:560px)]:flex-row [@media(orientation:landscape)_and_(max-height:560px)]:gap-3">
          {/* Flexible Display Area */}
          <AeroCard className="flex min-h-[112px] flex-[1_1_0%] flex-col justify-end p-4 sm:p-5 [@media(orientation:landscape)_and_(max-height:560px)]:min-h-0 [@media(orientation:landscape)_and_(max-height:560px)]:flex-[0.9_1_0%]">
            <div
              ref={exprScrollRef}
              className="flex min-h-[1.6em] w-full items-center justify-end overflow-x-auto whitespace-nowrap font-mono text-aero-muted tabular-nums"
              style={{ fontSize: exprFontSize }}
            >
              {expr || '\u00A0'}
            </div>
            <div className="mt-1.5 flex w-full min-w-0 items-end justify-between gap-3">
              <div className="shrink-0">
                <CopyButton text={preview || expr || '0'} label="Copy" />
              </div>
              <div
                ref={resultScrollRef}
                className="min-w-0 flex-1 overflow-x-auto whitespace-nowrap text-right font-mono font-bold leading-none tracking-tight text-aero-ink tabular-nums"
                style={{ fontSize: resultFontSize }}
              >
                {displayResult}
              </div>
            </div>
            {error && <div className="mt-2 text-right text-xs text-aero-accent">{error}</div>}
          </AeroCard>

          {/* Proportional 4x5 Keypad filling remaining height cleanly */}
          <div className="grid min-h-[240px] w-full flex-[2.3_1_0%] grid-cols-4 grid-rows-5 gap-[clamp(8px,2.2vw,12px)] sm:max-h-[min(60dvh,540px)] [@media(orientation:landscape)_and_(max-height:560px)]:min-h-0 [@media(orientation:landscape)_and_(max-height:560px)]:max-h-none [@media(orientation:landscape)_and_(max-height:560px)]:flex-[1.35_1_0%] [@media(orientation:landscape)_and_(max-height:560px)]:gap-2">
            {keys.map((k) => (
              <button
                key={k.label}
                type="button"
                aria-label={k.aria ?? k.label}
                onClick={k.action}
                className={`flex h-full min-h-[42px] w-full touch-manipulation select-none items-center justify-center rounded-2xl border border-aero-divider font-mono font-semibold transition-transform active:scale-[0.97] ${k.style} ${
                  k.isOp
                    ? 'text-[clamp(1.25rem,5.4vw,1.65rem)] [@media(orientation:landscape)_and_(max-height:560px)]:text-lg'
                    : 'text-[clamp(1.05rem,4.6vw,1.45rem)] [@media(orientation:landscape)_and_(max-height:560px)]:text-base'
                }`}
              >
                {k.label === '⌫' ? (
                  <Delete className="h-[clamp(18px,5vw,24px)] w-[clamp(18px,5vw,24px)]" />
                ) : (
                  k.label
                )}
              </button>
            ))}
          </div>
        </div>

        {/* Desktop Tape History Panel */}
        <AeroCard className="hidden min-h-0 flex-col overflow-hidden lg:flex">
          <div className="mb-3 flex shrink-0 items-center justify-between border-b border-aero-divider pb-2.5">
            <span className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
              Tape History ({history.length})
            </span>
            {history.length > 0 && (
              <button
                type="button"
                onClick={clearHistory}
                className="flex items-center gap-1 font-mono text-xs text-aero-muted hover:text-aero-accent"
              >
                <Trash2 className="h-3.5 w-3.5" /> Clear
              </button>
            )}
          </div>
          <div className="min-h-0 flex-1 overflow-y-auto">{historyList}</div>
        </AeroCard>
      </div>

      {/* Mobile / Tablet Tape History Sheet */}
      {historyOpen && (
        <div
          className="fixed inset-0 z-50 flex items-end justify-center bg-black/50 p-0 sm:items-center sm:p-4 lg:hidden"
          onClick={() => setHistoryOpen(false)}
        >
          <div
            className="aero-safe-bottom flex max-h-[75dvh] w-full max-w-md flex-col rounded-t-2xl border border-aero-divider bg-aero-surface p-4 sm:rounded-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mb-3 flex shrink-0 items-center justify-between border-b border-aero-divider pb-2.5">
              <span className="font-mono text-xs font-semibold uppercase tracking-[0.08em] text-aero-muted">
                Tape History ({history.length})
              </span>
              <div className="flex items-center gap-3">
                {history.length > 0 && (
                  <button
                    type="button"
                    onClick={clearHistory}
                    className="flex items-center gap-1 font-mono text-xs text-aero-muted hover:text-aero-accent"
                  >
                    <Trash2 className="h-3.5 w-3.5" /> Clear
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => setHistoryOpen(false)}
                  aria-label="Close tape history"
                  className="flex h-8 w-8 items-center justify-center rounded-lg border border-aero-divider text-aero-muted hover:text-aero-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>
            <div className="min-h-0 flex-1 overflow-y-auto">{historyList}</div>
          </div>
        </div>
      )}
    </div>
  );
}

export function ScientificCalculatorTool() {
  const { isDark, themePrefs } = useAero();
  const tool = toolById('scientific_calculator')!;
  const iframeRef = useRef<HTMLIFrameElement>(null);

  const syncHostConfig = () => {
    const win = iframeRef.current?.contentWindow as
      | (Window & { applyAeroHostConfig?: (cfg: Record<string, unknown>) => void })
      | null;
    if (!win?.applyAeroHostConfig) return;
    win.applyAeroHostConfig({
      darkTheme: isDark,
      embedded: true,
      reducedMotion: themePrefs.reducedMotion,
      hapticsEnabled: themePrefs.hapticFeedback,
      appVersion: '1.0.0',
      appLanguage: 'en',
      bg: isDark ? '#101010' : '#F5F5F5',
      chassis: isDark ? '#1A1A1A' : '#FFFFFF',
      chassisBorder: isDark ? '#303030' : '#E5E5E5',
      accent: isDark ? '#E53935' : '#D71920',
      onAccent: '#FFFFFF',
    });
  };

  useEffect(() => {
    syncHostConfig();
  }, [isDark, themePrefs.reducedMotion, themePrefs.hapticFeedback]);

  return (
    <div className="flex h-full min-h-0 w-full flex-1 flex-col overflow-hidden">
      <div className="shrink-0 [&>div]:mb-3 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:mb-2 [@media(orientation:landscape)_and_(max-height:560px)]:[&>div]:pb-2">
        <ToolScreenHeader tool={tool} />
      </div>
      <div className="flex min-h-0 w-full flex-1 items-stretch justify-center overflow-hidden rounded-2xl border border-aero-divider bg-aero-surface p-1.5 sm:p-3">
        <iframe
          ref={iframeRef}
          src="/calculator.html"
          title="AeroSci Scientific Calculator"
          onLoad={syncHostConfig}
          className="h-full min-h-0 w-full max-w-[540px] flex-1 rounded-xl border-0 bg-transparent [@media(orientation:landscape)_and_(max-height:560px)]:max-w-none"
        />
      </div>
    </div>
  );
}

export function PercentageCalculatorTool() {
  const tool = toolById('percentage_calculator')!;
  const [mode, setMode] = useState<0 | 1 | 2>(0);
  const [valA, setValA] = useState('20');
  const [valB, setValB] = useState('150');

  const outcome = useMemo(() => calculatePercentage(mode, valA, valB), [mode, valA, valB]);

  const labels =
    mode === 0
      ? ['Percentage (%)', 'Of Value']
      : mode === 1
        ? ['Part (X)', 'Whole (Y)']
        : ['Initial Value', 'New Value'];

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />

      <div className="flex flex-wrap gap-2">
        <AeroChip label="X% of Y" selected={mode === 0} onClick={() => setMode(0)} />
        <AeroChip label="X is what % of Y" selected={mode === 1} onClick={() => setMode(1)} />
        <AeroChip label="% Change (X → Y)" selected={mode === 2} onClick={() => setMode(2)} />
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <AeroCard className="space-y-4">
          <label className="block space-y-1.5">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">{labels[0]}</span>
            <input
              type="number"
              inputMode="decimal"
              value={valA}
              onChange={(e) => setValA(e.target.value)}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-base tabular-nums text-aero-ink focus:border-aero-accent focus:outline-none"
            />
          </label>
          <label className="block space-y-1.5">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">{labels[1]}</span>
            <input
              type="number"
              inputMode="decimal"
              value={valB}
              onChange={(e) => setValB(e.target.value)}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-base tabular-nums text-aero-ink focus:border-aero-accent focus:outline-none"
            />
          </label>
          <div className="flex gap-2">
            <AeroButton
              variant="secondary"
              size="sm"
              onClick={() => {
                setValA(valB);
                setValB(valA);
              }}
            >
              Swap
            </AeroButton>
            <AeroButton
              variant="ghost"
              size="sm"
              onClick={() => {
                setValA('');
                setValB('');
              }}
            >
              Clear
            </AeroButton>
          </div>
        </AeroCard>

        <AeroCard className="flex flex-col justify-between">
          <div>
            <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">
              {outcome.answerLabel}
            </div>
            <div className="mt-2 font-mono text-4xl font-bold tabular-nums text-aero-ink">
              {outcome.answerValue}
            </div>
            <p className={`mt-2 text-sm ${outcome.errorMessage ? 'text-aero-accent' : 'text-aero-muted'}`}>
              {outcome.summary}
            </p>
          </div>
          <div className="mt-5">
            <CopyButton text={outcome.answerValue === '—' ? '' : outcome.answerValue} label="Copy Result" />
          </div>
        </AeroCard>
      </div>
    </div>
  );
}

export function AgeCalculatorTool() {
  const tool = toolById('age_calculator')!;
  const [dob, setDob] = useState('1998-06-15');

  const breakdown = useMemo(() => {
    const parts = dob.split('-').map(Number);
    if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) return null;
    return calculateAgeBreakdown(parts[0], parts[1], parts[2]);
  }, [dob]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />

      <div className="grid gap-4 md:grid-cols-2">
        <AeroCard className="space-y-4">
          <label className="block space-y-1.5">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Date of Birth</span>
            <input
              type="date"
              value={dob}
              max={new Date().toISOString().split('T')[0]}
              onChange={(e) => setDob(e.target.value)}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-base text-aero-ink focus:border-aero-accent focus:outline-none"
            />
          </label>
          <p className="text-xs text-aero-muted">
            Select any valid past date (from 1900 onward) to compute your exact age and next birthday countdown.
          </p>
        </AeroCard>

        <AeroCard>
          {breakdown ? (
            <div className="space-y-4">
              <div className="grid grid-cols-3 gap-3 border-b border-aero-divider pb-4">
                <div>
                  <div className="font-mono text-3xl font-bold tabular-nums text-aero-ink">{breakdown.years}</div>
                  <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Years</div>
                </div>
                <div>
                  <div className="font-mono text-3xl font-bold tabular-nums text-aero-ink">{breakdown.months}</div>
                  <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Months</div>
                </div>
                <div>
                  <div className="font-mono text-3xl font-bold tabular-nums text-aero-ink">{breakdown.days}</div>
                  <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Days</div>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3 text-sm">
                <div>
                  <div className="text-xs text-aero-muted">Total Days Lived</div>
                  <div className="font-mono text-lg font-semibold tabular-nums text-aero-ink">
                    {breakdown.totalDays.toLocaleString()}
                  </div>
                </div>
                <div>
                  <div className="text-xs text-aero-muted">Next Birthday In</div>
                  <div className="font-mono text-lg font-semibold tabular-nums text-aero-accent">
                    {breakdown.daysUntilNextBirthday === 0
                      ? 'Today'
                      : `${breakdown.daysUntilNextBirthday} days`}
                  </div>
                </div>
              </div>
            </div>
          ) : (
            <p className="py-6 text-sm text-aero-accent">Choose a valid date of birth on or before today.</p>
          )}
        </AeroCard>
      </div>
    </div>
  );
}
