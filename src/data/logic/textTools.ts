export interface WordStats {
  words: number;
  characters: number;
  charsNoSpaces: number;
  sentences: number;
  lines: number;
  readTimeLabel: string;
}

export const CASE_MODES = [
  'UPPERCASE',
  'lowercase',
  'Title Case',
  'Sentence case',
  'camelCase',
  'snake_case',
  'kebab-case',
] as const;

export function analyzeText(input: string): WordStats {
  if (!input) {
    return { words: 0, characters: 0, charsNoSpaces: 0, sentences: 0, lines: 0, readTimeLabel: '0s' };
  }
  const trimmed = input.trim();
  const words = trimmed ? trimmed.split(/\s+/).length : 0;
  const characters = input.length;
  const charsNoSpaces = input.replace(/\s+/g, '').length;
  const lines = input.split(/\r?\n/).length;
  const sentences = trimmed
    ? trimmed
        .replace(/(?<=\d)\.(?=\d)/g, '_')
        .split(/[.!?]+/)
        .filter((s) => /[a-zA-Z0-9]/.test(s)).length
    : 0;
  const readSeconds = words === 0 ? 0 : Math.ceil(words / 3.3);
  const readTimeLabel = readSeconds < 60 ? `${readSeconds}s` : `${Math.floor(readSeconds / 60)}m ${readSeconds % 60}s`;
  return { words, characters, charsNoSpaces, sentences, lines, readTimeLabel };
}

export function convertCase(text: string, mode: string): string {
  if (!text) return '';
  const words = text
    .trim()
    .split(/[\s_-]+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])/)
    .filter(Boolean);
  switch (mode) {
    case 'UPPERCASE':
      return text.toUpperCase();
    case 'lowercase':
      return text.toLowerCase();
    case 'Title Case':
      return words.map((w) => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase()).join(' ');
    case 'Sentence case': {
      const lowered = text.toLowerCase();
      let cap = true;
      let out = '';
      for (const ch of lowered) {
        if (cap && /[a-z]/i.test(ch)) {
          out += ch.toUpperCase();
          cap = false;
        } else {
          out += ch;
          if (ch === '.' || ch === '!' || ch === '?' || ch === '\n') cap = true;
          else if (cap && /[0-9]/.test(ch)) cap = false;
        }
      }
      return out;
    }
    case 'camelCase':
      return words
        .map((w, i) => (i === 0 ? w.toLowerCase() : w.charAt(0).toUpperCase() + w.slice(1).toLowerCase()))
        .join('');
    case 'snake_case':
      return words.map((w) => w.toLowerCase()).join('_');
    case 'kebab-case':
      return words.map((w) => w.toLowerCase()).join('-');
    default:
      return text;
  }
}

export function cleanText(
  input: string,
  opts: { trimSpaces: boolean; removeBlankLines: boolean; deduplicateLines: boolean; sortLines: boolean },
): string {
  if (!input) return '';
  let lines = input.split(/\r?\n/);
  if (opts.trimSpaces) lines = lines.map((l) => l.trim().replace(/\s+/g, ' '));
  if (opts.removeBlankLines) lines = lines.filter((l) => l.trim().length > 0);
  if (opts.deduplicateLines) lines = Array.from(new Set(lines));
  if (opts.sortLines) lines = [...lines].sort((a, b) => a.toLowerCase().localeCompare(b.toLowerCase()));
  return lines.join('\n');
}
