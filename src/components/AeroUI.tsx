import React from 'react';
import { ArrowLeft, Check, ChevronRight, Copy, Search, Star, X } from 'lucide-react';
import type { AeroToolItem } from '../data/toolRegistry';
import { resolveToolBadge } from '../data/toolRegistry';
import { useAero } from '../state/AeroContext';
import { AeroToolIconBox } from './AeroIcons';

export function AeroCard({
  children,
  className = '',
  onClick,
}: {
  children: React.ReactNode;
  className?: string;
  onClick?: () => void;
}) {
  if (onClick) {
    return (
      <button
        type="button"
        onClick={onClick}
        className={`w-full rounded-2xl border border-aero-divider bg-aero-surface p-4 text-left transition-colors hover:border-aero-accent/45 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-aero-accent/50 ${className}`}
      >
        {children}
      </button>
    );
  }
  return (
    <div className={`rounded-2xl border border-aero-divider bg-aero-surface p-4 ${className}`}>
      {children}
    </div>
  );
}

export function AeroButton({
  children,
  onClick,
  variant = 'primary',
  size = 'md',
  disabled = false,
  className = '',
  type = 'button',
}: {
  children: React.ReactNode;
  onClick?: () => void;
  variant?: 'primary' | 'secondary' | 'accent' | 'ghost' | 'danger';
  size?: 'sm' | 'md' | 'lg';
  disabled?: boolean;
  className?: string;
  type?: 'button' | 'submit' | 'reset';
}) {
  const styles =
    variant === 'primary'
      ? 'bg-aero-ink text-aero-bg border-aero-ink hover:opacity-90'
      : variant === 'accent'
        ? 'bg-aero-accent text-white border-aero-accent hover:opacity-92'
        : variant === 'danger'
          ? 'bg-aero-accent/10 text-aero-accent border-aero-accent/40 hover:bg-aero-accent/15'
          : variant === 'ghost'
            ? 'bg-transparent text-aero-muted border-transparent hover:text-aero-ink hover:bg-aero-surface-2'
            : 'bg-aero-surface-2 text-aero-ink border-aero-divider hover:border-aero-muted';
  const sizing =
    size === 'sm'
      ? 'px-3 py-1.5 text-xs min-h-[34px]'
      : size === 'lg'
        ? 'px-5 py-3 text-sm min-h-[46px]'
        : 'px-4 py-2 text-sm min-h-[40px]';
  return (
    <button
      type={type}
      disabled={disabled}
      onClick={onClick}
      className={`inline-flex shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-xl border font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-aero-accent/50 disabled:cursor-not-allowed disabled:opacity-45 ${styles} ${sizing} ${className}`}
    >
      {children}
    </button>
  );
}

export function AeroSearchBar({
  query,
  onChange,
  placeholder = 'Search 53 tools…',
  className = '',
}: {
  query: string;
  onChange: (value: string) => void;
  placeholder?: string;
  className?: string;
}) {
  return (
    <div className={`relative flex items-center ${className}`}>
      <Search className="pointer-events-none absolute left-3.5 h-4 w-4 text-aero-muted" strokeWidth={1.75} />
      <input
        type="text"
        value={query}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        className="w-full rounded-xl border border-aero-divider bg-aero-surface py-2.5 pl-10 pr-9 text-sm text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
      />
      {query && (
        <button
          type="button"
          onClick={() => onChange('')}
          aria-label="Clear search"
          className="absolute right-2.5 flex h-6 w-6 items-center justify-center rounded-md text-aero-muted hover:bg-aero-surface-2 hover:text-aero-ink"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      )}
    </div>
  );
}

export function AeroSectionHeader({
  title,
  count,
  leadingIcon,
  showAccentDot = false,
  highlightCount = false,
  trailing,
  className = '',
}: {
  title: string;
  count?: string;
  leadingIcon?: React.ReactNode;
  showAccentDot?: boolean;
  highlightCount?: boolean;
  trailing?: React.ReactNode;
  className?: string;
}) {
  return (
    <div className={`flex items-center justify-between gap-3 ${className}`}>
      <div className="flex min-w-0 items-center gap-2">
        {leadingIcon && <span className="shrink-0 text-aero-muted">{leadingIcon}</span>}
        <h2 className="truncate font-mono text-xs font-semibold uppercase tracking-[0.09em] text-aero-ink">
          {title}
        </h2>
        {showAccentDot && <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-aero-accent" />}
        {count && (
          <span
            className={`shrink-0 font-mono text-[11px] font-semibold tabular-nums ${
              highlightCount ? 'text-aero-accent' : 'text-aero-muted'
            }`}
          >
            {count}
          </span>
        )}
      </div>
      {trailing && <div className="shrink-0">{trailing}</div>}
    </div>
  );
}

export function AeroChip({
  label,
  selected,
  onClick,
}: {
  label: string;
  selected: boolean;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`shrink-0 whitespace-nowrap rounded-lg border px-3 py-1.5 font-mono text-xs font-medium transition-colors ${
        selected
          ? 'border-aero-ink bg-aero-ink text-aero-bg'
          : 'border-aero-divider bg-aero-surface text-aero-muted hover:border-aero-muted hover:text-aero-ink'
      }`}
    >
      {label}
    </button>
  );
}

export function AeroCatalogToolCard({
  tool,
  isFavorite,
  isActive,
  openCount = 0,
  onClick,
  onToggleFavorite,
}: {
  tool: AeroToolItem;
  isFavorite: boolean;
  isActive: boolean;
  openCount?: number;
  onClick: () => void;
  onToggleFavorite: () => void;
}) {
  const badge = resolveToolBadge(tool, { isFavorite, isActive, openCount });
  return (
    <div
      className={`group relative flex h-[138px] flex-col rounded-2xl border bg-aero-surface p-3 transition-colors ${
        isActive
          ? 'border-aero-accent/60'
          : isFavorite
            ? 'border-aero-accent/35'
            : 'border-aero-divider hover:border-aero-accent/45'
      }`}
    >
      <div className="flex items-center justify-between gap-2">
        <button type="button" onClick={onClick} className="focus:outline-none">
          <AeroToolIconBox toolId={tool.id} selected={isActive || isFavorite} />
        </button>
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            onToggleFavorite();
          }}
          aria-label={isFavorite ? `Unpin ${tool.name}` : `Pin ${tool.name}`}
          className={`flex h-9 w-9 items-center justify-center rounded-lg transition-colors hover:bg-aero-surface-2 ${
            isFavorite ? 'text-aero-accent' : 'text-aero-muted hover:text-aero-ink'
          }`}
        >
          <Star className="h-4 w-4" strokeWidth={1.8} fill={isFavorite ? 'currentColor' : 'none'} />
        </button>
      </div>

      <button
        type="button"
        onClick={onClick}
        className="mt-2.5 flex flex-1 flex-col text-left focus-visible:outline-none"
      >
        <div className="truncate text-[13.5px] font-semibold leading-tight text-aero-ink">{tool.name}</div>
        <div className="mt-0.5 truncate text-[11.5px] leading-snug text-aero-muted">{tool.shortSubtitle}</div>
        <div className="mt-auto flex w-full items-center justify-between pt-2">
          <span
            className={`font-mono text-[10px] font-semibold tracking-[0.06em] ${
              badge.highlighted ? 'text-aero-accent' : 'text-aero-muted'
            }`}
          >
            {badge.highlighted ? `● ${badge.label}` : badge.label}
          </span>
          <ChevronRight className="h-3.5 w-3.5 text-aero-muted transition-transform group-hover:translate-x-0.5 group-hover:text-aero-accent" />
        </div>
      </button>
    </div>
  );
}

export function AeroToolRow({
  tool,
  subtitle,
  isFavorite,
  onToggleFavorite,
  onClick,
  trailing,
}: {
  tool: AeroToolItem;
  subtitle?: string;
  isFavorite?: boolean;
  onToggleFavorite?: () => void;
  onClick: () => void;
  trailing?: React.ReactNode;
}) {
  return (
    <div className="flex min-h-[60px] items-center gap-3 px-3.5 py-2.5 transition-colors hover:bg-aero-surface-2/60">
      <button type="button" onClick={onClick} className="flex min-w-0 flex-1 items-center gap-3 text-left">
        <AeroToolIconBox toolId={tool.id} />
        <div className="min-w-0 flex-1">
          <div className="truncate text-sm font-semibold text-aero-ink">{tool.name}</div>
          <div className="truncate text-xs text-aero-muted">{subtitle ?? tool.description}</div>
        </div>
      </button>
      {trailing}
      {onToggleFavorite && (
        <button
          type="button"
          onClick={onToggleFavorite}
          aria-label={isFavorite ? `Unpin ${tool.name}` : `Pin ${tool.name}`}
          className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-lg hover:bg-aero-surface-2 ${
            isFavorite ? 'text-aero-accent' : 'text-aero-muted'
          }`}
        >
          <Star className="h-4 w-4" strokeWidth={1.8} fill={isFavorite ? 'currentColor' : 'none'} />
        </button>
      )}
      <button
        type="button"
        onClick={onClick}
        aria-label={`Open ${tool.name}`}
        className="flex h-8 w-8 shrink-0 items-center justify-center text-aero-muted hover:text-aero-accent"
      >
        <ChevronRight className="h-4 w-4" />
      </button>
    </div>
  );
}

export function AeroEmptyState({
  icon,
  title,
  message,
  actionLabel,
  onAction,
}: {
  icon: React.ReactNode;
  title: string;
  message: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-2xl border border-aero-divider bg-aero-surface px-6 py-12 text-center">
      <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface-2 text-aero-muted">
        {icon}
      </div>
      <h3 className="text-base font-semibold text-aero-ink">{title}</h3>
      <p className="mt-1 max-w-sm text-sm text-aero-muted">{message}</p>
      {actionLabel && onAction && (
        <AeroButton onClick={onAction} variant="secondary" size="sm" className="mt-4">
          {actionLabel}
        </AeroButton>
      )}
    </div>
  );
}

export function ToolScreenHeader({
  tool,
  title,
  subtitle,
  extra,
}: {
  tool?: AeroToolItem;
  title?: string;
  subtitle?: string;
  extra?: React.ReactNode;
}) {
  const { goBack, favoriteIds, toggleFavorite } = useAero();
  const isFav = tool ? favoriteIds.includes(tool.id) : false;

  return (
    <div className="mb-5 flex items-center justify-between gap-3 border-b border-aero-divider pb-4">
      <div className="flex min-w-0 items-center gap-3">
        <button
          type="button"
          onClick={goBack}
          aria-label="Go back"
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-aero-divider bg-aero-surface text-aero-ink transition-colors hover:border-aero-accent/50"
        >
          <ArrowLeft className="h-4 w-4" strokeWidth={1.8} />
        </button>
        <div className="min-w-0">
          <h1 className="truncate font-dot text-xl font-bold tracking-wide text-aero-ink">
            {title ?? tool?.name}
          </h1>
          {(subtitle ?? tool?.shortSubtitle) && (
            <p className="truncate font-mono text-[11px] uppercase tracking-[0.08em] text-aero-muted">
              {subtitle ?? tool?.shortSubtitle}
            </p>
          )}
        </div>
      </div>
      <div className="flex shrink-0 items-center gap-2">
        {extra}
        {tool && (
          <button
            type="button"
            onClick={() => toggleFavorite(tool.id)}
            aria-label={isFav ? `Unpin ${tool.name}` : `Pin ${tool.name}`}
            className={`flex h-10 w-10 items-center justify-center rounded-xl border transition-colors ${
              isFav
                ? 'border-aero-accent/45 bg-aero-accent/10 text-aero-accent'
                : 'border-aero-divider bg-aero-surface text-aero-muted hover:text-aero-ink'
            }`}
          >
            <Star className="h-4 w-4" strokeWidth={1.8} fill={isFav ? 'currentColor' : 'none'} />
          </button>
        )}
      </div>
    </div>
  );
}

export function CopyButton({
  text,
  label = 'Copy',
  className = '',
}: {
  text: string;
  label?: string;
  className?: string;
}) {
  const { copyText } = useAero();
  const [copied, setCopied] = React.useState(false);

  return (
    <AeroButton
      variant="secondary"
      size="sm"
      disabled={!text}
      onClick={async () => {
        await copyText(text);
        setCopied(true);
        setTimeout(() => setCopied(false), 1200);
      }}
      className={className}
    >
      {copied ? <Check className="h-3.5 w-3.5 text-aero-ok" /> : <Copy className="h-3.5 w-3.5" />}
      {copied ? 'Copied' : label}
    </AeroButton>
  );
}

export function ToggleSwitch({
  checked,
  onChange,
  label,
  description,
}: {
  checked: boolean;
  onChange: (next: boolean) => void;
  label: string;
  description?: string;
}) {
  return (
    <button
      type="button"
      onClick={() => onChange(!checked)}
      className="flex w-full items-center justify-between gap-4 py-2.5 text-left"
    >
      <div className="min-w-0">
        <div className="text-sm font-medium text-aero-ink">{label}</div>
        {description && <div className="text-xs text-aero-muted">{description}</div>}
      </div>
      <span
        className={`relative inline-flex h-6 w-11 shrink-0 items-center rounded-full border transition-colors ${
          checked ? 'border-aero-accent bg-aero-accent' : 'border-aero-divider bg-aero-surface-2'
        }`}
      >
        <span
          className={`inline-block h-4 w-4 rounded-full bg-white transition-transform ${
            checked ? 'translate-x-5.5' : 'translate-x-1'
          }`}
        />
      </span>
    </button>
  );
}
