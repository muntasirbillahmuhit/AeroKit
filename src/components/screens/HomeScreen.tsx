import React, { useMemo, useState } from 'react';
import { ChevronRight, Search, Settings, Wrench } from 'lucide-react';
import { CATEGORIES, TOOLS, categoryById, searchTools, toolById, toolsForCategory } from '../../data/toolRegistry';
import { resolveQuickAccessTools } from '../../data/storage';
import { useAero } from '../../state/AeroContext';
import { getCategoryIcon } from '../AeroIcons';
import {
  AeroCatalogToolCard,
  AeroChip,
  AeroEmptyState,
  AeroSearchBar,
  AeroSectionHeader,
  AeroToolRow,
} from '../AeroUI';
import { PWAInstallButton } from '../PWAUI';

export function HomeScreen() {
  const {
    favoriteIds,
    toggleFavorite,
    recentEntries,
    activeToolIds,
    openTool,
    openCategory,
    navigateTab,
  } = useAero();
  const [query, setQuery] = useState('');
  const [searchCatId, setSearchCatId] = useState<string | null>(null);

  const favoriteSet = useMemo(() => new Set(favoriteIds), [favoriteIds]);
  const favoriteTools = useMemo(
    () => favoriteIds.map((id) => toolById(id)).filter((t): t is NonNullable<typeof t> => Boolean(t)),
    [favoriteIds],
  );
  const recentTools = useMemo(
    () =>
      recentEntries
        .slice(0, 8)
        .map((e) => toolById(e.toolId))
        .filter((t): t is NonNullable<typeof t> => Boolean(t)),
    [recentEntries],
  );
  const openCounts = useMemo(() => {
    const m = new Map<string, number>();
    for (const e of recentEntries) m.set(e.toolId, e.openCount);
    return m;
  }, [recentEntries]);

  const quickTools = useMemo(() => resolveQuickAccessTools(recentEntries, 6), [recentEntries]);
  const hasPersonalized = recentEntries.length > 0;

  const allMatches = useMemo(() => (query.trim() ? searchTools(query) : []), [query]);
  const matchingCats = useMemo(() => {
    const counts = new Map<string, number>();
    for (const t of allMatches) counts.set(t.categoryId, (counts.get(t.categoryId) ?? 0) + 1);
    return CATEGORIES.filter((c) => counts.has(c.id)).map((c) => ({ cat: c, count: counts.get(c.id)! }));
  }, [allMatches]);

  const effectiveCat =
    searchCatId && matchingCats.some((m) => m.cat.id === searchCatId) ? searchCatId : null;
  const searchResults = useMemo(
    () => (effectiveCat ? allMatches.filter((t) => t.categoryId === effectiveCat) : allMatches),
    [allMatches, effectiveCat],
  );

  return (
    <div className="space-y-6">
      {/* Compact Header */}
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface text-aero-ink md:hidden">
            <Wrench className="h-5 w-5" strokeWidth={1.8} />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="font-dot text-2xl font-bold tracking-wide text-aero-ink md:text-[28px]">
                AeroKit
              </h1>
              <span className="h-2 w-2 rounded-full bg-aero-accent" />
            </div>
            <p className="font-mono text-[11px] uppercase tracking-[0.09em] text-aero-muted">
              {TOOLS.length} Utilities · {CATEGORIES.length} Categories Ready
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2 md:hidden">
          <PWAInstallButton compact variant="secondary" size="sm" />
          <button
            type="button"
            onClick={() => navigateTab('settings')}
            aria-label="Open Settings"
            className="flex h-10 w-10 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface text-aero-ink transition-colors hover:border-aero-accent/45"
          >
            <Settings className="h-4.5 w-4.5" strokeWidth={1.75} />
          </button>
        </div>
      </div>

      {/* Search Bar */}
      <AeroSearchBar
        query={query}
        onChange={(v) => {
          setQuery(v);
          if (!v.trim()) setSearchCatId(null);
        }}
        placeholder="Search tools, converters, sensors, DNS, PDF…"
      />

      {query.trim() ? (
        <div className="space-y-4">
          {matchingCats.length > 1 && (
            <div className="flex gap-2 overflow-x-auto pb-1">
              <AeroChip
                label={`All (${allMatches.length})`}
                selected={effectiveCat === null}
                onClick={() => setSearchCatId(null)}
              />
              {matchingCats.map(({ cat, count }) => (
                <AeroChip
                  key={cat.id}
                  label={`${cat.name} (${count})`}
                  selected={effectiveCat === cat.id}
                  onClick={() => setSearchCatId(effectiveCat === cat.id ? null : cat.id)}
                />
              ))}
            </div>
          )}

          <AeroSectionHeader
            title="Matching Tools"
            count={`${searchResults.length}`}
            showAccentDot={searchResults.length > 0}
          />

          {searchResults.length === 0 ? (
            <AeroEmptyState
              icon={<Search className="h-5 w-5" />}
              title={`No tools match "${query}"`}
              message="Try another keyword such as calculator, PDF, QR, DNS, weather, or compass."
              actionLabel="Clear Search"
              onAction={() => {
                setQuery('');
                setSearchCatId(null);
              }}
            />
          ) : (
            <div className="divide-y divide-aero-divider overflow-hidden rounded-2xl border border-aero-divider bg-aero-surface">
              {searchResults.map((tool) => {
                const catName = categoryById(tool.categoryId)?.name ?? '';
                return (
                  <AeroToolRow
                    key={tool.id}
                    tool={tool}
                    subtitle={catName ? `${catName} · ${tool.shortSubtitle}` : tool.shortSubtitle}
                    isFavorite={favoriteSet.has(tool.id)}
                    onToggleFavorite={() => toggleFavorite(tool.id)}
                    onClick={() => openTool(tool.id)}
                  />
                );
              })}
            </div>
          )}
        </div>
      ) : (
        <div className="space-y-7">
          {/* Favorites Strip */}
          {favoriteTools.length > 0 && (
            <section className="space-y-3">
              <AeroSectionHeader
                title="Favorites"
                count={`${favoriteTools.length}`}
                showAccentDot
                trailing={
                  <button
                    type="button"
                    onClick={() => navigateTab('favorites')}
                    className="font-mono text-xs font-semibold text-aero-accent hover:underline"
                  >
                    See All
                  </button>
                }
              />
              <div className="flex gap-2.5 overflow-x-auto pb-1">
                {favoriteTools.map((tool) => (
                  <button
                    key={tool.id}
                    type="button"
                    onClick={() => openTool(tool.id)}
                    className={`flex shrink-0 items-center gap-2.5 rounded-xl border bg-aero-surface px-3.5 py-2.5 text-sm font-medium text-aero-ink transition-colors hover:border-aero-accent/50 ${
                      activeToolIds.has(tool.id) ? 'border-aero-accent/55' : 'border-aero-divider'
                    }`}
                  >
                    <span>{tool.name}</span>
                    {activeToolIds.has(tool.id) && <span className="h-1.5 w-1.5 rounded-full bg-aero-accent" />}
                  </button>
                ))}
              </div>
            </section>
          )}

          {/* Quick Access Grid */}
          <section className="space-y-3">
            <AeroSectionHeader
              title="Quick Access"
              count={hasPersonalized ? 'Most Used' : '2×3'}
              showAccentDot
              highlightCount={hasPersonalized}
              trailing={
                <button
                  type="button"
                  onClick={() => navigateTab('explore')}
                  className="font-mono text-xs font-semibold text-aero-accent hover:underline"
                >
                  See All
                </button>
              }
            />
            <div className="grid grid-cols-2 gap-3 lg:grid-cols-3">
              {quickTools.map((tool) => (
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

          {/* Categories Strip */}
          <section className="space-y-3">
            <AeroSectionHeader title="Categories" count={`${CATEGORIES.length}`} />
            <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-5">
              {CATEGORIES.map((cat) => (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => openCategory(cat.id)}
                  className="group flex items-center justify-between gap-2 rounded-xl border border-aero-divider bg-aero-surface px-3.5 py-3 text-left transition-colors hover:border-aero-accent/45"
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <span className="shrink-0 text-aero-muted group-hover:text-aero-accent">
                      {getCategoryIcon(cat.id, 'h-4 w-4')}
                    </span>
                    <div className="min-w-0">
                      <div className="truncate text-[13px] font-semibold text-aero-ink">{cat.name}</div>
                      <div className="font-mono text-[10px] tabular-nums text-aero-muted">
                        {toolsForCategory(cat.id).length} tools
                      </div>
                    </div>
                  </div>
                  <ChevronRight className="h-3.5 w-3.5 shrink-0 text-aero-muted group-hover:text-aero-accent" />
                </button>
              ))}
            </div>
          </section>

          {/* Recent Tools Strip */}
          {recentTools.length > 0 && (
            <section className="space-y-3">
              <AeroSectionHeader
                title="Recent"
                count={`${recentTools.length}`}
                trailing={
                  <button
                    type="button"
                    onClick={() => navigateTab('history')}
                    className="font-mono text-xs font-semibold text-aero-muted hover:text-aero-ink"
                  >
                    History
                  </button>
                }
              />
              <div className="flex gap-2.5 overflow-x-auto pb-1">
                {recentTools.map((tool) => (
                  <button
                    key={tool.id}
                    type="button"
                    onClick={() => openTool(tool.id)}
                    className="shrink-0 rounded-xl border border-aero-divider bg-aero-surface px-3.5 py-2 text-xs font-medium text-aero-ink transition-colors hover:border-aero-accent/45"
                  >
                    {tool.name}
                  </button>
                ))}
              </div>
            </section>
          )}
        </div>
      )}
    </div>
  );
}
