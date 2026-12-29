import { formatValue } from './unitConverter';

export interface AgeBreakdown {
  years: number;
  months: number;
  days: number;
  totalDays: number;
  daysUntilNextBirthday: number;
}

export interface PercentageOutcome {
  answerLabel: string;
  answerValue: string;
  summary: string;
  errorMessage?: string;
}

export function evaluateArithmeticExpression(raw: string): number {
  const sanitized = raw.replace(/×/g, '*').replace(/÷/g, '/').replace(/−/g, '-').replace(/\s+/g, '');
  if (!sanitized) throw new Error('Empty expression');
  let index = 0;

  function parseNumber(): number {
    const start = index;
    if (index < sanitized.length && (sanitized[index] === '+' || sanitized[index] === '-')) {
      index++;
    }
    let hasDigit = false;
    while (index < sanitized.length && ((sanitized[index] >= '0' && sanitized[index] <= '9') || sanitized[index] === '.')) {
      if (sanitized[index] >= '0' && sanitized[index] <= '9') hasDigit = true;
      index++;
    }
    if (hasDigit && index < sanitized.length && (sanitized[index] === 'e' || sanitized[index] === 'E')) {
      const expStart = index;
      index++;
      if (index < sanitized.length && (sanitized[index] === '+' || sanitized[index] === '-')) index++;
      let expDigits = false;
      while (index < sanitized.length && sanitized[index] >= '0' && sanitized[index] <= '9') {
        expDigits = true;
        index++;
      }
      if (!expDigits) index = expStart;
    }
    if (!hasDigit) throw new Error(`Expected number at index ${start}`);
    let value = Number(sanitized.slice(start, index));
    if (!Number.isFinite(value)) throw new Error('Invalid number');
    if (index < sanitized.length && sanitized[index] === '%') {
      value /= 100;
      index++;
    }
    return value;
  }

  function parseTerm(): number {
    let value = parseNumber();
    while (index < sanitized.length) {
      const op = sanitized[index];
      if (op === '*' || op === '/') {
        index++;
        const rhs = parseNumber();
        if (op === '*') value *= rhs;
        else {
          if (rhs === 0) throw new Error('Division by zero');
          value /= rhs;
        }
        if (!Number.isFinite(value)) throw new Error('Result overflow');
      } else break;
    }
    return value;
  }

  function parseExpr(): number {
    let value = parseTerm();
    while (index < sanitized.length) {
      const op = sanitized[index];
      if (op === '+' || op === '-') {
        index++;
        const rhs = parseTerm();
        value = op === '+' ? value + rhs : value - rhs;
        if (!Number.isFinite(value)) throw new Error('Result overflow');
      } else break;
    }
    return value;
  }

  const out = parseExpr();
  if (index !== sanitized.length) throw new Error('Unexpected trailing character');
  if (!Number.isFinite(out)) throw new Error('Result overflow');
  return out;
}

export function formatEvaluation(expr: string): string | null {
  if (!expr.trim()) return '0';
  try {
    return formatValue(evaluateArithmeticExpression(expr), 8);
  } catch {
    return null;
  }
}

export function evaluateForLivePreview(expr: string): string | null {
  if (!expr.trim()) return '0';
  const trimmed = /[+\-×÷]$/.test(expr) ? expr.slice(0, -1) : expr;
  if (!trimmed.trim()) return '0';
  return formatEvaluation(trimmed);
}

export function calculatePercentage(mode: 0 | 1 | 2, rawA: string, rawB: string): PercentageOutcome {
  const label = mode === 0 ? 'Result' : mode === 1 ? 'Percentage' : 'Percentage Change';
  const aParsed = rawA.trim() === '' ? 0 : Number(rawA.trim());
  const bParsed = rawB.trim() === '' ? 0 : Number(rawB.trim());
  if (!Number.isFinite(aParsed) || !Number.isFinite(bParsed)) {
    return { answerLabel: label, answerValue: '—', summary: 'Enter valid numeric values.', errorMessage: 'Enter valid numeric values.' };
  }
  const aText = rawA || '0';
  const bText = rawB || '0';
  if (mode === 0) {
    const res = (aParsed / 100) * bParsed;
    if (!Number.isFinite(res)) return { answerLabel: label, answerValue: '—', summary: 'Result exceeds range.', errorMessage: 'Result exceeds numeric range.' };
    const fmt = formatValue(res, 4);
    return { answerLabel: label, answerValue: fmt, summary: `${aText}% of ${bText} = ${fmt}` };
  }
  if (mode === 1) {
    if (bParsed === 0) return { answerLabel: label, answerValue: '—', summary: 'Whole value (Y) cannot be zero.', errorMessage: 'Whole value (Y) cannot be zero when computing X / Y %.' };
    const res = (aParsed / bParsed) * 100;
    const fmt = formatValue(res, 4);
    return { answerLabel: label, answerValue: `${fmt}%`, summary: `${aText} is ${fmt}% of ${bText}` };
  }
  if (aParsed === 0) return { answerLabel: label, answerValue: '—', summary: 'Initial value cannot be zero.', errorMessage: 'Initial value cannot be zero when computing percentage change.' };
  const res = ((bParsed - aParsed) / aParsed) * 100;
  const sign = res >= 0 ? '+' : '';
  const fmt = formatValue(res, 4);
  return { answerLabel: label, answerValue: `${sign}${fmt}%`, summary: `From ${aText} to ${bText} is ${sign}${fmt}%` };
}

export function calculateAgeBreakdown(year: number, monthOneBased: number, day: number): AgeBreakdown | null {
  if (year < 1900 || monthOneBased < 1 || monthOneBased > 12 || day < 1 || day > 31) return null;
  const dob = new Date(year, monthOneBased - 1, day);
  if (dob.getFullYear() !== year || dob.getMonth() !== monthOneBased - 1 || dob.getDate() !== day) return null;
  const now = new Date();
  now.setHours(0, 0, 0, 0);
  dob.setHours(0, 0, 0, 0);
  if (dob > now) return null;

  let years = now.getFullYear() - dob.getFullYear();
  let months = now.getMonth() - dob.getMonth();
  let days = now.getDate() - dob.getDate();

  if (days < 0) {
    months -= 1;
    const daysInPrevMonth = new Date(now.getFullYear(), now.getMonth(), 0).getDate();
    days += daysInPrevMonth;
  }
  if (months < 0) {
    years -= 1;
    months += 12;
  }

  const msPerDay = 86_400_000;
  const utcNow = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  const utcDob = Date.UTC(year, monthOneBased - 1, day);
  const totalDays = Math.max(0, Math.floor((utcNow - utcDob) / msPerDay));

  let nextBdayYear = now.getFullYear();
  let utcNext = Date.UTC(nextBdayYear, monthOneBased - 1, day);
  if (utcNext < utcNow) {
    nextBdayYear += 1;
    utcNext = Date.UTC(nextBdayYear, monthOneBased - 1, day);
  }
  const daysUntilNextBirthday = Math.max(0, Math.round((utcNext - utcNow) / msPerDay));

  return { years, months, days, totalDays, daysUntilNextBirthday };
}
