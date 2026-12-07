/* Date helpers shared by every screen (phone time zone). */
import { DAY_MS } from '../constants/time.ts';

export const pad2 = (n: number): string => String(n).padStart(2, '0');

/** YYYY-MM-DD in the phone time zone */
export function localDay(date: Date = new Date()): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

/** a date as the screens receive it: Date, ISO text or ms */
export type DateInput = Date | string | number;

/** HH:MM in the phone time zone */
export function localTime(value: DateInput): string {
  const date = new Date(value);
  return `${pad2(date.getHours())}:${pad2(date.getMinutes())}`;
}

/** HH:MM:SS in the phone time zone */
export const timeWithSeconds = (value: DateInput): string => {
  const date = new Date(value);
  return `${localTime(date)}:${pad2(date.getSeconds())}`;
};

/**
 * YYYY-MM-DD (or an ISO date-time, whose time is ignored) -> DD/MM/YYYY; empty for null/undefined/''.
 */
export const toBrDate = (date?: string | null): string => {
  if (!date) return '';
  // years past 9999 come signed ("+29405-11-11"): keep the whole year
  const parts = /^([+-]?\d{4,6})-(\d{2})-(\d{2})/.exec(String(date));
  return parts
    ? `${parts[3]}/${parts[2]}/${(parts[1] ?? '').replace(/^\+/, '')}`
    : String(date).slice(0, 10).split('-').reverse().join('/');
};

/** DD/MM/YYYY in the phone time zone ('' for an invalid date) */
export const brDate = (value: DateInput): string => {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '' : toBrDate(localDay(date));
};

/** date and time as the phone shows them in Portuguese ("24/11/2026, 10:05:03"; toLocaleString pt-BR) */
export const brDateTime = (value: DateInput): string => new Date(value).toLocaleString('pt-BR');

/** comparable key of an ISO date (YYYY-MM-DD, also "+29405-11-11"); compare with < */
export const isoDateKey = (date?: string | null): string => {
  const parts = /^([+-]?)(\d{4,6})-(\d{2})-(\d{2})/.exec(String(date ?? ''));
  if (!parts) return String(date ?? '');
  return (
    (parts[1] === '-' ? '-' : '') +
    (parts[2] ?? '').padStart(6, '0') +
    '-' +
    parts[3] +
    '-' +
    parts[4]
  );
};

/** YYYY-MM-DD `count` calendar days after `day` (YYYY-MM-DD; negative = before), in the phone time zone */
export const addDays = (day: string, count: number): string => {
  const [year, month, date] = day.split('-').map(Number);
  return localDay(new Date(year ?? 2000, (month ?? 1) - 1, (date ?? 1) + count));
};

/**
 * YYYY-MM-DD of `days` calendar days from today in the phone time zone (negative = in the past). Unlike
 * isoDayFromNow (UTC, for API ranges), after 21:00 in Brazil it is still today.
 */
export const localDayFromNow = (days: number, now: number = Date.now()): string =>
  addDays(localDay(new Date(now)), days);

/** YYYY-MM-DD of `days` days from now (negative = in the past), in UTC like `toISOString` */
export const isoDayFromNow = (days: number, now: number = Date.now()): string =>
  new Date(now + days * DAY_MS).toISOString().slice(0, 10);
