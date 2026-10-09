import { describe, expect, it } from 'vitest';

import { makeJobDetail } from '@/test/fixtures';

import { emptyJobForm, jobToFormValues, parseJobForm, parseSalary, todayIsoDate, type JobFormErrors, type JobFormValues } from './jobFormModel';

const VALID: JobFormValues = {
  roleId: '1',
  title: 'Backend Developer',
  companyName: 'ABC Technology',
  location: 'Sydney',
  salaryMin: '110000',
  salaryMax: '140000',
  employmentType: 'FULL_TIME',
  postedDate: '2026-10-01',
  description: 'Build things.',
  skillIds: [1, 11, 18],
};

function errorsFor(overrides: Partial<JobFormValues>): JobFormErrors {
  const result = parseJobForm({ ...VALID, ...overrides });
  return result.ok ? {} : result.errors;
}

describe('parseJobForm: a valid form', () => {
  it('builds the request body from the contract', () => {
    expect(parseJobForm(VALID)).toEqual({
      ok: true,
      request: {
        roleId: 1,
        title: 'Backend Developer',
        companyName: 'ABC Technology',
        location: 'Sydney',
        salaryMin: 110000,
        salaryMax: 140000,
        employmentType: 'FULL_TIME',
        postedDate: '2026-10-01',
        description: 'Build things.',
        skillIds: [1, 11, 18],
      },
    });
  });

  it('trims text, sends empty salaries and description as null, and drops duplicate skills', () => {
    const result = parseJobForm({
      ...VALID,
      title: '  Backend Developer  ',
      companyName: ' ABC Technology ',
      salaryMin: '',
      salaryMax: ' ',
      description: '   ',
      skillIds: [1, 1, 11],
    });

    expect(result).toMatchObject({
      ok: true,
      request: {
        title: 'Backend Developer',
        companyName: 'ABC Technology',
        salaryMin: null,
        salaryMax: null,
        description: null,
        skillIds: [1, 11],
      },
    });
  });

  it('accepts no skills, one salary bound, and equal bounds', () => {
    expect(parseJobForm({ ...VALID, skillIds: [] }).ok).toBe(true);
    expect(parseJobForm({ ...VALID, salaryMin: '', salaryMax: '90000' }).ok).toBe(true);
    expect(parseJobForm({ ...VALID, salaryMin: '90000', salaryMax: '90000' }).ok).toBe(true);
    expect(parseJobForm({ ...VALID, salaryMin: '0', salaryMax: '' }).ok).toBe(true);
  });

  it('accepts text exactly at the length limits', () => {
    const result = parseJobForm({
      ...VALID,
      title: 't'.repeat(200),
      companyName: 'c'.repeat(200),
      location: 'l'.repeat(150),
      description: 'd'.repeat(10_000),
    });
    expect(result.ok).toBe(true);
  });
});

describe('parseJobForm: validation', () => {
  it('reports every required field on an empty form', () => {
    const result = parseJobForm({ ...emptyJobForm(''), salaryMin: '', salaryMax: '' });

    expect(result.ok).toBe(false);
    expect(Object.keys(errorsFor(emptyJobForm(''))).sort()).toEqual(
      ['companyName', 'employmentType', 'location', 'postedDate', 'roleId', 'title'].sort(),
    );
  });

  it('requires a role', () => {
    expect(errorsFor({ roleId: '' }).roleId).toBe('Choose a role.');
  });

  it('rejects blank or whitespace-only text', () => {
    expect(errorsFor({ title: '   ' }).title).toBe('Enter a job title.');
    expect(errorsFor({ companyName: '' }).companyName).toBe('Enter a company name.');
    expect(errorsFor({ location: ' ' }).location).toBe('Enter a location.');
  });

  it('enforces the maximum lengths', () => {
    expect(errorsFor({ title: 't'.repeat(201) }).title).toMatch(/200 characters or fewer/);
    expect(errorsFor({ companyName: 'c'.repeat(201) }).companyName).toMatch(/200 characters or fewer/);
    expect(errorsFor({ location: 'l'.repeat(151) }).location).toMatch(/150 characters or fewer/);
    expect(errorsFor({ description: 'd'.repeat(10_001) }).description).toMatch(/10,000 characters or fewer/);
  });

  it('rejects salaries that are not non-negative amounts', () => {
    expect(errorsFor({ salaryMin: 'abc' }).salaryMin).toMatch(/amount in digits/);
    expect(errorsFor({ salaryMin: '-5' }).salaryMin).toMatch(/amount in digits/);
    expect(errorsFor({ salaryMax: '12.345' }).salaryMax).toMatch(/amount in digits/);
  });

  it('requires the maximum salary to be at least the minimum', () => {
    expect(errorsFor({ salaryMin: '140000', salaryMax: '110000' }).salaryMax).toBe(
      'Maximum salary must be at least the minimum salary.',
    );
    expect(errorsFor({ salaryMin: '140000', salaryMax: '110000' }).salaryMin).toBeUndefined();
  });

  it('requires an employment type and a real posted date', () => {
    expect(errorsFor({ employmentType: '' }).employmentType).toBe('Choose an employment type.');
    expect(errorsFor({ postedDate: '' }).postedDate).toBe('Choose the date the job was posted.');
    expect(errorsFor({ postedDate: '2026-02-30' }).postedDate).toBe('Enter a valid date.');
    expect(errorsFor({ postedDate: '01/10/2026' }).postedDate).toBe('Enter a valid date.');
  });
});

describe('parseSalary', () => {
  it('reads plain and formatted amounts', () => {
    expect(parseSalary('110000')).toBe(110000);
    expect(parseSalary(' $110,000 ')).toBe(110000);
    expect(parseSalary('95000.50')).toBe(95000.5);
  });

  it('treats empty input as "not advertised"', () => {
    expect(parseSalary('')).toBeNull();
    expect(parseSalary('  ')).toBeNull();
  });

  it('flags anything else', () => {
    expect(parseSalary('110k')).toBe('invalid');
    expect(parseSalary('-1')).toBe('invalid');
  });
});

describe('form values', () => {
  it('fills the form from an existing job', () => {
    const job = makeJobDetail({ salaryMax: null, description: null });

    expect(jobToFormValues(job)).toEqual({
      roleId: '1',
      title: 'Backend Developer',
      companyName: 'ABC Technology',
      location: 'Sydney',
      salaryMin: '110000',
      salaryMax: '',
      employmentType: 'FULL_TIME',
      postedDate: '2026-10-01',
      description: '',
      skillIds: [1, 11],
    });
  });

  it('round-trips an existing job into an unchanged request', () => {
    const job = makeJobDetail();
    const result = parseJobForm(jobToFormValues(job));

    expect(result).toMatchObject({
      ok: true,
      request: { roleId: job.roleId, title: job.title, salaryMin: 110000, salaryMax: 140000, skillIds: [1, 11] },
    });
  });

  it('formats today as an ISO date in the business time zone', () => {
    // 23:30 UTC on 5 January is 09:30 on 6 January in Brisbane (UTC+10).
    expect(todayIsoDate(new Date('2026-01-05T23:30:00Z'))).toBe('2026-01-06');
  });

  it('does not move to the next day until midnight in the business time zone', () => {
    expect(todayIsoDate(new Date('2026-01-06T13:59:00Z'))).toBe('2026-01-06');
    expect(todayIsoDate(new Date('2026-01-06T14:00:00Z'))).toBe('2026-01-07');
  });
});
