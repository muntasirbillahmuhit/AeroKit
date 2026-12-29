import React, { useMemo, useState } from 'react';
import { Search } from 'lucide-react';
import {
  CATEGORIES,
  CATEGORY_SENSORS,
  TOOLS,
  categoryById,
  exploreTools,
  toolsForCategory,
} from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { getCategoryIcon } from '../AeroIcons';
import {
  AeroCatalogToolCard,
  AeroChip,
  AeroEmptyState,
  AeroSearchBar,
  AeroSectionHeader,
} from '../AeroUI';

export function ExploreScreen() {
  const { favoriteIds, toggleFavorite, recentEntries, activeToolIds, openTool } = useAero();
  const [query, setQuery] = useState('');
  const [selectedCat, setSelectedCat] = useState<string | null>(null);

  const favoriteSet = useMemo(() => new Set(favoriteIds), [favoriteIds]);
  const openCounts = useMemo(() => {
    const m = new Map<string, number>();
    for (const e of recentEntries) m.set(e.toolId, e.openCount);
    return m;
  }, [recentEntries]);

  const isGrouped = !query.trim() && !selectedCat;
  const filtered = useMemo(() => exploreTools(query, selectedCat), [query, selectedCat]);

  return (
    <div className="space-y-5">
      <div>
        <h1 className="font-dot text-2xl font-bold tracking-wide text-aero-ink md:text-[28px]">Explore</h1>
        <p className="font-mono text-[11px] uppercase tracking-[0.09em] text-aero-muted">
          {TOOLS.length} Tools Across {CATEGORIES.length} Categories
        </p>
      </div>

      <AeroSearchBar query={query} onChange={setQuery} placeholder="Filter catalog by name or keyword…" />

      <div className="flex gap-2 overflow-x-auto pb-1">
        <AeroChip
          label={`All (${TOOLS.length})`}
          selected={selectedCat === null}
          onClick={() => setSelectedCat(null)}
        />
        {CATEGORIES.map((cat) => (
          <AeroChip
            key={cat.id}
            label={`${cat.name} (${toolsForCategory(cat.id).length})`}
            selected={selectedCat === cat.id}
            onClick={() => setSelectedCat(selectedCat === cat.id ? null : cat.id)}
          />
        ))}
      </div>

      {isGrouped ? (
        <div className="space-y-8">
          {CATEGORIES.map((cat) => {
            const catTools = toolsForCategory(cat.id);
            const preview = catTools.slice(0, 6);
            const hasOverflow = catTools.length > 6;
            return (
              <section key={cat.id} className="space-y-3">
                <AeroSectionHeader
                  title={cat.name}
                  count={hasOverflow ? `${preview.length}/${catTools.length}` : `${catTools.length}`}
                  leadingIcon={getCategoryIcon(cat.id, 'h-4 w-4')}
                  showAccentDot={cat.id === CATEGORY_SENSORS}
                  highlightCount={cat.id === CATEGORY_SENSORS}
                  trailing={
                    hasOverflow ? (
                      <button
                        type="button"
                        onClick={() => setSelectedCat(cat.id)}
                        className="font-mono text-xs font-semibold text-aero-accent hover:underline"
                      >
                        All {catTools.length}
                      </button>
                    ) : undefined
                  }
                />
                <div className="grid grid-cols-2 gap-3 lg:grid-cols-3">
                  {preview.map((tool) => (
                    <AeroCatalogToolCard
                      key={tool.id}
                      tool={tool}
                      isFavorite={favoriteSet.has(tool.id)}
                      isActive={activeToolIds.has(tool.id)}
                      openCount={openCounts.get(tool.id) ?? 0}
                      onClick={() => openTool(tool.id)}
                      onToggleFavorite={() => toggleFavorite(tool.id)}
                    />
                  ))}
                </div>
              </section>
            );
          })}
        </div>
      ) : (
        <div className="space-y-4">
          <AeroSectionHeader
            title={selectedCat ? categoryById(selectedCat)?.name ?? 'Tools' : 'Matching Tools'}
            count={`${filtered.length}`}
            leadingIcon={selectedCat ? getCategoryIcon(selectedCat, 'h-4 w-4') : undefined}
            showAccentDot={Boolean(selectedCat)}
            highlightCount={Boolean(selectedCat)}
            trailing={
              <button
                type="button"
                onClick={() => {
                  setQuery('');
                  setSelectedCat(null);
                }}
                className="font-mono text-xs font-semibold text-aero-muted hover:text-aero-ink"
              >
                Clear
              </button>
            }
          />
          {filtered.length === 0 ? (
            <AeroEmptyState
              icon={<Search className="h-5 w-5" />}
              title="No matching tools"
              message="Reset filters or try searching with a broader term."
              actionLabel="Reset Filters"
              onAction={() => {
                setQuery('');
                setSelectedCat(null);
              }}
            />
          ) : (
            <div className="grid grid-cols-2 gap-3 lg:grid-cols-3">
              {filtered.map((tool) => (
                <AeroCatalogToolCard
                  key={tool.id}
                  tool={tool}
                  isFavorite={favoriteSet.has(tool.id)}
                  isActive={activeToolIds.has(tool.id)}
                  openCount={openCounts.get(tool.id) ?? 0}
                  onClick={() => openTool(tool.id)}
                  onToggleFavorite={() => toggleFavorite(tool.id)}
                />
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
