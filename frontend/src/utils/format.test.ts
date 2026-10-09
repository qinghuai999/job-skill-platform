import { describe, expect, it } from 'vitest';

import {
  formatCount,
  formatDate,
  formatDateTime,
  formatGrowth,
  formatRelativeTime,
  formatSalary,
  formatSalaryRange,
  growthDirection,
  pluralize,
} from './format';
import { formatCategory, formatEmploymentType } from './labels';

/** Intl uses narrow no-break spaces in places; compare on ordinary ones. */
const plainSpaces = (text: string) => text.replace(/[\u00a0\u202f]/g, ' ');

describe('formatSalary', () => {
  it('formats an annual amount as whole dollars', () => {
    expect(formatSalary(125000)).toBe('$125,000');
    expect(formatSalary(135000.5)).toBe('$135,001');
  });

  it('shows a dash when there is no amount', () => {
    expect(formatSalary(null)).toBe('—');
    expect(formatSalary(undefined)).toBe('—');
  });
});

describe('formatSalaryRange', () => {
  it('shows both bounds', () => {
    expect(formatSalaryRange(110000, 140000)).toBe('$110,000 – $140,000');
  });

  it('collapses equal bounds to one amount', () => {
    expect(formatSalaryRange(120000, 120000)).toBe('$120,000');
  });

  it('handles a missing bound on either side', () => {
    expect(formatSalaryRange(110000, null)).toBe('From $110,000');
    expect(formatSalaryRange(null, 140000)).toBe('Up to $140,000');
  });

  it('says so when no salary is advertised', () => {
    expect(formatSalaryRange(null, null)).toBe('Not disclosed');
  });
});

describe('formatGrowth', () => {
  it('shows a fraction as a signed percentage', () => {
    expect(formatGrowth(0.18)).toBe('+18%');
    expect(formatGrowth(-0.052)).toBe('-5.2%');
    expect(formatGrowth(1.5)).toBe('+150%');
  });

  it('shows zero without a sign, including values that round to zero', () => {
    expect(formatGrowth(0)).toBe('0%');
    expect(formatGrowth(-0.0001)).toBe('0%');
  });

  it('shows a dash when the rate is null (nothing to compare with)', () => {
    expect(formatGrowth(null)).toBe('—');
  });
});

describe('growthDirection', () => {
  it('classifies a rate', () => {
    expect(growthDirection(0.1)).toBe('up');
    expect(growthDirection(-0.1)).toBe('down');
    expect(growthDirection(0)).toBe('flat');
  });
});

describe('formatDate', () => {
  it('formats an ISO date without shifting the day', () => {
    expect(formatDate('2026-10-01')).toBe('1 Oct 2026');
    expect(formatDate('2026-01-31')).toBe('31 Jan 2026');
  });

  it('returns input it cannot parse unchanged', () => {
    expect(formatDate('yesterday')).toBe('yesterday');
    expect(formatDate('2026-02-31')).toBe('2026-02-31');
  });
});

describe('formatDateTime', () => {
  it('formats an instant in the given time zone', () => {
    expect(plainSpaces(formatDateTime('2026-10-09T10:30:00Z', 'UTC'))).toMatch(/^9 Oct 2026, 10:30 am$/i);
    expect(plainSpaces(formatDateTime('2026-10-09T10:30:00Z', 'Australia/Sydney'))).toMatch(/^9 Oct 2026, 9:30 pm$/i);
  });

  it('returns input it cannot parse unchanged', () => {
    expect(formatDateTime('not a date')).toBe('not a date');
  });

  it('uses the business time zone when none is given', () => {
    expect(plainSpaces(formatDateTime('2026-10-09T10:30:00Z'))).toMatch(/^9 Oct 2026, 8:30 pm$/i);
  });
});

describe('formatRelativeTime', () => {
  const now = new Date('2026-10-09T12:00:00Z');

  it('describes recent instants relative to now', () => {
    expect(formatRelativeTime('2026-10-09T11:59:40Z', now)).toBe('just now');
    expect(formatRelativeTime('2026-10-09T11:55:00Z', now)).toBe('5 minutes ago');
    expect(formatRelativeTime('2026-10-09T09:00:00Z', now)).toBe('3 hours ago');
    expect(formatRelativeTime('2026-10-08T10:00:00Z', now)).toBe('yesterday');
    expect(formatRelativeTime('2026-10-05T12:00:00Z', now)).toBe('4 days ago');
  });

  it('falls back to the date for anything older than a month', () => {
    expect(formatRelativeTime('2026-08-01T12:00:00Z', now)).toContain('Aug 2026');
  });
});

describe('counts', () => {
  it('groups thousands', () => {
    expect(formatCount(1420)).toBe('1,420');
  });

  it('pluralizes', () => {
    expect(pluralize(1, 'job')).toBe('1 job');
    expect(pluralize(1420, 'job')).toBe('1,420 jobs');
    expect(pluralize(0, 'job')).toBe('0 jobs');
  });
});

describe('enum labels', () => {
  it('names employment types', () => {
    expect(formatEmploymentType('FULL_TIME')).toBe('Full time');
    expect(formatEmploymentType('CASUAL')).toBe('Casual');
  });

  it('names categories, with a readable fallback for unknown ones', () => {
    expect(formatCategory('AI_ML')).toBe('AI / ML');
    expect(formatCategory('PROGRAMMING_LANGUAGE')).toBe('Programming language');
    expect(formatCategory('SOME_NEW_CATEGORY')).toBe('Some new category');
  });
});
