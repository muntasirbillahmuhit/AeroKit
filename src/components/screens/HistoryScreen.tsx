import React, { useMemo } from 'react';
import { Clock, Trash2 } from 'lucide-react';
import { formatMinimalTimestamp, groupLabel } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroEmptyState, AeroSectionHeader, AeroToolRow } from '../AeroUI';

export function HistoryScreen() {
  const { recentEntries, removeRecent, clearRecents, openTool, navigateTab } = useAero();

  const grouped = useMemo(() => {
    const groups: Record<string, typeof recentEntries> = { Today: [], Yesterday: [], Earlier: [] };
    for (const e of recentEntries) {
      if (!toolById(e.toolId)) continue;
      const g = groupLabel(e.timestampMillis);
      groups[g].push(e);
    }
    return ['Today', 'Yesterday', 'Earlier']
      .map((label) => ({ label, entries: groups[label] }))
      .filter((g) => g.entries.length > 0);
  }, [recentEntries]);

  return (
    <div className="space-y-5">
      <div className="flex items-end justify-between gap-4">
        <div>
          <h1 className="font-dot text-2xl font-bold tracking-wide text-aero-ink md:text-[28px]">History</h1>
          <p className="font-mono text-[11px] uppercase tracking-[0.09em] text-aero-muted">
            {recentEntries.length} Recently Used
          </p>
        </div>
        {recentEntries.length > 0 && (
          <AeroButton variant="secondary" size="sm" onClick={clearRecents}>
            Clear History
          </AeroButton>
        )}
      </div>

      {grouped.length === 0 ? (
        <AeroEmptyState
          icon={<Clock className="h-5 w-5" />}
          title="No usage history yet"
          message="Tools you open will appear here grouped by day with quick relaunch."
          actionLabel="Browse Tools"
          onAction={() => navigateTab('explore')}
        />
      ) : (
        <div className="space-y-6">
          {grouped.map((g) => (
            <section key={g.label} className="space-y-2.5">
              <AeroSectionHeader title={g.label} count={`${g.entries.length}`} showAccentDot={g.label === 'Today'} />
              <div className="divide-y divide-aero-divider overflow-hidden rounded-2xl border border-aero-divider bg-aero-surface">
                {g.entries.map((entry) => {
                  const tool = toolById(entry.toolId);
                  if (!tool) return null;
                  return (
                    <AeroToolRow
                      key={entry.toolId}
                      tool={tool}
                      subtitle={`${formatMinimalTimestamp(entry.timestampMillis)} · ${entry.openCount}× opened`}
                      onClick={() => openTool(tool.id)}
                      trailing={
                        <button
                          type="button"
                          onClick={() => removeRecent(tool.id)}
                          aria-label={`Remove ${tool.name} from history`}
                          className="flex h-8 w-8 items-center justify-center rounded-lg text-aero-muted hover:bg-aero-surface-2 hover:text-aero-accent"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      }
                    />
                  );
                })}
              </div>
            </section>
          ))}
        </div>
      )}
    </div>
  );
}
