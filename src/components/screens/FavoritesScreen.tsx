import React, { useMemo } from 'react';
import { Star } from 'lucide-react';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCatalogToolCard, AeroEmptyState, AeroSectionHeader } from '../AeroUI';

export function FavoritesScreen() {
  const { favoriteIds, toggleFavorite, clearFavorites, recentEntries, activeToolIds, openTool, navigateTab } =
    useAero();

  const favoriteTools = useMemo(
    () => favoriteIds.map((id) => toolById(id)).filter((t): t is NonNullable<typeof t> => Boolean(t)),
    [favoriteIds],
  );
  const openCounts = useMemo(() => {
    const m = new Map<string, number>();
    for (const e of recentEntries) m.set(e.toolId, e.openCount);
    return m;
  }, [recentEntries]);

  return (
    <div className="space-y-5">
      <div className="flex items-end justify-between gap-4">
        <div>
          <h1 className="font-dot text-2xl font-bold tracking-wide text-aero-ink md:text-[28px]">Favorites</h1>
          <p className="font-mono text-[11px] uppercase tracking-[0.09em] text-aero-muted">
            {favoriteTools.length} Pinned {favoriteTools.length === 1 ? 'Utility' : 'Utilities'}
          </p>
        </div>
        {favoriteTools.length > 0 && (
          <AeroButton variant="secondary" size="sm" onClick={clearFavorites}>
            Clear All
          </AeroButton>
        )}
      </div>

      {favoriteTools.length === 0 ? (
        <AeroEmptyState
          icon={<Star className="h-5 w-5" />}
          title="No pinned tools yet"
          message="Tap the star icon on any tool card or inside a tool header to pin it here for quick access."
          actionLabel="Explore Tools"
          onAction={() => navigateTab('explore')}
        />
      ) : (
        <>
          <AeroSectionHeader title="Pinned" count={`${favoriteTools.length}`} showAccentDot />
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-3">
            {favoriteTools.map((tool) => (
              <AeroCatalogToolCard
                key={tool.id}
                tool={tool}
                isFavorite
                isActive={activeToolIds.has(tool.id)}
                openCount={openCounts.get(tool.id) ?? 0}
                onClick={() => openTool(tool.id)}
                onToggleFavorite={() => toggleFavorite(tool.id)}
              />
            ))}
          </div>
        </>
      )}
    </div>
  );
}
