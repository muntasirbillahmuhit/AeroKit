import React, { useState } from 'react';
import { PDFDocument, degrees } from 'pdf-lib';
import { Download, Trash2, Upload } from 'lucide-react';
import { downloadBlob, formatBytes } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, ToolScreenHeader } from '../AeroUI';

function parsePageRange(input: string, maxPage: number): number[] {
  const result = new Set<number>();
  for (const part of input.split(',')) {
    const trimmed = part.trim();
    if (!trimmed) continue;
    const range = trimmed.match(/^(\d+)\s*-\s*(\d+)$/);
    if (range) {
      const a = Math.max(1, Number(range[1]));
      const b = Math.min(maxPage, Number(range[2]));
      for (let i = Math.min(a, b); i <= Math.max(a, b); i++) result.add(i - 1);
    } else if (/^\d+$/.test(trimmed)) {
      const n = Number(trimmed);
      if (n >= 1 && n <= maxPage) result.add(n - 1);
    }
  }
  return Array.from(result).sort((a, b) => a - b);
}

export function MergePdfTool() {
  const tool = toolById('merge_pdf')!;
  const { showToast } = useAero();
  const [files, setFiles] = useState<File[]>([]);
  const [busy, setBusy] = useState(false);

  const addFiles = (list: FileList | null) => {
    if (!list) return;
    const pdfs = Array.from(list).filter((f) => f.type === 'application/pdf' || f.name.toLowerCase().endsWith('.pdf'));
    setFiles((prev) => [...prev, ...pdfs]);
  };

  const merge = async () => {
    if (files.length < 2) {
      showToast('Select at least 2 PDF files to merge', 'error');
      return;
    }
    setBusy(true);
    try {
      const merged = await PDFDocument.create();
      for (const file of files) {
        const bytes = await file.arrayBuffer();
        const doc = await PDFDocument.load(bytes);
        const copied = await merged.copyPages(doc, doc.getPageIndices());
        copied.forEach((p) => merged.addPage(p));
      }
      const out = await merged.save();
      downloadBlob(new Blob([new Uint8Array(out)], { type: 'application/pdf' }), 'aerokit_merged.pdf');
      showToast('Merged PDF downloaded', 'ok');
    } catch (e) {
      showToast(e instanceof Error ? e.message : 'Failed to merge PDFs', 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 px-4 py-2 text-sm font-medium text-aero-ink hover:border-aero-accent/50">
            <Upload className="h-4 w-4" /> Add PDF Files
            <input type="file" accept="application/pdf" multiple className="hidden" onChange={(e) => addFiles(e.target.files)} />
          </label>
          <AeroButton variant="accent" onClick={merge} disabled={files.length < 2 || busy}>
            <Download className="h-4 w-4" /> {busy ? 'Merging…' : `Merge ${files.length} PDFs`}
          </AeroButton>
        </div>
        {files.length === 0 ? (
          <p className="py-8 text-center text-sm text-aero-muted">All PDF merging happens locally inside your browser.</p>
        ) : (
          <div className="divide-y divide-aero-divider rounded-xl border border-aero-divider bg-aero-bg">
            {files.map((f, i) => (
              <div key={`${f.name}-${i}`} className="flex items-center justify-between gap-3 px-3.5 py-2.5">
                <div className="min-w-0">
                  <div className="truncate text-sm font-medium text-aero-ink">{i + 1}. {f.name}</div>
                  <div className="font-mono text-xs text-aero-muted tabular-nums">{formatBytes(f.size)}</div>
                </div>
                <button
                  type="button"
                  onClick={() => setFiles((prev) => prev.filter((_, idx) => idx !== i))}
                  className="flex h-8 w-8 items-center justify-center rounded-lg text-aero-muted hover:text-aero-accent"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            ))}
          </div>
        )}
      </AeroCard>
    </div>
  );
}

export function SplitPdfTool() {
  const tool = toolById('split_pdf')!;
  const { showToast } = useAero();
  const [file, setFile] = useState<File | null>(null);
  const [pageCount, setPageCount] = useState(0);
  const [range, setRange] = useState('1');
  const [busy, setBusy] = useState(false);

  const pickFile = async (f: File | undefined) => {
    if (!f) return;
    try {
      const doc = await PDFDocument.load(await f.arrayBuffer());
      setFile(f);
      setPageCount(doc.getPageCount());
      setRange(doc.getPageCount() > 1 ? `1-${Math.min(2, doc.getPageCount())}` : '1');
    } catch {
      showToast('Unable to read PDF file', 'error');
    }
  };

  const extract = async () => {
    if (!file) return;
    const indices = parsePageRange(range, pageCount);
    if (indices.length === 0) {
      showToast('Enter a valid page range (e.g. 1-3, 5)', 'error');
      return;
    }
    setBusy(true);
    try {
      const src = await PDFDocument.load(await file.arrayBuffer());
      const outDoc = await PDFDocument.create();
      const copied = await outDoc.copyPages(src, indices);
      copied.forEach((p) => outDoc.addPage(p));
      const bytes = await outDoc.save();
      downloadBlob(new Blob([new Uint8Array(bytes)], { type: 'application/pdf' }), `aerokit_split_${indices.length}p.pdf`);
      showToast(`Extracted ${indices.length} page(s)`, 'ok');
    } catch {
      showToast('Failed to split PDF', 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 px-4 py-2 text-sm font-medium text-aero-ink hover:border-aero-accent/50">
            <Upload className="h-4 w-4" /> Select PDF
            <input type="file" accept="application/pdf" className="hidden" onChange={(e) => pickFile(e.target.files?.[0])} />
          </label>
          {file && (
            <span className="font-mono text-xs text-aero-muted tabular-nums">
              {file.name} · {pageCount} pages
            </span>
          )}
        </div>
        <label className="block space-y-1.5">
          <span className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Pages to Extract</span>
          <input
            type="text"
            value={range}
            onChange={(e) => setRange(e.target.value)}
            placeholder="e.g. 1-3, 5"
            className="w-full rounded-xl border border-aero-divider bg-aero-bg px-3.5 py-2.5 font-mono text-sm text-aero-ink focus:border-aero-accent focus:outline-none"
          />
        </label>
        <AeroButton variant="accent" onClick={extract} disabled={!file || busy}>
          <Download className="h-4 w-4" /> {busy ? 'Extracting…' : 'Extract Pages'}
        </AeroButton>
      </AeroCard>
    </div>
  );
}

export function ImagesToPdfTool() {
  const tool = toolById('images_to_pdf')!;
  const { showToast } = useAero();
  const [files, setFiles] = useState<File[]>([]);
  const [busy, setBusy] = useState(false);

  const convert = async () => {
    if (files.length === 0) return;
    setBusy(true);
    try {
      const pdf = await PDFDocument.create();
      for (const file of files) {
        const bytes = await file.arrayBuffer();
        const lower = file.name.toLowerCase();
        const embedded =
          file.type === 'image/png' || lower.endsWith('.png')
            ? await pdf.embedPng(bytes)
            : await pdf.embedJpg(bytes).catch(async () => {
                // Convert WebP/other images to JPEG via Canvas
                const bmp = await createImageBitmap(file);
                const c = document.createElement('canvas');
                c.width = bmp.width;
                c.height = bmp.height;
                const ctx = c.getContext('2d')!;
                ctx.fillStyle = '#FFFFFF';
                ctx.fillRect(0, 0, c.width, c.height);
                ctx.drawImage(bmp, 0, 0);
                const blob = await new Promise<Blob>((res) => c.toBlob((b) => res(b!), 'image/jpeg', 0.92));
                return pdf.embedJpg(await blob.arrayBuffer());
              });
        const page = pdf.addPage([embedded.width, embedded.height]);
        page.drawImage(embedded, { x: 0, y: 0, width: embedded.width, height: embedded.height });
      }
      const out = await pdf.save();
      downloadBlob(new Blob([new Uint8Array(out)], { type: 'application/pdf' }), 'aerokit_images.pdf');
      showToast(`Created ${files.length}-page PDF`, 'ok');
    } catch (e) {
      showToast(e instanceof Error ? e.message : 'Unable to convert images', 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 px-4 py-2 text-sm font-medium text-aero-ink hover:border-aero-accent/50">
            <Upload className="h-4 w-4" /> Add Photos
            <input
              type="file"
              accept="image/*"
              multiple
              className="hidden"
              onChange={(e) => e.target.files && setFiles((prev) => [...prev, ...Array.from(e.target.files!)])}
            />
          </label>
          <AeroButton variant="accent" onClick={convert} disabled={files.length === 0 || busy}>
            <Download className="h-4 w-4" /> {busy ? 'Building PDF…' : `Create PDF (${files.length})`}
          </AeroButton>
        </div>
        {files.length === 0 ? (
          <p className="py-8 text-center text-sm text-aero-muted">Select one or more JPG, PNG, or WebP images.</p>
        ) : (
          <div className="divide-y divide-aero-divider rounded-xl border border-aero-divider bg-aero-bg">
            {files.map((f, i) => (
              <div key={`${f.name}-${i}`} className="flex items-center justify-between gap-3 px-3.5 py-2.5">
                <div className="min-w-0">
                  <div className="truncate text-sm font-medium text-aero-ink">{i + 1}. {f.name}</div>
                  <div className="font-mono text-xs text-aero-muted tabular-nums">{formatBytes(f.size)}</div>
                </div>
                <button
                  type="button"
                  onClick={() => setFiles((prev) => prev.filter((_, idx) => idx !== i))}
                  className="flex h-8 w-8 items-center justify-center rounded-lg text-aero-muted hover:text-aero-accent"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            ))}
          </div>
        )}
      </AeroCard>
    </div>
  );
}

export function RotatePdfTool() {
  const tool = toolById('rotate_pdf')!;
  const { showToast } = useAero();
  const [file, setFile] = useState<File | null>(null);
  const [pageCount, setPageCount] = useState(0);
  const [angle, setAngle] = useState<90 | 180 | 270>(90);
  const [busy, setBusy] = useState(false);

  const pickFile = async (f: File | undefined) => {
    if (!f) return;
    try {
      const doc = await PDFDocument.load(await f.arrayBuffer());
      setFile(f);
      setPageCount(doc.getPageCount());
    } catch {
      showToast('Unable to read PDF file', 'error');
    }
  };

  const rotate = async () => {
    if (!file) return;
    setBusy(true);
    try {
      const doc = await PDFDocument.load(await file.arrayBuffer());
      doc.getPages().forEach((page) => {
        const cur = page.getRotation().angle;
        page.setRotation(degrees((cur + angle) % 360));
      });
      const out = await doc.save();
      downloadBlob(new Blob([new Uint8Array(out)], { type: 'application/pdf' }), `aerokit_rotated_${angle}.pdf`);
      showToast(`Rotated ${pageCount} page(s) by ${angle}°`, 'ok');
    } catch {
      showToast('Failed to rotate PDF', 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-aero-divider bg-aero-surface-2 px-4 py-2 text-sm font-medium text-aero-ink hover:border-aero-accent/50">
            <Upload className="h-4 w-4" /> Select PDF
            <input type="file" accept="application/pdf" className="hidden" onChange={(e) => pickFile(e.target.files?.[0])} />
          </label>
          {file && (
            <span className="font-mono text-xs text-aero-muted tabular-nums">
              {file.name} · {pageCount} pages
            </span>
          )}
        </div>
        <div className="flex gap-2">
          {([90, 180, 270] as const).map((a) => (
            <AeroChip key={a} label={`Rotate ${a}°`} selected={angle === a} onClick={() => setAngle(a)} />
          ))}
        </div>
        <AeroButton variant="accent" onClick={rotate} disabled={!file || busy}>
          <Download className="h-4 w-4" /> {busy ? 'Rotating…' : 'Rotate & Download'}
        </AeroButton>
      </AeroCard>
    </div>
  );
}
