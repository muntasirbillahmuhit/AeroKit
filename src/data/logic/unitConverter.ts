export type ConverterCategoryId = 'length' | 'weight' | 'temperature' | 'currency';

export interface UnitDef {
  code: string;
  name: string;
  symbol: string;
  toBaseFactor: number;
}

export const LENGTH_UNITS: UnitDef[] = [
  { code: 'km', name: 'Kilometer', symbol: 'km', toBaseFactor: 1000.0 },
  { code: 'm', name: 'Meter', symbol: 'm', toBaseFactor: 1.0 },
  { code: 'cm', name: 'Centimeter', symbol: 'cm', toBaseFactor: 0.01 },
  { code: 'mm', name: 'Millimeter', symbol: 'mm', toBaseFactor: 0.001 },
  { code: 'um', name: 'Micrometer', symbol: 'µm', toBaseFactor: 1e-6 },
  { code: 'mi', name: 'Mile', symbol: 'mi', toBaseFactor: 1609.344 },
  { code: 'yd', name: 'Yard', symbol: 'yd', toBaseFactor: 0.9144 },
  { code: 'ft', name: 'Foot', symbol: 'ft', toBaseFactor: 0.3048 },
  { code: 'in', name: 'Inch', symbol: 'in', toBaseFactor: 0.0254 },
  { code: 'nmi', name: 'Nautical Mile', symbol: 'nmi', toBaseFactor: 1852.0 },
];

export const WEIGHT_UNITS: UnitDef[] = [
  { code: 'kg', name: 'Kilogram', symbol: 'kg', toBaseFactor: 1.0 },
  { code: 'g', name: 'Gram', symbol: 'g', toBaseFactor: 0.001 },
  { code: 'mg', name: 'Milligram', symbol: 'mg', toBaseFactor: 1e-6 },
  { code: 't', name: 'Metric Ton', symbol: 't', toBaseFactor: 1000.0 },
  { code: 'lb', name: 'Pound', symbol: 'lb', toBaseFactor: 0.45359237 },
  { code: 'oz', name: 'Ounce', symbol: 'oz', toBaseFactor: 0.028349523125 },
  { code: 'st', name: 'Stone', symbol: 'st', toBaseFactor: 6.35029318 },
];

export const TEMPERATURE_UNITS: UnitDef[] = [
  { code: 'C', name: 'Celsius', symbol: '°C', toBaseFactor: 1 },
  { code: 'F', name: 'Fahrenheit', symbol: '°F', toBaseFactor: 1 },
  { code: 'K', name: 'Kelvin', symbol: 'K', toBaseFactor: 1 },
];

export function unitsFor(category: ConverterCategoryId): UnitDef[] {
  if (category === 'length') return LENGTH_UNITS;
  if (category === 'weight') return WEIGHT_UNITS;
  if (category === 'temperature') return TEMPERATURE_UNITS;
  return [];
}

export function convertUnit(
  category: ConverterCategoryId,
  value: number,
  fromCode: string,
  toCode: string,
): number {
  if (fromCode === toCode) return value;
  if (category === 'temperature') return convertTemperature(value, fromCode, toCode);
  const units = unitsFor(category);
  const from = units.find((u) => u.code === fromCode);
  const to = units.find((u) => u.code === toCode);
  if (!from || !to) return value;
  return (value * from.toBaseFactor) / to.toBaseFactor;
}

export function convertTemperature(value: number, fromCode: string, toCode: string): number {
  if (fromCode === toCode) return value;
  let celsius = value;
  if (fromCode === 'F') celsius = ((value - 32) * 5) / 9;
  else if (fromCode === 'K') celsius = value - 273.15;

  if (toCode === 'F') return (celsius * 9) / 5 + 32;
  if (toCode === 'K') return celsius + 273.15;
  return celsius;
}

export function formatValue(value: number, maxDecimals = 6): string {
  if (!Number.isFinite(value)) return '0';
  const clean = Math.abs(value) < 1e-12 ? 0 : value;
  if (clean !== 0 && (Math.abs(clean) >= 1e12 || Math.abs(clean) < 1e-6)) {
    return clean.toExponential(4);
  }
  const fixed = clean.toFixed(maxDecimals);
  return fixed.includes('.') ? fixed.replace(/\.?0+$/, '') : fixed;
}

export interface CurrencyInfo {
  code: string;
  name: string;
  symbol: string;
}

export const SUPPORTED_CURRENCIES: CurrencyInfo[] = [
  { code: 'USD', name: 'US Dollar', symbol: '$' },
  { code: 'EUR', name: 'Euro', symbol: '€' },
  { code: 'GBP', name: 'British Pound', symbol: '£' },
  { code: 'BDT', name: 'Bangladeshi Taka', symbol: '৳' },
  { code: 'INR', name: 'Indian Rupee', symbol: '₹' },
  { code: 'JPY', name: 'Japanese Yen', symbol: '¥' },
  { code: 'CAD', name: 'Canadian Dollar', symbol: 'C$' },
  { code: 'AUD', name: 'Australian Dollar', symbol: 'A$' },
  { code: 'CHF', name: 'Swiss Franc', symbol: 'CHF' },
  { code: 'CNY', name: 'Chinese Yuan', symbol: '¥' },
  { code: 'SAR', name: 'Saudi Riyal', symbol: '﷼' },
  { code: 'AED', name: 'UAE Dirham', symbol: 'د.إ' },
  { code: 'SGD', name: 'Singapore Dollar', symbol: 'S$' },
  { code: 'KRW', name: 'South Korean Won', symbol: '₩' },
  { code: 'MYR', name: 'Malaysian Ringgit', symbol: 'RM' },
  { code: 'THB', name: 'Thai Baht', symbol: '฿' },
  { code: 'IDR', name: 'Indonesian Rupiah', symbol: 'Rp' },
  { code: 'TRY', name: 'Turkish Lira', symbol: '₺' },
  { code: 'PKR', name: 'Pakistani Rupee', symbol: '₨' },
  { code: 'BRL', name: 'Brazilian Real', symbol: 'R$' },
  { code: 'MXN', name: 'Mexican Peso', symbol: 'MX$' },
  { code: 'ZAR', name: 'South African Rand', symbol: 'R' },
  { code: 'NZD', name: 'New Zealand Dollar', symbol: 'NZ$' },
  { code: 'SEK', name: 'Swedish Krona', symbol: 'kr' },
  { code: 'NOK', name: 'Norwegian Krone', symbol: 'kr' },
];

export const USD_BASELINE_RATES: Record<string, number> = {
  USD: 1.0, EUR: 0.92, GBP: 0.79, BDT: 119.5, INR: 84.8, JPY: 153.2,
  CAD: 1.42, AUD: 1.57, CHF: 0.89, CNY: 7.27, SAR: 3.75, AED: 3.67,
  SGD: 1.35, KRW: 1432.0, MYR: 4.44, THB: 34.1, IDR: 15950.0, TRY: 34.9,
  PKR: 278.0, BRL: 6.03, MXN: 20.15, ZAR: 17.85, NZD: 1.73, SEK: 10.95, NOK: 11.15,
};

export interface CurrencyRatesSnapshot {
  baseCode: string;
  rates: Record<string, number>;
  updatedAtMillis: number;
  source: 'Live Market Rates' | 'Cached Rates' | 'Offline Reference Rates';
}
