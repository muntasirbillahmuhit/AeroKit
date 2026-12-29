import React, { useRef, useState } from 'react';
import {
  ChevronRight,
  Clock,
  Download,
  HardDrive,
  Info,
  Palette,
  Settings2,
  Trash2,
  Upload,
  Wrench,
} from 'lucide-react';
import {
  createBackupBundle,
  downloadBlob,
  formatBytes,
  getLocalStorageBreakdown,
  parseBackupBundle,
  restoreBackupBundle,
} from '../../data/storage';
import { CATEGORIES, TOOLS, toolsForCategory } from '../../data/toolRegistry';
import type { AeroBackupBundle, ThemeMode } from '../../data/types';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroSectionHeader, ToggleSwitch, ToolScreenHeader } from '../AeroUI';
import { PWAInstallButton } from '../PWAUI';

export function SettingsScreen() {
  const { openSettingsSection, navigateTab, themePrefs, favoriteIds, recentEntries } = useAero();
  const storageTotal = getLocalStorageBreakdown().reduce((s, i) => s + i.bytes, 0);

  const rows: Array<{
    section: 'appearance' | 'general' | 'tools' | 'storage' | 'about';
    title: string;
    subtitle: string;
    icon: React.ReactNode;
  }> = [
    {
      section: 'appearance',
      title: 'Appearance',
      subtitle: `${themePrefs.themeMode.charAt(0).toUpperCase() + themePrefs.themeMode.slice(1)} theme · haptics & motion`,
      icon: <Palette className="h-4 w-4" strokeWidth={1.75} />,
    },
    {
      section: 'general',
      title: 'General',
      subtitle: `JSON backup & restore · ${favoriteIds.length} pinned · ${recentEntries.length} recent`,
      icon: <Settings2 className="h-4 w-4" strokeWidth={1.75} />,
    },
    {
      section: 'tools',
      title: 'Tools',
      subtitle: `${TOOLS.length} utilities across ${CATEGORIES.length} categories`,
      icon: <Wrench className="h-4 w-4" strokeWidth={1.75} />,
    },
    {
      section: 'storage',
      title: 'Storage',
      subtitle: `${formatBytes(storageTotal)} stored locally in browser`,
      icon: <HardDrive className="h-4 w-4" strokeWidth={1.75} />,
    },
    {
      section: 'about',
      title: 'About',
      subtitle: 'AeroKit v1.0.0 · Local-first utility toolbox',
      icon: <Info className="h-4 w-4" strokeWidth={1.75} />,
    },
  ];

  return (
    <div className="space-y-5">
      <div>
        <h1 className="font-dot text-2xl font-bold tracking-wide text-aero-ink">Settings</h1>
        <p className="mt-0.5 text-sm text-aero-muted">
          Appearance, backups, storage, and application details.
        </p>
      </div>

      <AeroCard className="divide-y divide-aero-divider p-0">
        {rows.map((r) => (
          <button
            key={r.section}
            type="button"
            onClick={() => openSettingsSection(r.section)}
            className="flex w-full items-center gap-3.5 px-4 py-3.5 text-left transition-colors hover:bg-aero-surface-2/60"
          >
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface-2 text-aero-ink">
              {r.icon}
            </div>
            <div className="min-w-0 flex-1">
              <div className="text-sm font-semibold text-aero-ink">{r.title}</div>
              <div className="truncate text-xs text-aero-muted">{r.subtitle}</div>
            </div>
            <ChevronRight className="h-4 w-4 shrink-0 text-aero-muted" />
          </button>
        ))}
        <button
          type="button"
          onClick={() => navigateTab('history')}
          className="flex w-full items-center gap-3.5 px-4 py-3.5 text-left transition-colors hover:bg-aero-surface-2/60"
        >
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface-2 text-aero-ink">
            <Clock className="h-4 w-4" strokeWidth={1.75} />
          </div>
          <div className="min-w-0 flex-1">
            <div className="text-sm font-semibold text-aero-ink">Usage History</div>
            <div className="truncate text-xs text-aero-muted">
              {recentEntries.length > 0
                ? `${recentEntries.length} recently used tools`
                : 'View your recently opened tools'}
            </div>
          </div>
          <ChevronRight className="h-4 w-4 shrink-0 text-aero-muted" />
        </button>
      </AeroCard>

      <div className="empty:hidden">
        <PWAInstallButton variant="primary" size="md" className="w-full" />
      </div>
    </div>
  );
}

export function SettingsSubScreen({
  section,
}: {
  section: 'appearance' | 'general' | 'tools' | 'storage' | 'about';
}) {
  const {
    themePrefs,
    setThemeMode,
    setHapticFeedback,
    setReducedMotion,
    clearFavorites,
    clearRecents,
    refreshPersistedState,
    showToast,
    navigateTab,
    openCategory,
    activeToolIds,
  } = useAero();

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [pendingBackup, setPendingBackup] = useState<AeroBackupBundle | null>(null);
  const [confirmResetAll, setConfirmResetAll] = useState(false);
  const [breakdown, setBreakdown] = useState(() => getLocalStorageBreakdown());

  const titles: Record<typeof section, { title: string; subtitle: string }> = {
    appearance: { title: 'Appearance', subtitle: 'Theme & tactile preferences' },
    general: { title: 'General', subtitle: 'Backup, restore & quick resets' },
    tools: { title: 'Tools', subtitle: 'Catalog & active timers' },
    storage: { title: 'Storage', subtitle: 'Local data breakdown' },
    about: { title: 'About', subtitle: 'AeroKit Web Edition' },
  };

  const handleExport = () => {
    const bundle = createBackupBundle();
    const json = JSON.stringify(bundle, null, 2);
    const stamp = new Date().toISOString().slice(0, 10);
    downloadBlob(new Blob([json], { type: 'application/json' }), `aerokit-backup-${stamp}.json`);
    showToast('Backup exported', 'ok');
  };

  const handleImportFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      const text = await file.text();
      const parsed = parseBackupBundle(text);
      setPendingBackup(parsed);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Invalid backup file', 'error');
    }
  };

  const applyBackup = (mode: 'merge' | 'replace') => {
    if (!pendingBackup) return;
    const summary = restoreBackupBundle(pendingBackup, mode);
    refreshPersistedState();
    setBreakdown(getLocalStorageBreakdown());
    setPendingBackup(null);
    showToast(
      `Restored ${summary.notesCount} notes, ${summary.todosCount} tasks, ${summary.favoritesCount} favorites`,
      'ok',
    );
  };

  const clearCachedOnly = () => {
    const items = getLocalStorageBreakdown().filter((b) => b.isCache);
    items.forEach((i) => localStorage.removeItem(i.key));
    setBreakdown(getLocalStorageBreakdown());
    showToast(`Cleared ${items.length} cache entries`, 'ok');
  };

  const resetAllData = () => {
    const keys = getLocalStorageBreakdown()
      .filter((b) => b.key.startsWith('aerokit_'))
      .map((b) => b.key);
    keys.forEach((k) => localStorage.removeItem(k));
    refreshPersistedState();
    setBreakdown(getLocalStorageBreakdown());
    setConfirmResetAll(false);
    showToast('All AeroKit local data reset', 'ok');
  };

  const totalBytes = breakdown.reduce((s, i) => s + i.bytes, 0);

  return (
    <div className="space-y-4">
      <ToolScreenHeader title={titles[section].title} subtitle={titles[section].subtitle} />

      {section === 'appearance' && (
        <>
          <AeroCard className="space-y-3">
            <AeroSectionHeader title="Theme Mode" />
            <div className="grid grid-cols-3 gap-2">
              {(['system', 'light', 'dark'] as ThemeMode[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => setThemeMode(mode)}
                  className={`rounded-xl border px-3 py-3 font-mono text-xs font-semibold uppercase tracking-wider transition-colors ${
                    themePrefs.themeMode === mode
                      ? 'border-aero-ink bg-aero-ink text-aero-bg'
                      : 'border-aero-divider bg-aero-surface-2 text-aero-muted hover:text-aero-ink'
                  }`}
                >
                  {mode}
                </button>
              ))}
            </div>
          </AeroCard>

          <AeroCard className="divide-y divide-aero-divider py-1">
            <ToggleSwitch
              checked={themePrefs.hapticFeedback}
              onChange={setHapticFeedback}
              label="Haptic Feedback"
              description="Subtle vibration pulses on supported mobile browsers."
            />
            <ToggleSwitch
              checked={themePrefs.reducedMotion}
              onChange={setReducedMotion}
              label="Reduced Motion"
              description="Minimize UI transitions and animations across tools."
            />
          </AeroCard>
        </>
      )}

      {section === 'general' && (
        <>
          <AeroCard className="space-y-3">
            <AeroSectionHeader title="Backup & Restore (JSON)" />
            <p className="text-xs text-aero-muted">
              Export your pinned favorites, usage history, notes, daily tasks, speed test records, and preferences into a portable JSON file.
            </p>
            <div className="flex flex-wrap gap-2">
              <AeroButton variant="primary" onClick={handleExport}>
                <Download className="h-4 w-4" />
                Export Backup
              </AeroButton>
              <AeroButton variant="secondary" onClick={() => fileInputRef.current?.click()}>
                <Upload className="h-4 w-4" />
                Import Backup
              </AeroButton>
              <input
                ref={fileInputRef}
                type="file"
                accept="application/json,.json"
                onChange={handleImportFile}
                className="hidden"
              />
            </div>

            {pendingBackup && (
              <div className="space-y-3 rounded-xl border border-aero-accent/40 bg-aero-surface-2 p-3.5">
                <div className="text-sm font-semibold text-aero-ink">Backup Ready to Restore</div>
                <div className="font-mono text-xs text-aero-muted">
                  {pendingBackup.favoriteToolIds.length} favorites · {pendingBackup.notes.length} notes ·{' '}
                  {pendingBackup.todos.length} tasks · {pendingBackup.speedTestRecords.length} speed tests
                </div>
                <div className="flex flex-wrap gap-2">
                  <AeroButton variant="accent" size="sm" onClick={() => applyBackup('merge')}>
                    Merge with Existing
                  </AeroButton>
                  <AeroButton variant="danger" size="sm" onClick={() => applyBackup('replace')}>
                    Replace All Data
                  </AeroButton>
                  <AeroButton variant="ghost" size="sm" onClick={() => setPendingBackup(null)}>
                    Cancel
                  </AeroButton>
                </div>
              </div>
            )}
          </AeroCard>

          <AeroCard className="space-y-3">
            <AeroSectionHeader title="Quick Cleanup" />
            <div className="flex flex-wrap gap-2">
              <AeroButton variant="secondary" onClick={clearFavorites}>
                Clear Favorites
              </AeroButton>
              <AeroButton variant="secondary" onClick={clearRecents}>
                Clear Usage History
              </AeroButton>
            </div>
          </AeroCard>
        </>
      )}

      {section === 'tools' && (
        <>
          <AeroCard className="space-y-3">
            <AeroSectionHeader
              title="Catalog Overview"
              count={`${TOOLS.length} tools`}
              trailing={
                <AeroButton variant="ghost" size="sm" onClick={() => navigateTab('explore')}>
                  Open Explore
                </AeroButton>
              }
            />
            {activeToolIds.size > 0 && (
              <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 px-3 py-2 font-mono text-xs text-aero-accent">
                Active running timers: {Array.from(activeToolIds).join(', ')}
              </div>
            )}
            <div className="divide-y divide-aero-divider">
              {CATEGORIES.map((cat) => {
                const count = toolsForCategory(cat.id).length;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => openCategory(cat.id)}
                    className="flex w-full items-center justify-between py-2.5 text-left transition-colors hover:text-aero-accent"
                  >
                    <div>
                      <div className="text-sm font-medium text-aero-ink">{cat.name}</div>
                      <div className="text-xs text-aero-muted">{cat.description}</div>
                    </div>
                    <span className="ml-3 shrink-0 font-mono text-xs font-semibold tabular-nums text-aero-muted">
                      {count}
                    </span>
                  </button>
                );
              })}
            </div>
          </AeroCard>
        </>
      )}

      {section === 'storage' && (
        <>
          <AeroCard className="space-y-3">
            <AeroSectionHeader title="LocalStorage Usage" count={formatBytes(totalBytes)} />
            {breakdown.length === 0 ? (
              <p className="text-xs text-aero-muted">No local data recorded yet.</p>
            ) : (
              <div className="divide-y divide-aero-divider">
                {breakdown.map((item) => (
                  <div key={item.key} className="flex items-center justify-between py-2 text-xs">
                    <span className="text-aero-ink">
                      {item.label}
                      {item.isCache && <span className="ml-1.5 font-mono text-[10px] uppercase text-aero-muted">(cache)</span>}
                    </span>
                    <span className="font-mono text-aero-muted tabular-nums">{formatBytes(item.bytes)}</span>
                  </div>
                ))}
              </div>
            )}
            <div className="flex flex-wrap gap-2 pt-2">
              <AeroButton variant="secondary" onClick={clearCachedOnly}>
                Clear Cached Data
              </AeroButton>
              {!confirmResetAll ? (
                <AeroButton variant="danger" onClick={() => setConfirmResetAll(true)}>
                  <Trash2 className="h-3.5 w-3.5" />
                  Reset All AeroKit Data
                </AeroButton>
              ) : (
                <div className="flex items-center gap-2 rounded-xl border border-aero-accent/40 bg-aero-accent/10 px-3 py-1.5">
                  <span className="text-xs font-medium text-aero-accent">Confirm full reset?</span>
                  <AeroButton variant="accent" size="sm" onClick={resetAllData}>
                    Yes, Reset
                  </AeroButton>
                  <AeroButton variant="ghost" size="sm" onClick={() => setConfirmResetAll(false)}>
                    Cancel
                  </AeroButton>
                </div>
              )}
            </div>
          </AeroCard>
        </>
      )}

      {section === 'about' && (
        <AeroCard className="space-y-4">
          <div className="flex items-center gap-4">
            <img
              src="/aerokit-icon.jpg"
              alt="AeroKit icon"
              className="h-14 w-14 rounded-2xl border border-aero-divider object-cover"
            />
            <div>
              <h2 className="font-dot text-2xl font-bold tracking-wide text-aero-ink">AeroKit</h2>
              <p className="font-mono text-xs uppercase tracking-widest text-aero-muted">
                Version 1.0.0 · 53 Utilities
              </p>
            </div>
          </div>

          <p className="text-sm leading-relaxed text-aero-muted">
            AeroKit is a local-first monochrome utility toolbox spanning calculators, converters, text utilities, image editing, PDF manipulation, network diagnostics, productivity timers, sensors, developer tools, and system diagnostics.
          </p>

          <div className="space-y-2 rounded-xl border border-aero-divider bg-aero-surface-2 p-3.5 text-xs text-aero-muted">
            <div>
              <strong className="text-aero-ink">Local-first privacy:</strong> Notes, tasks, favorites, history, and preferences stay in your browser storage with no accounts or tracking.
            </div>
            <div>
              <strong className="text-aero-ink">On-demand public APIs:</strong> Live currency rates, weather forecasts, DNS-over-HTTPS, IP lookup, and speed test edge probes are contacted only when you run those tools.
            </div>
            <div>
              <strong className="text-aero-ink">Browser hardware note:</strong> Some mobile-native capabilities (raw Wi-Fi SSID/BSSID scanning, hardware barometer, or restricted browser sensors) depend on OS and browser support.
            </div>
          </div>
        </AeroCard>
      )}
    </div>
  );
}
