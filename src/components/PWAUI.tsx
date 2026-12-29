import React, { useState } from 'react';
import { Download, Share, WifiOff, X } from 'lucide-react';
import { useOnlineStatus, usePWAInstall } from '../hooks/usePWAInstall';
import { AeroButton } from './AeroUI';

export function PWAInstallButton({
  variant = 'secondary',
  size = 'sm',
  compact = false,
  className = '',
}: {
  variant?: 'primary' | 'secondary' | 'accent' | 'ghost';
  size?: 'sm' | 'md' | 'lg';
  compact?: boolean;
  className?: string;
}) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  if (isInstalled) return null;

  if (isInstallable) {
    return (
      <AeroButton variant={variant} size={size} onClick={install} className={className}>
        <Download className="h-3.5 w-3.5" strokeWidth={1.9} />
        {!compact && <span>Install App</span>}
      </AeroButton>
    );
  }

  if (isIOS) {
    return (
      <>
        <AeroButton
          variant={variant}
          size={size}
          onClick={() => setShowIOSGuide(true)}
          className={className}
        >
          <Share className="h-3.5 w-3.5" strokeWidth={1.9} />
          {!compact && <span>Install on iOS</span>}
        </AeroButton>

        {showIOSGuide && (
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/50 p-0 sm:items-center sm:p-4"
            onClick={() => setShowIOSGuide(false)}
          >
            <div
              className="aero-safe-bottom w-full max-w-sm rounded-t-2xl border border-aero-divider bg-aero-surface p-5 sm:rounded-2xl"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="flex items-center justify-between border-b border-aero-divider pb-3">
                <h3 className="font-dot text-lg font-bold tracking-wide text-aero-ink">
                  Install AeroKit
                </h3>
                <button
                  type="button"
                  onClick={() => setShowIOSGuide(false)}
                  aria-label="Close install instructions"
                  className="flex h-8 w-8 items-center justify-center rounded-lg border border-aero-divider text-aero-muted hover:text-aero-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
              <ol className="mt-4 space-y-2.5 text-sm text-aero-muted">
                <li>
                  <span className="font-mono font-semibold text-aero-ink">1.</span> Tap the{' '}
                  <strong className="text-aero-ink">Share</strong> button in Safari&apos;s toolbar.
                </li>
                <li>
                  <span className="font-mono font-semibold text-aero-ink">2.</span> Scroll down and
                  choose <strong className="text-aero-ink">Add to Home Screen</strong>.
                </li>
                <li>
                  <span className="font-mono font-semibold text-aero-ink">3.</span> Tap{' '}
                  <strong className="text-aero-ink">Add</strong> to launch AeroKit full-screen and
                  offline.
                </li>
              </ol>
              <AeroButton
                variant="primary"
                className="mt-5 w-full"
                onClick={() => setShowIOSGuide(false)}
              >
                Done
              </AeroButton>
            </div>
          </div>
        )}
      </>
    );
  }

  return null;
}

export function OfflineBanner() {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div className="flex shrink-0 items-center justify-center gap-2 border-b border-aero-warn/30 bg-aero-warn/10 px-3 py-1.5 font-mono text-[11px] font-medium text-aero-warn">
      <WifiOff className="h-3.5 w-3.5 shrink-0" />
      <span>Offline Mode — Local tools ready, cached data active</span>
    </div>
  );
}
