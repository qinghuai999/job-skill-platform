import { describe, expect, it } from 'vitest';

import {
  buildJobSearch,
  EMPTY_JOB_FILTERS,
  hasActiveFilters,
  parseJobSearch,
  toJobSearchParams,
  validateMinSalary,
  type JobSearch,
} from './jobSearchParams';

const parse = (query: string) => parseJobSearch(new URLSearchParams(query));

describe('parseJobSearch', () => {
  it('reads every filter and the page from the query string', () => {
    expect(parse('keyword=backend&location=Sydney&skill=Java&minSalary=100000&employmentType=FULL_TIME&page=3')).toEqual({
      filters: { keyword: 'backend', location: 'Sydney', skill: 'Java', minSalary: '100000', employmentType: 'FULL_TIME' },
      page: 2,
    });
  });

  it('defaults to no filters and the first page', () => {
    expect(parse('')).toEqual({ filters: EMPTY_JOB_FILTERS, page: 0 });
  });

  it('ignores values that make no sense instead of sending them to the API', () => {
    const search = parse('employmentType=FOREVER&minSalary=lots&page=0');

    expect(search.filters.employmentType).toBe('');
    expect(search.filters.minSalary).toBe('');
    expect(search.page).toBe(0);
    expect(parse('page=-2').page).toBe(0);
    expect(parse('page=abc').page).toBe(0);
  });
});

describe('buildJobSearch', () => {
  it('leaves out defaults so a clean search has a clean URL', () => {
    expect(buildJobSearch({ filters: EMPTY_JOB_FILTERS, page: 0 }).toString()).toBe('');
  });

  it('writes a one-based page and round-trips through parse', () => {
    const search: JobSearch = {
      filters: { keyword: 'data engineer', location: 'Melbourne', skill: 'C#', minSalary: '90000', employmentType: 'CONTRACT' },
      page: 4,
    };
    const params = buildJobSearch(search);

    expect(params.get('page')).toBe('5');
    expect(parseJobSearch(params)).toEqual(search);
  });
});

describe('toJobSearchParams', () => {
  it('converts to API parameters: zero-based page, numeric salary, blanks omitted', () => {
    expect(toJobSearchParams(parse('keyword=java&minSalary=100000&page=2'))).toEqual({
      keyword: 'java',
      location: undefined,
      skill: undefined,
      minSalary: 100000,
      employmentType: undefined,
      page: 1,
      size: 20,
    });
  });
});

describe('filter helpers', () => {
  it('knows whether any filter is active', () => {
    expect(hasActiveFilters(EMPTY_JOB_FILTERS)).toBe(false);
    expect(hasActiveFilters({ ...EMPTY_JOB_FILTERS, skill: 'Java' })).toBe(true);
  });

  it('validates the minimum salary text', () => {
    expect(validateMinSalary('')).toBeNull();
    expect(validateMinSalary(' 90000 ')).toBeNull();
    expect(validateMinSalary('90k')).toMatch(/whole number/);
    expect(validateMinSalary('-1')).toMatch(/whole number/);
  });
});
