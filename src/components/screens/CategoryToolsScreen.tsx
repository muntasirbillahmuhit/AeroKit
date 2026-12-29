import React, { useMemo } from 'react';
import { categoryById, toolsForCategory } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroCatalogToolCard, ToolScreenHeader } from '../AeroUI';

export function CategoryToolsScreen({ categoryId }: { categoryId: string }) {
  const { favoriteIds, toggleFavorite, recentEntries, activeToolIds, openTool } = useAero();
  const category = categoryById(categoryId);
  const tools = useMemo(() => toolsForCategory(categoryId), [categoryId]);
  const favoriteSet = useMemo(() => new Set(favoriteIds), [favoriteIds]);
  const openCounts = useMemo(() => {
    const m = new Map<string, number>();
    for (const e of recentEntries) m.set(e.toolId, e.openCount);
    return m;
  }, [recentEntries]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader
        title={category?.name ?? 'Category'}
        subtitle={`${tools.length} Tools`}
      />
      {category?.description && (
        <p className="max-w-2xl text-sm text-aero-muted">{category.description}</p>
      )}
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-3">
        {tools.map((tool) => (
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
    </div>
  );
}
