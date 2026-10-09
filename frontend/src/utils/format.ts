/** Pure display helpers. No React, no state; every function is safe to call with odd input. */

import { BUSINESS_TIME_ZONE } from './businessTime';

const LOCALE = 'en-AU';

/** Shown wherever a value is absent, so empty cells never look like a rendering bug. */
export const NOT_AVAILABLE = '—';

const currencyFormatter = new Intl.NumberFormat(LOCALE, {
  style: 'currency',
  currency: 'AUD',
  maximumFractionDigits: 0,
});

const countFormatter = new Intl.NumberFormat(LOCALE);

const growthFormatter = new Intl.NumberFormat(LOCALE, {
  style: 'percent',
  maximumFractionDigits: 1,
  signDisplay: 'exceptZero',
});

const dateFormatter = new Intl.DateTimeFormat(LOCALE, {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
});

const relativeFormatter = new Intl.RelativeTimeFormat(LOCALE, { numeric: 'auto' });

export function formatCount(value: number): string {
  return countFormatter.format(value);
}

/** A single annual amount, e.g. `$125,000`. */
export function formatSalary(amount: number | null | undefined): string {
  if (amount === null || amount === undefined || !Number.isFinite(amount)) {
    return NOT_AVAILABLE;
  }
  return currencyFormatter.format(amount);
}

/** An advertised salary range. Either bound may be missing. */
export function formatSalaryRange(min: number | null, max: number | null): string {
  if (min !== null && max !== null) {
    return min === max ? formatSalary(min) : `${formatSalary(min)} – ${formatSalary(max)}`;
  }
  if (min !== null) {
    return `From ${formatSalary(min)}`;
  }
  if (max !== null) {
    return `Up to ${formatSalary(max)}`;
  }
  return 'Not disclosed';
}

/**
 * A growth rate sent as a fraction (`0.18`) shown as a signed percentage (`+18%`).
 * `null` means there is nothing to compare against; callers decide whether that is "New".
 */
export function formatGrowth(rate: number | null | undefined): string {
  if (rate === null || rate === undefined || !Number.isFinite(rate)) {
    return NOT_AVAILABLE;
  }
  return growthFormatter.format(rate);
}

export type GrowthDirection = 'up' | 'down' | 'flat';

export function growthDirection(rate: number): GrowthDirection {
  if (rate > 0) {
    return 'up';
  }
  return rate < 0 ? 'down' : 'flat';
}

const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/;

/**
 * An ISO calendar date (`2026-10-01`) as `1 Oct 2026`. Parsed by hand and formatted in UTC so
 * the day never shifts with the viewer's time zone, which `new Date('2026-10-01')` would risk.
 */
export function formatDate(isoDate: string): string {
  const match = ISO_DATE.exec(isoDate);
  if (!match) {
    return isoDate;
  }
  const [, year, month, day] = match;
  const date = new Date(Date.UTC(Number(year), Number(month) - 1, Number(day)));
  if (Number.isNaN(date.getTime()) || date.getUTCDate() !== Number(day)) {
    return isoDate;
  }
  return dateFormatter.format(date);
}

/** An ISO-8601 instant as a date and time in the business time zone, e.g. `9 Oct 2026, 8:30 pm`. */
export function formatDateTime(isoInstant: string, timeZone: string = BUSINESS_TIME_ZONE): string {
  const date = new Date(isoInstant);
  if (Number.isNaN(date.getTime())) {
    return isoInstant;
  }
  return new Intl.DateTimeFormat(LOCALE, {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    timeZone,
  }).format(date);
}

const MINUTE_MS = 60_000;
const HOUR_MS = 60 * MINUTE_MS;
const DAY_MS = 24 * HOUR_MS;

/** An instant relative to now (`3 hours ago`, `yesterday`); older than a month falls back to the date. */
export function formatRelativeTime(isoInstant: string, now: Date = new Date()): string {
  const date = new Date(isoInstant);
  if (Number.isNaN(date.getTime())) {
    return isoInstant;
  }
  const elapsed = now.getTime() - date.getTime();
  if (elapsed < MINUTE_MS) {
    return 'just now';
  }
  if (elapsed < HOUR_MS) {
    return relativeFormatter.format(-Math.floor(elapsed / MINUTE_MS), 'minute');
  }
  if (elapsed < DAY_MS) {
    return relativeFormatter.format(-Math.floor(elapsed / HOUR_MS), 'hour');
  }
  if (elapsed < 30 * DAY_MS) {
    return relativeFormatter.format(-Math.floor(elapsed / DAY_MS), 'day');
  }
  return formatDateTime(isoInstant);
}

/** `1 job`, `2 jobs`. */
export function pluralize(count: number, singular: string, plural: string = `${singular}s`): string {
  return `${formatCount(count)} ${count === 1 ? singular : plural}`;
}
