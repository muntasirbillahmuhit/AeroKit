import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import {
  DEFAULT_THEME_PREFS,
  loadFavorites,
  loadRecents,
  loadThemePrefs,
  saveFavorites,
  saveRecents,
  saveThemePrefs,
  triggerHaptic,
} from '../data/storage';
import { toolById } from '../data/toolRegistry';
import { playChimeTone } from '../data/logic/productivity';
import type { AppView, RecentToolEntry, StopwatchLap, ThemeMode, ThemePreferences } from '../data/types';

export interface StopwatchState {
  isRunning: boolean;
  elapsedMs: number;
  laps: StopwatchLap[];
  start: () => void;
  pause: () => void;
  reset: () => void;
  lap: () => void;
}

export interface CountdownState {
  isRunning: boolean;
  configuredMs: number;
  remainingMs: number;
  tag: string;
  finished: boolean;
  endWallClockMs: number;
  setDuration: (ms: number) => void;
  setTag: (tag: string) => void;
  start: () => void;
  pause: () => void;
  reset: () => void;
  dismissFinished: () => void;
}

export type PomodoroPhase = 'focus' | 'short' | 'long';

export const POMODORO_DURATIONS: Record<PomodoroPhase, number> = {
  focus: 25 * 60,
  short: 5 * 60,
  long: 15 * 60,
};

export interface PomodoroState {
  phase: PomodoroPhase;
  isRunning: boolean;
  remainingSec: number;
  sessions: number;
  hasStarted: boolean;
  start: () => void;
  pause: () => void;
  toggle: () => void;
  reset: () => void;
  switchPhase: (phase: PomodoroPhase) => void;
}

interface AeroContextValue {
  view: AppView;
  canGoBack: boolean;
  navigateTab: (tab: 'home' | 'explore' | 'favorites' | 'history' | 'settings') => void;
  openCategory: (categoryId: string) => void;
  openSettingsSection: (section: 'appearance' | 'general' | 'tools' | 'storage' | 'about') => void;
  openTool: (toolId: string, initialTab?: string) => void;
  goBack: () => void;

  themePrefs: ThemePreferences;
  isDark: boolean;
  setThemeMode: (mode: ThemeMode) => void;
  setHapticFeedback: (enabled: boolean) => void;
  setReducedMotion: (enabled: boolean) => void;
  haptic: (pattern?: number | number[]) => void;

  favoriteIds: string[];
  toggleFavorite: (toolId: string) => void;
  removeFavorite: (toolId: string) => void;
  clearFavorites: () => void;

  recentEntries: RecentToolEntry[];
  removeRecent: (toolId: string) => void;
  clearRecents: () => void;
  refreshPersistedState: () => void;

  activeToolIds: Set<string>;
  stopwatch: StopwatchState;
  countdown: CountdownState;
  pomodoro: PomodoroState;

  showToast: (message: string, tone?: 'default' | 'ok' | 'error') => void;
  copyText: (text: string, label?: string) => Promise<void>;
}

const AeroContext = createContext<AeroContextValue | null>(null);

export function AeroProvider({ children }: { children: React.ReactNode }) {
  const [themePrefs, setThemePrefs] = useState<ThemePreferences>(() => loadThemePrefs());
  const [systemDark, setSystemDark] = useState(() =>
    typeof window !== 'undefined' && window.matchMedia('(prefers-color-scheme: dark)').matches,
  );
  const [favoriteIds, setFavoriteIds] = useState<string[]>(() => loadFavorites());
  const [recentEntries, setRecentEntries] = useState<RecentToolEntry[]>(() => loadRecents());
  const [view, setView] = useState<AppView>({ kind: 'tab', tab: 'home' });
  const [stack, setStack] = useState<AppView[]>([]);
  const [toast, setToast] = useState<{ message: string; tone: 'default' | 'ok' | 'error' } | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  // System color scheme listener
  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handler = (e: MediaQueryListEvent) => setSystemDark(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);

  const isDark =
    themePrefs.themeMode === 'dark' || (themePrefs.themeMode === 'system' && systemDark);

  useEffect(() => {
    const root = document.documentElement;
    root.classList.toggle('dark', isDark);
    root.classList.toggle('reduced-motion', themePrefs.reducedMotion);
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute('content', isDark ? '#101010' : '#F5F5F5');
    }
  }, [isDark, themePrefs.reducedMotion]);

  const showToast = useCallback((message: string, tone: 'default' | 'ok' | 'error' = 'default') => {
    setToast({ message, tone });
    if (toastTimerRef.current) window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToast(null), 2400);
  }, []);

  const haptic = useCallback(
    (pattern: number | number[] = 12) => {
      triggerHaptic(themePrefs.hapticFeedback, pattern);
    },
    [themePrefs.hapticFeedback],
  );

  const copyText = useCallback(
    async (text: string, label = 'Copied to clipboard') => {
      try {
        await navigator.clipboard.writeText(text);
        haptic(10);
        showToast(label, 'ok');
      } catch {
        // Fallback textarea copy
        try {
          const ta = document.createElement('textarea');
          ta.value = text;
          ta.style.position = 'fixed';
          ta.style.opacity = '0';
          document.body.appendChild(ta);
          ta.select();
          document.execCommand('copy');
          ta.remove();
          haptic(10);
          showToast(label, 'ok');
        } catch {
          showToast('Unable to copy text', 'error');
        }
      }
    },
    [haptic, showToast],
  );

  // Theme setters
  const setThemeMode = useCallback((mode: ThemeMode) => {
    setThemePrefs((prev) => {
      const next = { ...prev, themeMode: mode };
      saveThemePrefs(next);
      return next;
    });
  }, []);

  const setHapticFeedback = useCallback((enabled: boolean) => {
    setThemePrefs((prev) => {
      const next = { ...prev, hapticFeedback: enabled };
      saveThemePrefs(next);
      return next;
    });
  }, []);

  const setReducedMotion = useCallback((enabled: boolean) => {
    setThemePrefs((prev) => {
      const next = { ...prev, reducedMotion: enabled };
      saveThemePrefs(next);
      return next;
    });
  }, []);

  // Favorites
  const toggleFavorite = useCallback(
    (toolId: string) => {
      if (!toolById(toolId)) return;
      haptic(10);
      setFavoriteIds((prev) => {
        const exists = prev.includes(toolId);
        const next = exists ? prev.filter((id) => id !== toolId) : [toolId, ...prev];
        saveFavorites(next);
        showToast(exists ? 'Removed from favorites' : 'Pinned to favorites');
        return next;
      });
    },
    [haptic, showToast],
  );

  const removeFavorite = useCallback((toolId: string) => {
    setFavoriteIds((prev) => {
      const next = prev.filter((id) => id !== toolId);
      saveFavorites(next);
      return next;
    });
  }, []);

  const clearFavorites = useCallback(() => {
    saveFavorites([]);
    setFavoriteIds([]);
    showToast('Favorites cleared');
  }, [showToast]);

  // Recents
  const recordToolOpened = useCallback((toolId: string) => {
    if (!toolById(toolId)) return;
    setRecentEntries((prev) => {
      const existing = prev.find((e) => e.toolId === toolId);
      const next: RecentToolEntry[] = [
        { toolId, timestampMillis: Date.now(), openCount: (existing?.openCount ?? 0) + 1 },
        ...prev.filter((e) => e.toolId !== toolId),
      ].slice(0, 40);
      saveRecents(next);
      return next;
    });
  }, []);

  const removeRecent = useCallback((toolId: string) => {
    setRecentEntries((prev) => {
      const next = prev.filter((e) => e.toolId !== toolId);
      saveRecents(next);
      return next;
    });
  }, []);

  const clearRecents = useCallback(() => {
    saveRecents([]);
    setRecentEntries([]);
    showToast('History cleared');
  }, [showToast]);

  const refreshPersistedState = useCallback(() => {
    setThemePrefs(loadThemePrefs() ?? DEFAULT_THEME_PREFS);
    setFavoriteIds(loadFavorites());
    setRecentEntries(loadRecents());
  }, []);

  // Navigation
  const navigateTab = useCallback((tab: 'home' | 'explore' | 'favorites' | 'history' | 'settings') => {
    setStack([]);
    setView({ kind: 'tab', tab });
  }, []);

  const openCategory = useCallback((categoryId: string) => {
    setStack((s) => [...s, view]);
    setView({ kind: 'category', categoryId });
  }, [view]);

  const openSettingsSection = useCallback((section: 'appearance' | 'general' | 'tools' | 'storage' | 'about') => {
    setStack((s) => [...s, view]);
    setView({ kind: 'settings-sub', section });
  }, [view]);

  const openTool = useCallback(
    (toolId: string, initialTab?: string) => {
      const tool = toolById(toolId);
      if (!tool) return;
      recordToolOpened(toolId);
      setStack((s) => [...s, view]);
      setView({ kind: 'tool', toolId, initialTab: initialTab ?? tool.initialTab });
    },
    [recordToolOpened, view],
  );

  const goBack = useCallback(() => {
    setStack((prev) => {
      if (prev.length === 0) {
        setView({ kind: 'tab', tab: 'home' });
        return prev;
      }
      const nextView = prev[prev.length - 1];
      setView(nextView);
      return prev.slice(0, -1);
    });
  }, []);

  // Scroll to top on view change
  useEffect(() => {
    const main = document.getElementById('aero-main-scroll');
    if (main) main.scrollTop = 0;
  }, [view]);

  // Persistent Stopwatch Engine
  const [swRunning, setSwRunning] = useState(false);
  const [swElapsed, setSwElapsed] = useState(0);
  const [swLaps, setSwLaps] = useState<StopwatchLap[]>([]);
  const swBaseRef = useRef(0);
  const swStartRef = useRef(0);

  useEffect(() => {
    if (!swRunning) return;
    let raf = 0;
    const tick = () => {
      setSwElapsed(swBaseRef.current + (performance.now() - swStartRef.current));
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [swRunning]);

  const stopwatch = useMemo<StopwatchState>(
    () => ({
      isRunning: swRunning,
      elapsedMs: swElapsed,
      laps: swLaps,
      start: () => {
        if (swRunning) return;
        swStartRef.current = performance.now();
        setSwRunning(true);
        haptic(14);
      },
      pause: () => {
        if (!swRunning) return;
        swBaseRef.current = swBaseRef.current + (performance.now() - swStartRef.current);
        setSwElapsed(swBaseRef.current);
        setSwRunning(false);
        haptic(10);
      },
      reset: () => {
        swBaseRef.current = 0;
        swStartRef.current = 0;
        setSwRunning(false);
        setSwElapsed(0);
        setSwLaps([]);
        haptic(12);
      },
      lap: () => {
        const total = swRunning ? swBaseRef.current + (performance.now() - swStartRef.current) : swElapsed;
        if (total <= 0) return;
        setSwLaps((prev) => {
          const lastTotal = prev[0]?.totalElapsedMs ?? 0;
          return [
            { lapNumber: prev.length + 1, lapDurationMs: Math.max(0, total - lastTotal), totalElapsedMs: total },
            ...prev,
          ];
        });
        haptic(10);
      },
    }),
    [swRunning, swElapsed, swLaps, haptic],
  );

  // Persistent Countdown Timer Engine
  const [cdRunning, setCdRunning] = useState(false);
  const [cdConfiguredMs, setCdConfiguredMs] = useState(5 * 60_000);
  const [cdRemainingMs, setCdRemainingMs] = useState(5 * 60_000);
  const [cdTag, setCdTag] = useState('Countdown Timer');
  const [cdFinished, setCdFinished] = useState(false);
  const [cdEndWallClock, setCdEndWallClock] = useState(0);

  useEffect(() => {
    if (!cdRunning) return;
    const id = window.setInterval(() => {
      const rem = cdEndWallClock - Date.now();
      if (rem <= 0) {
        setCdRemainingMs(0);
        setCdRunning(false);
        setCdFinished(true);
        playChimeTone(3);
        haptic([120, 80, 120, 80, 180]);
        showToast(`${cdTag} finished`, 'ok');
      } else {
        setCdRemainingMs(rem);
      }
    }, 100);
    return () => window.clearInterval(id);
  }, [cdRunning, cdEndWallClock, cdTag, haptic, showToast]);

  const countdown = useMemo<CountdownState>(
    () => ({
      isRunning: cdRunning,
      configuredMs: cdConfiguredMs,
      remainingMs: cdRemainingMs,
      tag: cdTag,
      finished: cdFinished,
      endWallClockMs: cdEndWallClock,
      setDuration: (ms: number) => {
        const safe = Math.max(1000, ms);
        setCdRunning(false);
        setCdFinished(false);
        setCdConfiguredMs(safe);
        setCdRemainingMs(safe);
        setCdEndWallClock(0);
      },
      setTag: (tag: string) => setCdTag(tag),
      start: () => {
        const base = cdRemainingMs > 0 ? cdRemainingMs : cdConfiguredMs;
        if (base <= 0) return;
        setCdFinished(false);
        setCdRemainingMs(base);
        setCdEndWallClock(Date.now() + base);
        setCdRunning(true);
        haptic(14);
      },
      pause: () => {
        if (!cdRunning) return;
        const rem = Math.max(0, cdEndWallClock - Date.now());
        setCdRemainingMs(rem);
        setCdRunning(false);
        haptic(10);
      },
      reset: () => {
        setCdRunning(false);
        setCdFinished(false);
        setCdRemainingMs(cdConfiguredMs);
        setCdEndWallClock(0);
        haptic(12);
      },
      dismissFinished: () => {
        setCdFinished(false);
        setCdRemainingMs(cdConfiguredMs);
      },
    }),
    [cdRunning, cdConfiguredMs, cdRemainingMs, cdTag, cdFinished, cdEndWallClock, haptic],
  );

  // Persistent Pomodoro Timer Engine
  const [pmPhase, setPmPhase] = useState<PomodoroPhase>('focus');
  const [pmRunning, setPmRunning] = useState(false);
  const [pmRemaining, setPmRemaining] = useState(POMODORO_DURATIONS.focus);
  const [pmSessions, setPmSessions] = useState(0);
  const [pmEndWallClock, setPmEndWallClock] = useState(0);

  useEffect(() => {
    if (!pmRunning) return;
    const id = window.setInterval(() => {
      const remSec = Math.max(0, Math.ceil((pmEndWallClock - Date.now()) / 1000));
      if (remSec <= 0) {
        setPmRemaining(0);
        setPmRunning(false);
        playChimeTone(3);
        haptic([100, 60, 100]);
        if (pmPhase === 'focus') {
          setPmSessions((s) => s + 1);
          showToast('Focus session complete — take a break', 'ok');
        } else {
          showToast('Break finished — ready to focus', 'ok');
        }
      } else {
        setPmRemaining(remSec);
      }
    }, 250);
    return () => window.clearInterval(id);
  }, [pmRunning, pmEndWallClock, pmPhase, haptic, showToast]);

  const pomodoro = useMemo<PomodoroState>(
    () => ({
      phase: pmPhase,
      isRunning: pmRunning,
      remainingSec: pmRemaining,
      sessions: pmSessions,
      hasStarted: pmRunning || pmRemaining < POMODORO_DURATIONS[pmPhase],
      start: () => {
        const baseSec = pmRemaining > 0 ? pmRemaining : POMODORO_DURATIONS[pmPhase];
        setPmRemaining(baseSec);
        setPmEndWallClock(Date.now() + baseSec * 1000);
        setPmRunning(true);
        haptic(14);
      },
      pause: () => {
        if (!pmRunning) return;
        const remSec = Math.max(0, Math.ceil((pmEndWallClock - Date.now()) / 1000));
        setPmRemaining(remSec);
        setPmRunning(false);
        haptic(10);
      },
      toggle: () => {
        if (pmRunning) {
          const remSec = Math.max(0, Math.ceil((pmEndWallClock - Date.now()) / 1000));
          setPmRemaining(remSec);
          setPmRunning(false);
          haptic(10);
        } else {
          const baseSec = pmRemaining > 0 ? pmRemaining : POMODORO_DURATIONS[pmPhase];
          setPmRemaining(baseSec);
          setPmEndWallClock(Date.now() + baseSec * 1000);
          setPmRunning(true);
          haptic(14);
        }
      },
      reset: () => {
        setPmRunning(false);
        setPmRemaining(POMODORO_DURATIONS[pmPhase]);
        setPmEndWallClock(0);
        haptic(10);
      },
      switchPhase: (next: PomodoroPhase) => {
        setPmRunning(false);
        setPmPhase(next);
        setPmRemaining(POMODORO_DURATIONS[next]);
        setPmEndWallClock(0);
        haptic(8);
      },
    }),
    [pmPhase, pmRunning, pmRemaining, pmSessions, pmEndWallClock, haptic],
  );

  const activeToolIds = useMemo(() => {
    const s = new Set<string>();
    if (swRunning) s.add('stopwatch');
    if (cdRunning) s.add('countdown_timer');
    if (pmRunning) s.add('pomodoro_timer');
    return s;
  }, [swRunning, cdRunning, pmRunning]);

  const value = useMemo<AeroContextValue>(
    () => ({
      view,
      canGoBack: stack.length > 0,
      navigateTab,
      openCategory,
      openSettingsSection,
      openTool,
      goBack,
      themePrefs,
      isDark,
      setThemeMode,
      setHapticFeedback,
      setReducedMotion,
      haptic,
      favoriteIds,
      toggleFavorite,
      removeFavorite,
      clearFavorites,
      recentEntries,
      removeRecent,
      clearRecents,
      refreshPersistedState,
      activeToolIds,
      stopwatch,
      countdown,
      pomodoro,
      showToast,
      copyText,
    }),
    [
      view,
      stack.length,
      navigateTab,
      openCategory,
      openSettingsSection,
      openTool,
      goBack,
      themePrefs,
      isDark,
      setThemeMode,
      setHapticFeedback,
      setReducedMotion,
      haptic,
      favoriteIds,
      toggleFavorite,
      removeFavorite,
      clearFavorites,
      recentEntries,
      removeRecent,
      clearRecents,
      refreshPersistedState,
      activeToolIds,
      stopwatch,
      countdown,
      pomodoro,
      showToast,
      copyText,
    ],
  );

  return (
    <AeroContext.Provider value={value}>
      {children}
      {toast && (
        <div className="pointer-events-none fixed bottom-20 left-1/2 z-50 -translate-x-1/2 md:bottom-6">
          <div
            className={`rounded-xl border px-4 py-2 font-mono text-xs font-medium tracking-wide transition-opacity ${
              toast.tone === 'error'
                ? 'border-aero-accent bg-aero-accent text-white'
                : toast.tone === 'ok'
                  ? 'border-aero-ok/40 bg-aero-surface text-aero-ink'
                  : 'border-aero-divider bg-aero-surface text-aero-ink'
            }`}
          >
            {toast.message}
          </div>
        </div>
      )}
    </AeroContext.Provider>
  );
}

export function useAero(): AeroContextValue {
  const ctx = useContext(AeroContext);
  if (!ctx) throw new Error('useAero must be used within AeroProvider');
  return ctx;
}
