import React from 'react';
import {
  Clock,
  Compass,
  Home,
  Moon,
  Settings,
  Star,
  Sun,
  Wrench,
} from 'lucide-react';
import { CATEGORIES, TOOLS, toolsForCategory } from '../data/toolRegistry';
import { useAero } from '../state/AeroContext';
import { getCategoryIcon } from './AeroIcons';
import { ActiveTimerBar } from './ActiveTimerBar';
import { OfflineBanner, PWAInstallButton } from './PWAUI';

const FULLSCREEN_TOOL_IDS = new Set([
  'basic_calculator',
  'scientific_calculator',
  'stopwatch',
  'countdown_timer',
  'pomodoro_timer',
]);

const NAV_ITEMS: Array<{
  id: 'home' | 'explore' | 'favorites' | 'history' | 'settings';
  label: string;
  icon: (active: boolean) => React.ReactNode;
}> = [
  { id: 'home', label: 'Home', icon: (a) => <Home className="h-[19px] w-[19px]" strokeWidth={a ? 2.2 : 1.7} /> },
  { id: 'explore', label: 'Explore', icon: (a) => <Compass className="h-[19px] w-[19px]" strokeWidth={a ? 2.2 : 1.7} /> },
  { id: 'favorites', label: 'Favorites', icon: (a) => <Star className="h-[19px] w-[19px]" strokeWidth={a ? 2.2 : 1.7} fill={a ? 'currentColor' : 'none'} /> },
  { id: 'history', label: 'History', icon: (a) => <Clock className="h-[19px] w-[19px]" strokeWidth={a ? 2.2 : 1.7} /> },
  { id: 'settings', label: 'Settings', icon: (a) => <Settings className="h-[19px] w-[19px]" strokeWidth={a ? 2.2 : 1.7} /> },
];

export function AppShell({ children }: { children: React.ReactNode }) {
  const { view, navigateTab, openCategory, isDark, setThemeMode, activeToolIds, favoriteIds } = useAero();

  const activeTab = view.kind === 'tab' ? view.tab : view.kind === 'settings-sub' ? 'settings' : null;
  const activeCatId = view.kind === 'category' ? view.categoryId : null;
  const isFullScreenTool = view.kind === 'tool' && FULLSCREEN_TOOL_IDS.has(view.toolId);

  return (
    <div className="flex h-full w-full overflow-hidden bg-aero-bg text-aero-ink">
      {/* Desktop Sidebar */}
      <aside
        className={`hidden h-full w-[256px] shrink-0 flex-col border-r border-aero-divider bg-aero-surface md:flex ${
          isFullScreenTool ? '[@media(orientation:landscape)_and_(max-height:560px)]:hidden' : ''
        }`}
      >
        <div className="flex items-center justify-between gap-3 border-b border-aero-divider px-5 py-4">
          <button
            type="button"
            onClick={() => navigateTab('home')}
            className="flex items-center gap-2.5 text-left"
          >
            <div className="flex h-8 w-8 items-center justify-center rounded-lg border border-aero-divider bg-aero-surface-2 text-aero-ink">
              <Wrench className="h-4 w-4" strokeWidth={1.9} />
            </div>
            <div className="flex items-center gap-1.5">
              <span className="font-dot text-lg font-bold tracking-wide text-aero-ink">AeroKit</span>
              <span className="h-1.5 w-1.5 rounded-full bg-aero-accent" />
            </div>
          </button>
          <button
            type="button"
            onClick={() => setThemeMode(isDark ? 'light' : 'dark')}
            aria-label={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
            className="flex h-8 w-8 items-center justify-center rounded-lg border border-aero-divider bg-aero-bg text-aero-muted transition-colors hover:text-aero-ink"
          >
            {isDark ? <Sun className="h-3.5 w-3.5" /> : <Moon className="h-3.5 w-3.5" />}
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-4">
          <div className="space-y-0.5">
            {NAV_ITEMS.map((item) => {
              const selected = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigateTab(item.id)}
                  className={`flex w-full items-center justify-between rounded-xl px-3 py-2.5 text-sm font-medium transition-colors ${
                    selected
                      ? 'bg-aero-surface-2 text-aero-ink'
                      : 'text-aero-muted hover:bg-aero-surface-2/60 hover:text-aero-ink'
                  }`}
                >
                  <span className="flex items-center gap-2.5">
                    {item.icon(selected)}
                    <span>{item.label}</span>
                  </span>
                  {item.id === 'favorites' && favoriteIds.length > 0 && (
                    <span className="font-mono text-[11px] tabular-nums text-aero-muted">
                      {favoriteIds.length}
                    </span>
                  )}
                  {selected && item.id !== 'favorites' && (
                    <span className="h-1.5 w-1.5 rounded-full bg-aero-accent" />
                  )}
                </button>
              );
            })}
          </div>

          <div className="mt-6 border-t border-aero-divider pt-4">
            <div className="mb-2 flex items-center justify-between px-3">
              <span className="font-mono text-[10px] font-semibold uppercase tracking-[0.1em] text-aero-muted">
                Categories
              </span>
              <span className="font-mono text-[10px] tabular-nums text-aero-muted">{TOOLS.length}</span>
            </div>
            <div className="space-y-0.5">
              {CATEGORIES.map((cat) => {
                const selected = activeCatId === cat.id;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => openCategory(cat.id)}
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-[13px] transition-colors ${
                      selected
                        ? 'bg-aero-surface-2 font-semibold text-aero-ink'
                        : 'text-aero-muted hover:bg-aero-surface-2/60 hover:text-aero-ink'
                    }`}
                  >
                    <span className="flex min-w-0 items-center gap-2.5">
                      <span className="shrink-0">{getCategoryIcon(cat.id, 'h-3.5 w-3.5')}</span>
                      <span className="truncate">{cat.name}</span>
                    </span>
                    <span className="shrink-0 font-mono text-[10px] tabular-nums text-aero-muted">
                      {toolsForCategory(cat.id).length}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>
        </nav>

        <div className="border-t border-aero-divider px-4 py-3 empty:hidden">
          <PWAInstallButton variant="primary" size="sm" className="w-full" />
          {activeToolIds.size > 0 && (
            <div className="mt-2 font-mono text-[10px] font-semibold uppercase tracking-[0.08em] text-aero-accent first:mt-0">
              ● {activeToolIds.size} Active {activeToolIds.size === 1 ? 'Timer' : 'Timers'}
            </div>
          )}
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex min-h-0 min-w-0 flex-1 flex-col">
        <OfflineBanner />
        <main
          id="aero-main-scroll"
          className={
            isFullScreenTool
              ? 'aero-safe-fullscreen flex min-h-0 flex-1 flex-col overflow-hidden'
              : 'flex-1 overflow-y-auto px-4 pb-6 pt-[max(1rem,env(safe-area-inset-top,0px))] md:px-8 md:pb-8 md:pt-7'
          }
        >
          <div
            className={
              isFullScreenTool
                ? 'mx-auto flex h-full min-h-0 w-full max-w-[1060px] flex-1 flex-col'
                : 'mx-auto w-full max-w-[1060px]'
            }
          >
            {children}
          </div>
        </main>

        {/* Persistent Active Timer Bar (docked above mobile bottom nav, or bottom of viewport) */}
        <ActiveTimerBar
          className={isFullScreenTool ? 'aero-safe-bottom' : 'md:aero-safe-bottom'}
        />

        {/* Mobile Bottom Navigation Bar */}
        {!isFullScreenTool && (
          <nav className="aero-safe-bottom shrink-0 border-t border-aero-divider bg-aero-surface md:hidden">
            <div className="mx-auto flex h-[60px] max-w-[640px] items-center justify-around px-1">
              {NAV_ITEMS.filter((item) => item.id !== 'history').map((item) => {
                const selected = activeTab === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => navigateTab(item.id)}
                    className="flex flex-1 flex-col items-center justify-center gap-0.5 py-1.5"
                  >
                    <span className={selected ? 'text-aero-ink' : 'text-aero-muted'}>{item.icon(selected)}</span>
                    <span
                      className={`truncate font-mono text-[10px] ${
                        selected ? 'font-semibold text-aero-ink' : 'text-aero-muted'
                      }`}
                    >
                      {item.label}
                    </span>
                    <span className={`h-1 w-1 rounded-full ${selected ? 'bg-aero-accent' : 'bg-transparent'}`} />
                  </button>
                );
              })}
            </div>
          </nav>
        )}
      </div>
    </div>
  );
}
