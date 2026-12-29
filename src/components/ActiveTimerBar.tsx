import React from 'react';
import { Hourglass, Pause, Play, Sparkles, Timer } from 'lucide-react';
import {
  formatCountdownTime,
  formatPomodoroTime,
  formatStopwatchTime,
} from '../data/logic/productivity';
import { useAero } from '../state/AeroContext';

interface TimerChip {
  id: 'stopwatch' | 'countdown_timer' | 'pomodoro_timer';
  label: string;
  time: string;
  isRunning: boolean;
  icon: React.ReactNode;
  onToggle: () => void;
}

export function ActiveTimerBar({ className = '' }: { className?: string }) {
  const { view, openTool, stopwatch, countdown, pomodoro } = useAero();
  const currentToolId = view.kind === 'tool' ? view.toolId : null;

  const chips: TimerChip[] = [];

  if (
    currentToolId !== 'stopwatch' &&
    (stopwatch.isRunning || stopwatch.elapsedMs > 0)
  ) {
    chips.push({
      id: 'stopwatch',
      label: 'Stopwatch',
      time: formatStopwatchTime(stopwatch.elapsedMs),
      isRunning: stopwatch.isRunning,
      icon: <Timer className="h-3.5 w-3.5" strokeWidth={1.9} />,
      onToggle: stopwatch.isRunning ? stopwatch.pause : stopwatch.start,
    });
  }

  if (
    currentToolId !== 'countdown_timer' &&
    (countdown.isRunning || countdown.finished || countdown.remainingMs < countdown.configuredMs)
  ) {
    chips.push({
      id: 'countdown_timer',
      label: countdown.finished ? 'Done' : countdown.tag,
      time: formatCountdownTime(countdown.remainingMs),
      isRunning: countdown.isRunning,
      icon: <Hourglass className="h-3.5 w-3.5" strokeWidth={1.9} />,
      onToggle: countdown.finished
        ? countdown.dismissFinished
        : countdown.isRunning
          ? countdown.pause
          : countdown.start,
    });
  }

  if (currentToolId !== 'pomodoro_timer' && pomodoro.hasStarted) {
    const phaseLabel =
      pomodoro.phase === 'focus'
        ? 'Focus'
        : pomodoro.phase === 'short'
          ? 'Short Break'
          : 'Long Break';
    chips.push({
      id: 'pomodoro_timer',
      label: phaseLabel,
      time: formatPomodoroTime(pomodoro.remainingSec),
      isRunning: pomodoro.isRunning,
      icon: <Sparkles className="h-3.5 w-3.5" strokeWidth={1.9} />,
      onToggle: pomodoro.toggle,
    });
  }

  if (chips.length === 0) return null;

  return (
    <div
      className={`flex shrink-0 items-center gap-2 overflow-x-auto border-t border-aero-divider bg-aero-surface px-3 py-2 ${className}`}
    >
      {chips.map((c) => (
        <div
          key={c.id}
          className={`flex shrink-0 items-center gap-2 rounded-xl border px-2.5 py-1.5 transition-colors ${
            c.isRunning
              ? 'border-aero-accent/45 bg-aero-accent/8'
              : 'border-aero-divider bg-aero-surface-2'
          }`}
        >
          <button
            type="button"
            onClick={() => openTool(c.id)}
            className="flex items-center gap-2 text-left"
          >
            <span className={c.isRunning ? 'text-aero-accent' : 'text-aero-muted'}>{c.icon}</span>
            <span className="max-w-[96px] truncate font-mono text-[10px] font-medium uppercase tracking-wider text-aero-muted">
              {c.label}
            </span>
            <span className="font-mono text-xs font-bold tabular-nums text-aero-ink">{c.time}</span>
          </button>
          <button
            type="button"
            onClick={c.onToggle}
            aria-label={c.isRunning ? `Pause ${c.label}` : `Resume ${c.label}`}
            className="flex h-6 w-6 items-center justify-center rounded-lg border border-aero-divider bg-aero-surface text-aero-ink hover:border-aero-accent/50 hover:text-aero-accent"
          >
            {c.isRunning ? <Pause className="h-3 w-3" /> : <Play className="h-3 w-3" />}
          </button>
        </div>
      ))}
    </div>
  );
}
