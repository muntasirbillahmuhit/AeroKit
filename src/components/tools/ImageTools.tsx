import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Download, Upload } from 'lucide-react';
import { STORAGE_KEYS, downloadBlob, formatBytes, readJson, writeJson } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToggleSwitch, ToolScreenHeader } from '../AeroUI';

function loadImageFile(file: File): Promise<{ img: HTMLImageElement; url: string }> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => resolve({ img, url });
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('Unable to load image file.'));
    };
    img.src = url;
  });
}

function ImageUploadButton({ onFile, label = 'Choose Image' }: { onFile: (file: File) => void; label?: string }) {
  return (
    <label className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 px-4 py-2 text-sm font-medium text-aero-ink transition-colors hover:border-aero-accent/50">
      <Upload className="h-4 w-4" />
      {label}
      <input
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onFile(f);
        }}
      />
    </label>
  );
}

export function ImageCompressorTool() {
  const tool = toolById('image_compressor')!;
  const [sourceFile, setSourceFile] = useState<File | null>(null);
  const [sourceImg, setSourceImg] = useState<HTMLImageElement | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [outBlob, setOutBlob] = useState<Blob | null>(null);
  const [outUrl, setOutUrl] = useState<string | null>(null);
  const [format, setFormat] = useState<'image/jpeg' | 'image/webp'>('image/jpeg');
  const [quality, setQuality] = useState(72);

  useEffect(() => {
    return () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
      if (outUrl) URL.revokeObjectURL(outUrl);
    };
  }, [previewUrl, outUrl]);

  const handleFile = async (file: File) => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    const { img, url } = await loadImageFile(file);
    setSourceFile(file);
    setSourceImg(img);
    setPreviewUrl(url);
  };

  useEffect(() => {
    if (!sourceImg) return;
    const canvas = document.createElement('canvas');
    canvas.width = sourceImg.naturalWidth;
    canvas.height = sourceImg.naturalHeight;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    if (format === 'image/jpeg') {
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
    }
    ctx.drawImage(sourceImg, 0, 0);
    canvas.toBlob(
      (blob) => {
        if (!blob) return;
        setOutBlob(blob);
        setOutUrl((prev) => {
          if (prev) URL.revokeObjectURL(prev);
          return URL.createObjectURL(blob);
        });
      },
      format,
      quality / 100,
    );
  }, [sourceImg, format, quality]);

  const savingsPct =
    sourceFile && outBlob && sourceFile.size > 0
      ? Math.round(((sourceFile.size - outBlob.size) / sourceFile.size) * 100)
      : 0;

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <ImageUploadButton onFile={handleFile} />
          <div className="flex gap-2">
            <AeroChip label="JPEG" selected={format === 'image/jpeg'} onClick={() => setFormat('image/jpeg')} />
            <AeroChip label="WebP" selected={format === 'image/webp'} onClick={() => setFormat('image/webp')} />
          </div>
        </div>

        <label className="block space-y-1.5">
          <div className="flex justify-between font-mono text-xs">
            <span className="uppercase tracking-[0.08em] text-aero-muted">Quality</span>
            <span className="font-semibold tabular-nums text-aero-ink">{quality}%</span>
          </div>
          <input
            type="range"
            min={10}
            max={98}
            value={quality}
            onChange={(e) => setQuality(Number(e.target.value))}
            className="w-full accent-[var(--aero-accent)]"
          />
        </label>

        {sourceFile && outBlob && (
          <div className="grid grid-cols-3 gap-3 border-t border-aero-divider pt-4">
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Original</div>
              <div className="font-mono text-sm font-semibold tabular-nums text-aero-ink">
                {formatBytes(sourceFile.size)}
              </div>
            </div>
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Compressed</div>
              <div className="font-mono text-sm font-semibold tabular-nums text-aero-ink">
                {formatBytes(outBlob.size)}
              </div>
            </div>
            <div>
              <div className="font-mono text-[10px] uppercase text-aero-muted">Delta</div>
              <div className={`font-mono text-sm font-semibold tabular-nums ${savingsPct >= 0 ? 'text-aero-ok' : 'text-aero-warn'}`}>
                {savingsPct >= 0 ? `-${savingsPct}%` : `+${Math.abs(savingsPct)}%`}
              </div>
            </div>
          </div>
        )}
      </AeroCard>

      {outUrl && outBlob && (
        <AeroCard className="space-y-4">
          <div className="flex justify-center rounded-xl border border-aero-divider bg-aero-bg p-3">
            <img src={outUrl} alt="Compressed preview" className="max-h-[360px] max-w-full rounded-lg object-contain" />
          </div>
          <AeroButton
            variant="accent"
            onClick={() => downloadBlob(outBlob, `aerokit_compressed.${format === 'image/webp' ? 'webp' : 'jpg'}`)}
          >
            <Download className="h-4 w-4" /> Download Compressed Image
          </AeroButton>
        </AeroCard>
      )}
    </div>
  );
}

export function ImageResizerTool() {
  const tool = toolById('image_resizer')!;
  const [sourceImg, setSourceImg] = useState<HTMLImageElement | null>(null);
  const [width, setWidth] = useState(800);
  const [height, setHeight] = useState(600);
  const [lockAspect, setLockAspect] = useState(true);
  const [aspect, setAspect] = useState(4 / 3);
  const [outBlob, setOutBlob] = useState<Blob | null>(null);
  const [outUrl, setOutUrl] = useState<string | null>(null);

  const handleFile = async (file: File) => {
    const { img, url } = await loadImageFile(file);
    URL.revokeObjectURL(url);
    setSourceImg(img);
    setWidth(img.naturalWidth);
    setHeight(img.naturalHeight);
    setAspect(img.naturalWidth / Math.max(1, img.naturalHeight));
  };

  useEffect(() => {
    if (!sourceImg || width < 1 || height < 1) return;
    const canvas = document.createElement('canvas');
    canvas.width = Math.min(8000, Math.round(width));
    canvas.height = Math.min(8000, Math.round(height));
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.drawImage(sourceImg, 0, 0, canvas.width, canvas.height);
    canvas.toBlob((blob) => {
      if (!blob) return;
      setOutBlob(blob);
      setOutUrl((prev) => {
        if (prev) URL.revokeObjectURL(prev);
        return URL.createObjectURL(blob);
      });
    }, 'image/png');
  }, [sourceImg, width, height]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <ImageUploadButton onFile={handleFile} />
          {sourceImg && (
            <span className="font-mono text-xs text-aero-muted tabular-nums">
              Original: {sourceImg.naturalWidth} × {sourceImg.naturalHeight} px
            </span>
          )}
        </div>
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="block space-y-1">
            <span className="font-mono text-xs uppercase text-aero-muted">Width (px)</span>
            <input
              type="number"
              min={1}
              max={8000}
              value={width}
              onChange={(e) => {
                const w = Math.max(1, Number(e.target.value) || 1);
                setWidth(w);
                if (lockAspect) setHeight(Math.max(1, Math.round(w / aspect)));
              }}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3 py-2 font-mono text-sm tabular-nums text-aero-ink"
            />
          </label>
          <label className="block space-y-1">
            <span className="font-mono text-xs uppercase text-aero-muted">Height (px)</span>
            <input
              type="number"
              min={1}
              max={8000}
              value={height}
              onChange={(e) => {
                const h = Math.max(1, Number(e.target.value) || 1);
                setHeight(h);
                if (lockAspect) setWidth(Math.max(1, Math.round(h * aspect)));
              }}
              className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3 py-2 font-mono text-sm tabular-nums text-aero-ink"
            />
          </label>
        </div>
        <ToggleSwitch checked={lockAspect} onChange={setLockAspect} label="Lock aspect ratio" />
        {outBlob && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-aero-divider pt-3">
            <span className="font-mono text-xs text-aero-muted tabular-nums">
              Output: {width} × {height} px · {formatBytes(outBlob.size)}
            </span>
            <AeroButton variant="accent" size="sm" onClick={() => downloadBlob(outBlob, `aerokit_${width}x${height}.png`)}>
              <Download className="h-3.5 w-3.5" /> Export PNG
            </AeroButton>
          </div>
        )}
      </AeroCard>

      {outUrl && (
        <AeroCard className="flex justify-center p-3">
          <img src={outUrl} alt="Resized preview" className="max-h-[360px] max-w-full rounded-lg object-contain" />
        </AeroCard>
      )}
    </div>
  );
}

export function ImageCropperTool() {
  const tool = toolById('image_cropper')!;
  const [sourceImg, setSourceImg] = useState<HTMLImageElement | null>(null);
  const [ratio, setRatio] = useState<number | null>(1);
  const [offsetX, setOffsetX] = useState(50);
  const [offsetY, setOffsetY] = useState(50);
  const [zoom, setZoom] = useState(1);
  const [outUrl, setOutUrl] = useState<string | null>(null);
  const [outBlob, setOutBlob] = useState<Blob | null>(null);
  const [cropDims, setCropDims] = useState<{ w: number; h: number } | null>(null);

  const handleFile = async (file: File) => {
    const { img, url } = await loadImageFile(file);
    URL.revokeObjectURL(url);
    setSourceImg(img);
    setOffsetX(50);
    setOffsetY(50);
    setZoom(1);
  };

  useEffect(() => {
    if (!sourceImg) return;
    const nw = sourceImg.naturalWidth;
    const nh = sourceImg.naturalHeight;
    let cw = nw;
    let ch = nh;
    if (ratio) {
      if (nw / nh > ratio) cw = Math.round(nh * ratio);
      else ch = Math.round(nw / ratio);
    }
    cw = Math.max(1, Math.round(cw / zoom));
    ch = Math.max(1, Math.round(ch / zoom));
    const maxSx = Math.max(0, nw - cw);
    const maxSy = Math.max(0, nh - ch);
    const sx = Math.round((maxSx * offsetX) / 100);
    const sy = Math.round((maxSy * offsetY) / 100);

    const canvas = document.createElement('canvas');
    canvas.width = cw;
    canvas.height = ch;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.drawImage(sourceImg, sx, sy, cw, ch, 0, 0, cw, ch);
    setCropDims({ w: cw, h: ch });
    canvas.toBlob((blob) => {
      if (!blob) return;
      setOutBlob(blob);
      setOutUrl((prev) => {
        if (prev) URL.revokeObjectURL(prev);
        return URL.createObjectURL(blob);
      });
    }, 'image/png');
  }, [sourceImg, ratio, offsetX, offsetY, zoom]);

  const ratios: Array<{ label: string; val: number | null }> = [
    { label: '1:1 Square', val: 1 },
    { label: '4:3', val: 4 / 3 },
    { label: '16:9', val: 16 / 9 },
    { label: '3:4', val: 3 / 4 },
    { label: 'Original', val: null },
  ];

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <ImageUploadButton onFile={handleFile} />
          <div className="flex flex-wrap gap-2">
            {ratios.map((r) => (
              <AeroChip key={r.label} label={r.label} selected={ratio === r.val} onClick={() => setRatio(r.val)} />
            ))}
          </div>
        </div>

        <div className="grid gap-3 sm:grid-cols-3">
          <label className="block space-y-1">
            <span className="font-mono text-xs text-aero-muted">Zoom ({zoom.toFixed(1)}×)</span>
            <input type="range" min={1} max={3} step={0.1} value={zoom} onChange={(e) => setZoom(Number(e.target.value))} className="w-full accent-[var(--aero-accent)]" />
          </label>
          <label className="block space-y-1">
            <span className="font-mono text-xs text-aero-muted">Pan X ({offsetX}%)</span>
            <input type="range" min={0} max={100} value={offsetX} onChange={(e) => setOffsetX(Number(e.target.value))} className="w-full accent-[var(--aero-accent)]" />
          </label>
          <label className="block space-y-1">
            <span className="font-mono text-xs text-aero-muted">Pan Y ({offsetY}%)</span>
            <input type="range" min={0} max={100} value={offsetY} onChange={(e) => setOffsetY(Number(e.target.value))} className="w-full accent-[var(--aero-accent)]" />
          </label>
        </div>
      </AeroCard>

      {outUrl && outBlob && cropDims && (
        <AeroCard className="space-y-4">
          <div className="flex justify-center rounded-xl border border-aero-divider bg-aero-bg p-3">
            <img src={outUrl} alt="Cropped preview" className="max-h-[380px] max-w-full rounded-lg object-contain" />
          </div>
          <div className="flex items-center justify-between gap-3">
            <span className="font-mono text-xs text-aero-muted tabular-nums">
              {cropDims.w} × {cropDims.h} px · {formatBytes(outBlob.size)}
            </span>
            <AeroButton variant="accent" size="sm" onClick={() => downloadBlob(outBlob, `aerokit_crop_${cropDims.w}x${cropDims.h}.png`)}>
              <Download className="h-3.5 w-3.5" /> Download Crop
            </AeroButton>
          </div>
        </AeroCard>
      )}
    </div>
  );
}

function rgbToHsl(r: number, g: number, b: number): string {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const d = max - min;
  const l = (max + min) / 2;
  let h = 0;
  let s = 0;
  if (d !== 0) {
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    switch (max) {
      case rn: h = ((gn - bn) / d + (gn < bn ? 6 : 0)) / 6; break;
      case gn: h = ((bn - rn) / d + 2) / 6; break;
      case bn: h = ((rn - gn) / d + 4) / 6; break;
    }
  }
  return `hsl(${Math.round(h * 360)}, ${Math.round(s * 100)}%, ${Math.round(l * 100)}%)`;
}

export function ColorPickerTool() {
  const tool = toolById('color_picker')!;
  const { showToast } = useAero();
  const [rgb, setRgb] = useState<[number, number, number]>([215, 25, 32]);
  const [swatches, setSwatches] = useState<string[]>(() =>
    readJson<string[]>(STORAGE_KEYS.colorSwatches, ['#D71920', '#111111', '#F5F5F5']),
  );
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const [hasImage, setHasImage] = useState(false);

  const hex = useMemo(
    () =>
      '#' +
      rgb
        .map((c) => Math.max(0, Math.min(255, Math.round(c))).toString(16).padStart(2, '0'))
        .join('')
        .toUpperCase(),
    [rgb],
  );
  const rgbStr = `rgb(${rgb[0]}, ${rgb[1]}, ${rgb[2]})`;
  const hslStr = useMemo(() => rgbToHsl(rgb[0], rgb[1], rgb[2]), [rgb]);

  const handleFile = async (file: File) => {
    const { img, url } = await loadImageFile(file);
    URL.revokeObjectURL(url);
    const canvas = canvasRef.current;
    if (!canvas) return;
    const scale = Math.min(1, 720 / Math.max(img.naturalWidth, img.naturalHeight));
    canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
    canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
    const ctx = canvas.getContext('2d');
    ctx?.drawImage(img, 0, 0, canvas.width, canvas.height);
    setHasImage(true);
  };

  const sampleCanvas = (e: React.MouseEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const x = Math.floor(((e.clientX - rect.left) / rect.width) * canvas.width);
    const y = Math.floor(((e.clientY - rect.top) / rect.height) * canvas.height);
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    const px = ctx.getImageData(x, y, 1, 1).data;
    setRgb([px[0], px[1], px[2]]);
  };

  const saveSwatch = () => {
    const next = Array.from(new Set([hex, ...swatches])).slice(0, 12);
    setSwatches(next);
    writeJson(STORAGE_KEYS.colorSwatches, next);
    showToast(`Saved ${hex}`);
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-4">
          <div className="h-28 w-full rounded-xl border border-aero-divider" style={{ backgroundColor: hex }} />
          <div className="grid gap-2 sm:grid-cols-3">
            <div className="rounded-xl border border-aero-divider bg-aero-bg p-2.5">
              <div className="font-mono text-[10px] uppercase text-aero-muted">HEX</div>
              <div className="font-mono text-sm font-semibold text-aero-ink">{hex}</div>
            </div>
            <div className="rounded-xl border border-aero-divider bg-aero-bg p-2.5">
              <div className="font-mono text-[10px] uppercase text-aero-muted">RGB</div>
              <div className="font-mono text-xs font-semibold tabular-nums text-aero-ink">{rgb.join(', ')}</div>
            </div>
            <div className="rounded-xl border border-aero-divider bg-aero-bg p-2.5">
              <div className="font-mono text-[10px] uppercase text-aero-muted">HSL</div>
              <div className="truncate font-mono text-xs font-semibold text-aero-ink">{hslStr}</div>
            </div>
          </div>
          <div className="space-y-2.5">
            {(['Red', 'Green', 'Blue'] as const).map((label, i) => (
              <label key={label} className="block space-y-1">
                <div className="flex justify-between font-mono text-xs">
                  <span className="text-aero-muted">{label}</span>
                  <span className="tabular-nums text-aero-ink">{rgb[i]}</span>
                </div>
                <input
                  type="range"
                  min={0}
                  max={255}
                  value={rgb[i]}
                  onChange={(e) => {
                    const next: [number, number, number] = [...rgb];
                    next[i] = Number(e.target.value);
                    setRgb(next);
                  }}
                  className="w-full accent-[var(--aero-accent)]"
                />
              </label>
            ))}
          </div>
          <div className="flex flex-wrap gap-2">
            <CopyButton text={hex} label="Copy HEX" />
            <CopyButton text={rgbStr} label="Copy RGB" />
            <AeroButton variant="secondary" size="sm" onClick={saveSwatch}>
              Save Swatch
            </AeroButton>
          </div>
        </AeroCard>

        <AeroCard className="space-y-4">
          <div className="flex items-center justify-between">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Sample From Photo</span>
            <ImageUploadButton onFile={handleFile} label="Load Photo" />
          </div>
          <div className="flex min-h-[200px] items-center justify-center overflow-hidden rounded-xl border border-aero-divider bg-aero-bg p-2">
            <canvas
              ref={canvasRef}
              onClick={sampleCanvas}
              className={`max-h-[260px] max-w-full cursor-crosshair rounded-lg ${hasImage ? 'block' : 'hidden'}`}
            />
            {!hasImage && <p className="px-4 text-center text-xs text-aero-muted">Load an image and click any pixel to sample its exact color.</p>}
          </div>
          <div className="space-y-2">
            <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Saved Swatches</div>
            <div className="flex flex-wrap gap-2">
              {swatches.map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => {
                    const r = parseInt(s.slice(1, 3), 16);
                    const g = parseInt(s.slice(3, 5), 16);
                    const b = parseInt(s.slice(5, 7), 16);
                    setRgb([r, g, b]);
                  }}
                  className="flex items-center gap-1.5 rounded-lg border border-aero-divider bg-aero-bg px-2 py-1 font-mono text-[11px] text-aero-ink"
                >
                  <span className="h-3.5 w-3.5 rounded-sm border border-black/10" style={{ backgroundColor: s }} />
                  {s}
                </button>
              ))}
            </div>
          </div>
        </AeroCard>
      </div>
    </div>
  );
}
