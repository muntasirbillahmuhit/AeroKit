import React, { useEffect, useMemo, useRef, useState } from 'react';
import bwipjs from 'bwip-js';
import jsQR from 'jsqr';
import { Camera, Download, RefreshCw, Upload, X } from 'lucide-react';
import {
  BARCODE_SYMBOLOGIES,
  DEFAULT_SYMBOLS,
  classifyScannedPayload,
  formatJson,
  generatePassword,
  generateUuids,
  parseEpochTimestamp,
  transformBase64,
  type PasswordConfig,
} from '../../data/logic/developerTools';
import { consumeHandoff, downloadBlob, looksLikeJson, publishHandoff } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToggleSwitch, ToolScreenHeader } from '../AeroUI';

export function JsonFormatterTool() {
  const tool = toolById('json_formatter')!;
  const [input, setInput] = useState('{"app":"AeroKit","tools":53,"offline":true}');
  const [indent, setIndent] = useState<2 | 4>(2);
  const [minified, setMinified] = useState(false);

  useEffect(() => {
    const h = consumeHandoff('json_formatter');
    if (h?.text) setInput(h.text);
  }, []);

  const result = useMemo(() => formatJson(input, indent, minified), [input, indent, minified]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <div className="flex flex-wrap items-center gap-2">
        <AeroChip label="2 Spaces" selected={!minified && indent === 2} onClick={() => { setMinified(false); setIndent(2); }} />
        <AeroChip label="4 Spaces" selected={!minified && indent === 4} onClick={() => { setMinified(false); setIndent(4); }} />
        <AeroChip label="Minify" selected={minified} onClick={() => setMinified(true)} />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Input JSON</div>
          <textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            rows={12}
            spellCheck={false}
            placeholder='{"key": "value"}'
            className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-xs leading-relaxed text-aero-ink focus:border-aero-accent focus:outline-none"
          />
          <div className="flex gap-2">
            <AeroButton variant="ghost" size="sm" onClick={() => setInput('')}>
              Clear
            </AeroButton>
          </div>
        </AeroCard>

        <AeroCard className="space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Output</span>
            <span
              className={`font-mono text-[11px] font-semibold ${
                !input.trim() ? 'text-aero-muted' : result.error ? 'text-aero-accent' : 'text-aero-ok'
              }`}
            >
              {!input.trim() ? 'Idle' : result.error ? 'Invalid JSON' : 'Valid JSON'}
            </span>
          </div>
          {result.error ? (
            <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 p-3 font-mono text-xs text-aero-accent">
              {result.error}
            </div>
          ) : (
            <textarea
              readOnly
              value={result.output}
              rows={12}
              className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-xs leading-relaxed text-aero-ink focus:outline-none"
            />
          )}
          <div className="flex gap-2">
            <CopyButton text={result.output} />
            <AeroButton
              variant="secondary"
              size="sm"
              disabled={!result.output}
              onClick={() => setInput(result.output)}
            >
              Replace Input
            </AeroButton>
          </div>
        </AeroCard>
      </div>
    </div>
  );
}

export function QrGeneratorTool() {
  const tool = toolById('qr_generator')!;
  const [symbology, setSymbology] = useState<string>('qrcode');
  const [payload, setPayload] = useState('https://aerokit.app');
  const [renderError, setRenderError] = useState<string | null>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);

  const spec = BARCODE_SYMBOLOGIES.find((s) => s.id === symbology) ?? BARCODE_SYMBOLOGIES[0];

  useEffect(() => {
    const h = consumeHandoff('qr_generator');
    if (h?.text) setPayload(h.text);
  }, []);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const text = payload.trim();
    if (!text) {
      const ctx = canvas.getContext('2d');
      ctx?.clearRect(0, 0, canvas.width, canvas.height);
      setRenderError(null);
      return;
    }
    try {
      bwipjs.toCanvas(canvas, {
        bcid: symbology,
        text,
        scale: spec.is2d ? 5 : 3,
        height: spec.is2d ? undefined : 14,
        includetext: !spec.is2d,
        textxalign: 'center',
        backgroundcolor: 'FFFFFF',
        paddingwidth: 10,
        paddingheight: 10,
      });
      setRenderError(null);
    } catch (e) {
      setRenderError(e instanceof Error ? e.message : `Invalid input for ${spec.label}`);
    }
  }, [symbology, payload, spec.is2d, spec.label]);

  const downloadPng = () => {
    const canvas = canvasRef.current;
    if (!canvas || renderError || !payload.trim()) return;
    canvas.toBlob((blob) => {
      if (blob) downloadBlob(blob, `aerokit_${symbology}.png`);
    }, 'image/png');
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />

      <div className="flex gap-2 overflow-x-auto pb-1">
        {BARCODE_SYMBOLOGIES.map((s) => (
          <AeroChip
            key={s.id}
            label={s.label}
            selected={symbology === s.id}
            onClick={() => {
              setSymbology(s.id);
              setPayload(s.sample);
            }}
          />
        ))}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-4">
          <label className="block space-y-1.5">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">
              {spec.label} Payload
            </span>
            <textarea
              value={payload}
              onChange={(e) => setPayload(e.target.value)}
              rows={4}
              placeholder={spec.hint}
              className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
            />
          </label>
          <p className="text-xs text-aero-muted">{spec.hint}</p>
          <div className="flex flex-wrap gap-2">
            <AeroButton variant="accent" size="sm" onClick={downloadPng} disabled={Boolean(renderError) || !payload.trim()}>
              <Download className="h-3.5 w-3.5" /> Export PNG
            </AeroButton>
            <AeroButton variant="secondary" size="sm" onClick={() => setPayload(spec.sample)}>
              Use Sample
            </AeroButton>
          </div>
        </AeroCard>

        <AeroCard className="flex min-h-[260px] flex-col items-center justify-center gap-3">
          {renderError ? (
            <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 px-4 py-3 text-center text-xs text-aero-accent">
              {renderError}
            </div>
          ) : (
            <div className="overflow-auto rounded-xl border border-aero-divider bg-white p-3">
              <canvas ref={canvasRef} className="max-h-[260px] max-w-full" />
            </div>
          )}
        </AeroCard>
      </div>
    </div>
  );
}

export function QrScannerTool() {
  const tool = toolById('qr_scanner')!;
  const { openTool, showToast } = useAero();
  const [scanned, setScanned] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [scanning, setScanning] = useState(false);
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const rafRef = useRef<number>(0);

  const stopCamera = () => {
    if (rafRef.current) cancelAnimationFrame(rafRef.current);
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
    setScanning(false);
  };

  useEffect(() => () => stopCamera(), []);

  const startCamera = async () => {
    setError(null);
    setScanned(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      streamRef.current = stream;
      const video = videoRef.current;
      if (!video) return;
      video.srcObject = stream;
      await video.play();
      setScanning(true);

      const canvas = document.createElement('canvas');
      const ctx = canvas.getContext('2d', { willReadFrequently: true });
      const tick = () => {
        if (!streamRef.current) return;
        if (video.readyState >= video.HAVE_ENOUGH_DATA && ctx) {
          canvas.width = video.videoWidth;
          canvas.height = video.videoHeight;
          ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
          const imgData = ctx.getImageData(0, 0, canvas.width, canvas.height);
          const code = jsQR(imgData.data, imgData.width, imgData.height);
          if (code?.data) {
            setScanned(code.data);
            showToast('QR code decoded', 'ok');
            stopCamera();
            return;
          }
        }
        rafRef.current = requestAnimationFrame(tick);
      };
      rafRef.current = requestAnimationFrame(tick);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Camera access denied or unavailable.');
    }
  };

  const handlePhotoUpload = (file: File | undefined) => {
    if (!file) return;
    setError(null);
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const canvas = document.createElement('canvas');
        const scale = Math.min(1, 1280 / Math.max(img.width, img.height));
        canvas.width = Math.max(1, Math.round(img.width * scale));
        canvas.height = Math.max(1, Math.round(img.height * scale));
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        const imgData = ctx.getImageData(0, 0, canvas.width, canvas.height);
        const code = jsQR(imgData.data, imgData.width, imgData.height);
        if (code?.data) {
          setScanned(code.data);
          showToast('QR code decoded from image', 'ok');
        } else {
          setError('No QR code detected in the selected image.');
        }
      };
      img.src = String(reader.result);
    };
    reader.readAsDataURL(file);
  };

  const summary = scanned ? classifyScannedPayload(scanned) : null;

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-4">
          <div className="relative flex aspect-square max-h-[340px] w-full items-center justify-center overflow-hidden rounded-xl border border-aero-divider bg-aero-bg">
            <video ref={videoRef} playsInline muted className={`h-full w-full object-cover ${scanning ? 'block' : 'hidden'}`} />
            {!scanning && (
              <div className="space-y-2 p-6 text-center text-sm text-aero-muted">
                <Camera className="mx-auto h-8 w-8" strokeWidth={1.5} />
                <p>Start the camera or upload an image containing a QR code.</p>
              </div>
            )}
          </div>
          <div className="flex flex-wrap gap-2">
            {!scanning ? (
              <AeroButton variant="accent" size="sm" onClick={startCamera}>
                <Camera className="h-3.5 w-3.5" /> Start Camera
              </AeroButton>
            ) : (
              <AeroButton variant="danger" size="sm" onClick={stopCamera}>
                <X className="h-3.5 w-3.5" /> Stop Camera
              </AeroButton>
            )}
            <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 px-3 py-1.5 text-xs font-medium text-aero-ink hover:border-aero-muted">
              <Upload className="h-3.5 w-3.5" /> Scan Photo
              <input
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => handlePhotoUpload(e.target.files?.[0])}
              />
            </label>
          </div>
          {error && <div className="text-xs text-aero-accent">{error}</div>}
        </AeroCard>

        <AeroCard className="space-y-4">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Decoded Payload</div>
          {scanned && summary ? (
            <div className="space-y-3">
              <div className="text-xs text-aero-muted">
                Type: <span className="font-semibold text-aero-ink">{summary.type}</span>
                {summary.detailHint && <> · {summary.detailHint}</>}
              </div>
              <div className="break-all rounded-xl border border-aero-divider bg-aero-bg p-3.5 font-mono text-sm text-aero-ink">
                {scanned}
              </div>
              <div className="flex flex-wrap gap-2">
                <CopyButton text={scanned} />
                {looksLikeJson(scanned) && (
                  <AeroButton
                    variant="secondary"
                    size="sm"
                    onClick={() => {
                      publishHandoff({ targetToolId: 'json_formatter', text: scanned });
                      openTool('json_formatter');
                    }}
                  >
                    Open in JSON Formatter
                  </AeroButton>
                )}
                <AeroButton
                  variant="secondary"
                  size="sm"
                  onClick={() => {
                    publishHandoff({ targetToolId: 'qr_generator', text: scanned });
                    openTool('qr_generator');
                  }}
                >
                  Re-generate
                </AeroButton>
              </div>
            </div>
          ) : (
            <p className="py-10 text-sm text-aero-muted">Decoded QR content will appear here.</p>
          )}
        </AeroCard>
      </div>
    </div>
  );
}

export function PasswordGeneratorTool() {
  const tool = toolById('password_generator')!;
  const [config, setConfig] = useState<PasswordConfig>({
    length: 16,
    includeUppercase: true,
    includeLowercase: true,
    includeDigits: true,
    includeSymbols: true,
    excludeAmbiguous: false,
    requireEachSelectedType: true,
    customSymbols: DEFAULT_SYMBOLS,
  });
  const [result, setResult] = useState(() => generatePassword(config));
  const [batch, setBatch] = useState<string[]>([]);

  const regenerate = (nextCfg = config) => {
    setResult(generatePassword(nextCfg));
  };

  const update = (patch: Partial<PasswordConfig>) => {
    const next = { ...config, ...patch };
    setConfig(next);
    regenerate(next);
  };

  const barColor =
    result.strength.level === 'Weak'
      ? 'bg-aero-accent'
      : result.strength.level === 'Fair'
        ? 'bg-aero-warn'
        : 'bg-aero-ok';

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />

      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-aero-divider bg-aero-bg p-4">
          <code className="break-all font-mono text-lg font-semibold text-aero-ink">{result.password}</code>
          <div className="flex gap-2">
            <CopyButton text={result.password} />
            <AeroButton variant="accent" size="sm" onClick={() => regenerate()}>
              <RefreshCw className="h-3.5 w-3.5" /> New
            </AeroButton>
          </div>
        </div>

        <div className="space-y-1.5">
          <div className="flex justify-between font-mono text-xs">
            <span className="text-aero-muted">
              Strength: <span className="font-semibold text-aero-ink">{result.strength.level}</span>
            </span>
            <span className="tabular-nums text-aero-muted">
              {result.strength.entropyBits.toFixed(1)} bits · pool {result.strength.poolSize}
            </span>
          </div>
          <div className="h-2 overflow-hidden rounded-full bg-aero-surface-2">
            <div className={`h-full transition-all ${barColor}`} style={{ width: `${Math.round(result.strength.progress * 100)}%` }} />
          </div>
        </div>
      </AeroCard>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-3">
          <label className="block space-y-1.5">
            <div className="flex justify-between font-mono text-xs">
              <span className="uppercase tracking-[0.08em] text-aero-muted">Length</span>
              <span className="font-semibold tabular-nums text-aero-ink">{config.length}</span>
            </div>
            <input
              type="range"
              min={4}
              max={64}
              value={config.length}
              onChange={(e) => update({ length: Number(e.target.value) })}
              className="w-full accent-[var(--aero-accent)]"
            />
          </label>
          <div className="divide-y divide-aero-divider">
            <ToggleSwitch checked={config.includeUppercase} onChange={(v) => update({ includeUppercase: v })} label="Uppercase (A–Z)" />
            <ToggleSwitch checked={config.includeLowercase} onChange={(v) => update({ includeLowercase: v })} label="Lowercase (a–z)" />
            <ToggleSwitch checked={config.includeDigits} onChange={(v) => update({ includeDigits: v })} label="Digits (0–9)" />
            <ToggleSwitch checked={config.includeSymbols} onChange={(v) => update({ includeSymbols: v })} label="Symbols" />
            <ToggleSwitch checked={config.excludeAmbiguous} onChange={(v) => update({ excludeAmbiguous: v })} label="Exclude ambiguous (0 O o 1 l I)" />
          </div>
        </AeroCard>

        <AeroCard className="space-y-3">
          <div className="flex items-center justify-between">
            <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Batch Generator</span>
            <AeroButton
              variant="secondary"
              size="sm"
              onClick={() => setBatch(Array.from({ length: 6 }, () => generatePassword(config).password))}
            >
              Generate 6
            </AeroButton>
          </div>
          {batch.length === 0 ? (
            <p className="py-6 text-sm text-aero-muted">Generate a batch of 6 cryptographic passwords at once.</p>
          ) : (
            <div className="divide-y divide-aero-divider">
              {batch.map((pw, i) => (
                <div key={i} className="flex items-center justify-between gap-2 py-2">
                  <code className="truncate font-mono text-xs text-aero-ink">{pw}</code>
                  <CopyButton text={pw} label="Copy" />
                </div>
              ))}
            </div>
          )}
        </AeroCard>
      </div>
    </div>
  );
}

export function UuidGeneratorTool() {
  const tool = toolById('uuid_generator')!;
  const [count, setCount] = useState(5);
  const [uppercase, setUppercase] = useState(false);
  const [removeHyphens, setRemoveHyphens] = useState(false);
  const [output, setOutput] = useState(() => generateUuids(5, false, false));

  const run = (c = count, u = uppercase, r = removeHyphens) => {
    setOutput(generateUuids(c, u, r));
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <label className="block space-y-1.5">
            <div className="flex justify-between font-mono text-xs">
              <span className="uppercase tracking-[0.08em] text-aero-muted">Count</span>
              <span className="font-semibold tabular-nums text-aero-ink">{count}</span>
            </div>
            <input
              type="range"
              min={1}
              max={50}
              value={count}
              onChange={(e) => {
                const v = Number(e.target.value);
                setCount(v);
                run(v, uppercase, removeHyphens);
              }}
              className="w-full accent-[var(--aero-accent)]"
            />
          </label>
          <div className="divide-y divide-aero-divider">
            <ToggleSwitch
              checked={uppercase}
              onChange={(v) => {
                setUppercase(v);
                run(count, v, removeHyphens);
              }}
              label="Uppercase"
            />
            <ToggleSwitch
              checked={removeHyphens}
              onChange={(v) => {
                setRemoveHyphens(v);
                run(count, uppercase, v);
              }}
              label="Remove hyphens"
            />
          </div>
        </div>
        <div className="flex gap-2">
          <AeroButton variant="accent" size="sm" onClick={() => run()}>
            <RefreshCw className="h-3.5 w-3.5" /> Regenerate
          </AeroButton>
          <CopyButton text={output} label="Copy All" />
        </div>
        <textarea
          readOnly
          value={output}
          rows={Math.min(12, Math.max(4, count))}
          className="w-full rounded-xl border border-aero-divider bg-aero-bg p-3.5 font-mono text-xs leading-relaxed text-aero-ink focus:outline-none"
        />
      </AeroCard>
    </div>
  );
}

export function TimestampConverterTool() {
  const tool = toolById('timestamp_converter')!;
  const [epochInput, setEpochInput] = useState(() => String(Math.floor(Date.now() / 1000)));
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [dateInput, setDateInput] = useState(() => new Date().toISOString().slice(0, 16));

  useEffect(() => {
    const id = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, []);

  const parsed = useMemo(() => parseEpochTimestamp(epochInput), [epochInput]);
  const dateEpoch = useMemo(() => {
    const d = new Date(dateInput);
    if (Number.isNaN(d.getTime())) return null;
    return { seconds: Math.floor(d.getTime() / 1000), millis: d.getTime() };
  }, [dateInput]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">Current Unix Epoch</div>
          <div className="font-mono text-2xl font-bold tabular-nums text-aero-ink">
            {Math.floor(nowMs / 1000)}
          </div>
        </div>
        <div className="flex gap-2">
          <AeroButton variant="secondary" size="sm" onClick={() => setEpochInput(String(Math.floor(nowMs / 1000)))}>
            Use Seconds
          </AeroButton>
          <AeroButton variant="secondary" size="sm" onClick={() => setEpochInput(String(nowMs))}>
            Use Millis
          </AeroButton>
        </div>
      </AeroCard>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-3">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Epoch → Date</div>
          <input
            type="text"
            value={epochInput}
            onChange={(e) => setEpochInput(e.target.value)}
            placeholder="Seconds or milliseconds"
            className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-sm tabular-nums text-aero-ink focus:border-aero-accent focus:outline-none"
          />
          {parsed.error ? (
            <div className="text-xs text-aero-accent">{parsed.error}</div>
          ) : (
            <div className="space-y-2 text-sm">
              <div className="flex justify-between gap-2 border-b border-aero-divider py-1.5">
                <span className="text-aero-muted">Detected</span>
                <span className="font-mono font-medium text-aero-ink">{parsed.unitDetected}</span>
              </div>
              <div className="flex justify-between gap-2 border-b border-aero-divider py-1.5">
                <span className="text-aero-muted">UTC (ISO)</span>
                <span className="font-mono font-medium tabular-nums text-aero-ink">{parsed.utc}</span>
              </div>
              <div className="flex justify-between gap-2 border-b border-aero-divider py-1.5">
                <span className="text-aero-muted">Local</span>
                <span className="text-right font-mono text-xs text-aero-ink">{parsed.local}</span>
              </div>
              <div className="flex justify-between gap-2 py-1.5">
                <span className="text-aero-muted">Milliseconds</span>
                <span className="font-mono tabular-nums text-aero-ink">{parsed.millis}</span>
              </div>
            </div>
          )}
        </AeroCard>

        <AeroCard className="space-y-3">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Date → Epoch</div>
          <input
            type="datetime-local"
            value={dateInput}
            onChange={(e) => setDateInput(e.target.value)}
            className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
          />
          {dateEpoch && (
            <div className="space-y-2 pt-1 text-sm">
              <div className="flex items-center justify-between border-b border-aero-divider py-1.5">
                <span className="text-aero-muted">Seconds</span>
                <div className="flex items-center gap-2">
                  <span className="font-mono font-semibold tabular-nums text-aero-ink">{dateEpoch.seconds}</span>
                  <CopyButton text={String(dateEpoch.seconds)} label="Copy" />
                </div>
              </div>
              <div className="flex items-center justify-between py-1.5">
                <span className="text-aero-muted">Milliseconds</span>
                <div className="flex items-center gap-2">
                  <span className="font-mono font-semibold tabular-nums text-aero-ink">{dateEpoch.millis}</span>
                  <CopyButton text={String(dateEpoch.millis)} label="Copy" />
                </div>
              </div>
            </div>
          )}
        </AeroCard>
      </div>
    </div>
  );
}

export function Base64EncoderTool() {
  const tool = toolById('base64_encoder')!;
  const [input, setInput] = useState('AeroKit Utility Toolbox');
  const [decodeMode, setDecodeMode] = useState(false);
  const [urlSafe, setUrlSafe] = useState(false);

  useEffect(() => {
    const h = consumeHandoff('base64_encoder');
    if (h?.text) {
      setInput(h.text);
      if (typeof h.base64DecodeHint === 'boolean') setDecodeMode(h.base64DecodeHint);
    }
  }, []);

  const result = useMemo(() => transformBase64(input, decodeMode, urlSafe), [input, decodeMode, urlSafe]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <div className="flex flex-wrap items-center gap-2">
        <AeroChip label="Encode" selected={!decodeMode} onClick={() => setDecodeMode(false)} />
        <AeroChip label="Decode" selected={decodeMode} onClick={() => setDecodeMode(true)} />
        <AeroChip label={urlSafe ? 'URL-Safe: ON' : 'Standard'} selected={urlSafe} onClick={() => setUrlSafe(!urlSafe)} />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">
            {decodeMode ? 'Base64 Input' : 'Plain UTF-8 Text'}
          </div>
          <textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            rows={9}
            className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-xs text-aero-ink focus:border-aero-accent focus:outline-none"
          />
        </AeroCard>
        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">
            {decodeMode ? 'Decoded Text' : 'Encoded Base64'}
          </div>
          {result.error ? (
            <div className="rounded-xl border border-aero-accent/40 bg-aero-accent/10 p-3 font-mono text-xs text-aero-accent">
              {result.error}
            </div>
          ) : (
            <textarea
              readOnly
              value={result.output}
              rows={9}
              className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-xs text-aero-ink focus:outline-none"
            />
          )}
          <div className="flex gap-2">
            <CopyButton text={result.output} />
            <AeroButton
              variant="secondary"
              size="sm"
              disabled={!result.output}
              onClick={() => {
                setInput(result.output);
                setDecodeMode(!decodeMode);
              }}
            >
              Swap Mode
            </AeroButton>
          </div>
        </AeroCard>
      </div>
    </div>
  );
}
