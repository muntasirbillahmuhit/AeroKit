import React, { useEffect, useMemo, useState } from 'react';
import { ArrowRight, Plus, Trash2 } from 'lucide-react';
import { CASE_MODES, analyzeText, cleanText, convertCase } from '../../data/logic/textTools';
import { consumeHandoff, loadNotes, publishHandoff, saveNotes } from '../../data/storage';
import { toolById } from '../../data/toolRegistry';
import type { NoteItem } from '../../data/types';
import { useAero } from '../../state/AeroContext';
import { AeroButton, AeroCard, AeroChip, CopyButton, ToggleSwitch, ToolScreenHeader } from '../AeroUI';

export function WordCounterTool() {
  const tool = toolById('word_counter')!;
  const { openTool } = useAero();
  const [text, setText] = useState('');

  useEffect(() => {
    const h = consumeHandoff('word_counter');
    if (h?.text) setText(h.text);
  }, []);

  const stats = useMemo(() => analyzeText(text), [text]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
        {[
          ['Words', stats.words],
          ['Characters', stats.characters],
          ['No Spaces', stats.charsNoSpaces],
          ['Sentences', stats.sentences],
          ['Lines', stats.lines],
          ['Read Time', stats.readTimeLabel],
        ].map(([label, value]) => (
          <AeroCard key={String(label)} className="p-3.5">
            <div className="font-mono text-2xl font-bold tabular-nums text-aero-ink">{value}</div>
            <div className="mt-0.5 font-mono text-[10px] uppercase tracking-[0.08em] text-aero-muted">
              {label}
            </div>
          </AeroCard>
        ))}
      </div>

      <AeroCard className="space-y-3">
        <textarea
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Paste or type text here to analyze…"
          rows={10}
          className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3.5 text-sm leading-relaxed text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
        />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap gap-2">
            <CopyButton text={text} />
            <AeroButton
              variant="secondary"
              size="sm"
              disabled={!text}
              onClick={() => {
                publishHandoff({ targetToolId: 'case_converter', text });
                openTool('case_converter');
              }}
            >
              Case Converter <ArrowRight className="h-3.5 w-3.5" />
            </AeroButton>
            <AeroButton
              variant="secondary"
              size="sm"
              disabled={!text}
              onClick={() => {
                publishHandoff({ targetToolId: 'text_cleaner', text });
                openTool('text_cleaner');
              }}
            >
              Clean Text <ArrowRight className="h-3.5 w-3.5" />
            </AeroButton>
          </div>
          <AeroButton variant="ghost" size="sm" onClick={() => setText('')}>
            Clear
          </AeroButton>
        </div>
      </AeroCard>
    </div>
  );
}

export function CaseConverterTool() {
  const tool = toolById('case_converter')!;
  const [input, setInput] = useState('');
  const [mode, setMode] = useState<string>(CASE_MODES[0]);

  useEffect(() => {
    const h = consumeHandoff('case_converter');
    if (h?.text) setInput(h.text);
  }, []);

  const output = useMemo(() => convertCase(input, mode), [input, mode]);

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <div className="flex flex-wrap gap-2">
        {CASE_MODES.map((m) => (
          <AeroChip key={m} label={m} selected={mode === m} onClick={() => setMode(m)} />
        ))}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Input</div>
          <textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Enter text to transform…"
            rows={8}
            className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 text-sm text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
          />
          <div className="flex gap-2">
            <AeroButton variant="ghost" size="sm" onClick={() => setInput('')}>
              Clear
            </AeroButton>
          </div>
        </AeroCard>

        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Output · {mode}</div>
          <textarea
            readOnly
            value={output}
            rows={8}
            placeholder="Transformed output appears here…"
            className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-sm text-aero-ink placeholder:text-aero-muted focus:outline-none"
          />
          <div className="flex gap-2">
            <CopyButton text={output} />
            <AeroButton variant="secondary" size="sm" disabled={!output} onClick={() => setInput(output)}>
              Use as Input
            </AeroButton>
          </div>
        </AeroCard>
      </div>
    </div>
  );
}

export function TextCleanerTool() {
  const tool = toolById('text_cleaner')!;
  const [input, setInput] = useState('');
  const [trimSpaces, setTrimSpaces] = useState(true);
  const [removeBlankLines, setRemoveBlankLines] = useState(true);
  const [deduplicateLines, setDeduplicateLines] = useState(false);
  const [sortLines, setSortLines] = useState(false);

  useEffect(() => {
    const h = consumeHandoff('text_cleaner');
    if (h?.text) setInput(h.text);
  }, []);

  const output = useMemo(
    () => cleanText(input, { trimSpaces, removeBlankLines, deduplicateLines, sortLines }),
    [input, trimSpaces, removeBlankLines, deduplicateLines, sortLines],
  );

  return (
    <div className="space-y-5">
      <ToolScreenHeader tool={tool} />
      <AeroCard className="grid divide-y divide-aero-divider sm:grid-cols-2 sm:gap-x-8 sm:divide-y-0">
        <ToggleSwitch checked={trimSpaces} onChange={setTrimSpaces} label="Trim & collapse spaces" />
        <ToggleSwitch checked={removeBlankLines} onChange={setRemoveBlankLines} label="Remove blank lines" />
        <ToggleSwitch checked={deduplicateLines} onChange={setDeduplicateLines} label="Deduplicate lines" />
        <ToggleSwitch checked={sortLines} onChange={setSortLines} label="Sort lines A–Z" />
      </AeroCard>

      <div className="grid gap-4 lg:grid-cols-2">
        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Raw Text</div>
          <textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            rows={9}
            placeholder="Paste messy lines here…"
            className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 text-sm text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
          />
        </AeroCard>
        <AeroCard className="space-y-2.5">
          <div className="font-mono text-xs uppercase tracking-[0.08em] text-aero-muted">Cleaned Output</div>
          <textarea
            readOnly
            value={output}
            rows={9}
            className="w-full resize-y rounded-xl border border-aero-divider bg-aero-bg p-3 font-mono text-sm text-aero-ink focus:outline-none"
          />
          <CopyButton text={output} />
        </AeroCard>
      </div>
    </div>
  );
}

export function QuickNotesTool() {
  const tool = toolById('quick_notes')!;
  const { showToast, openTool } = useAero();
  const [notes, setNotes] = useState<NoteItem[]>(() => loadNotes());
  const [activeId, setActiveId] = useState<string | null>(() => loadNotes()[0]?.id ?? null);
  const [search, setSearch] = useState('');

  useEffect(() => {
    const h = consumeHandoff('quick_notes');
    if (h?.text) {
      const note: NoteItem = {
        id: crypto.randomUUID(),
        title: h.titleHint ?? 'Imported Note',
        content: h.text,
        updatedAt: Date.now(),
      };
      setNotes((prev) => {
        const next = [note, ...prev];
        saveNotes(next);
        return next;
      });
      setActiveId(note.id);
    }
  }, []);

  const persist = (next: NoteItem[]) => {
    setNotes(next);
    saveNotes(next);
  };

  const createNote = () => {
    const note: NoteItem = {
      id: crypto.randomUUID(),
      title: 'Untitled note',
      content: '',
      updatedAt: Date.now(),
    };
    persist([note, ...notes]);
    setActiveId(note.id);
  };

  const updateNote = (id: string, patch: Partial<NoteItem>) => {
    const next = notes
      .map((n) => (n.id === id ? { ...n, ...patch, updatedAt: Date.now() } : n))
      .sort((a, b) => b.updatedAt - a.updatedAt);
    persist(next);
  };

  const deleteNote = (id: string) => {
    const next = notes.filter((n) => n.id !== id);
    persist(next);
    if (activeId === id) setActiveId(next[0]?.id ?? null);
    showToast('Note deleted');
  };

  const filtered = notes.filter(
    (n) =>
      !search.trim() ||
      n.title.toLowerCase().includes(search.toLowerCase()) ||
      n.content.toLowerCase().includes(search.toLowerCase()),
  );
  const active = notes.find((n) => n.id === activeId) ?? null;

  return (
    <div className="space-y-5">
      <ToolScreenHeader
        tool={tool}
        extra={
          <AeroButton variant="accent" size="sm" onClick={createNote}>
            <Plus className="h-4 w-4" /> New Note
          </AeroButton>
        }
      />

      <div className="grid gap-4 lg:grid-cols-[280px_1fr]">
        <AeroCard className="space-y-3 p-3">
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search notes…"
            className="w-full rounded-lg border border-aero-divider bg-aero-bg px-3 py-2 text-xs text-aero-ink placeholder:text-aero-muted focus:border-aero-accent focus:outline-none"
          />
          {filtered.length === 0 ? (
            <p className="py-6 text-center text-xs text-aero-muted">No notes yet.</p>
          ) : (
            <div className="max-h-[420px] space-y-1 overflow-y-auto">
              {filtered.map((n) => (
                <button
                  key={n.id}
                  type="button"
                  onClick={() => setActiveId(n.id)}
                  className={`w-full rounded-xl border px-3 py-2.5 text-left transition-colors ${
                    n.id === activeId
                      ? 'border-aero-accent/45 bg-aero-surface-2'
                      : 'border-transparent hover:bg-aero-surface-2/60'
                  }`}
                >
                  <div className="truncate text-sm font-semibold text-aero-ink">{n.title || 'Untitled'}</div>
                  <div className="truncate text-xs text-aero-muted">{n.content || 'Empty note'}</div>
                </button>
              ))}
            </div>
          )}
        </AeroCard>

        <AeroCard className="flex flex-col space-y-3">
          {active ? (
            <>
              <input
                type="text"
                value={active.title}
                onChange={(e) => updateNote(active.id, { title: e.target.value })}
                placeholder="Note title"
                className="w-full border-b border-aero-divider bg-transparent pb-2 text-lg font-semibold text-aero-ink focus:border-aero-accent focus:outline-none"
              />
              <textarea
                value={active.content}
                onChange={(e) => updateNote(active.id, { content: e.target.value })}
                placeholder="Write your note here… Changes save automatically."
                rows={12}
                className="w-full flex-1 resize-y bg-transparent text-sm leading-relaxed text-aero-ink placeholder:text-aero-muted focus:outline-none"
              />
              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-aero-divider pt-3">
                <div className="flex flex-wrap gap-2">
                  <CopyButton text={active.content} />
                  <AeroButton
                    variant="secondary"
                    size="sm"
                    disabled={!active.content}
                    onClick={() => {
                      publishHandoff({ targetToolId: 'word_counter', text: active.content });
                      openTool('word_counter');
                    }}
                  >
                    Word Count
                  </AeroButton>
                </div>
                <AeroButton variant="danger" size="sm" onClick={() => deleteNote(active.id)}>
                  <Trash2 className="h-3.5 w-3.5" /> Delete
                </AeroButton>
              </div>
            </>
          ) : (
            <div className="flex flex-col items-center justify-center py-16 text-center">
              <p className="text-sm text-aero-muted">Create a note or select one from the list.</p>
              <AeroButton variant="secondary" size="sm" className="mt-3" onClick={createNote}>
                <Plus className="h-3.5 w-3.5" /> Create Note
              </AeroButton>
            </div>
          )}
        </AeroCard>
      </div>
    </div>
  );
}
