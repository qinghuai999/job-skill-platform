import { isEmploymentType, type EmploymentType, type JobSearchParams } from '@/types/api';

/**
 * The job search lives in the URL query string, which makes a search shareable and lets the
 * browser's back and forward buttons step through it. This module converts between the three
 * shapes involved: the URL, the filter form, and the API parameters.
 *
 * Query names match the API (`keyword`, `location`, `skill`, `minSalary`, `employmentType`).
 * The one difference is `page`: one-based in the URL because people read it, zero-based in the API.
 */

export const JOBS_PAGE_SIZE = 20;

export interface JobFilterValues {
  keyword: string;
  location: string;
  /** Exact skill name, or '' for any. */
  skill: string;
  /** Digits only, or '' for no minimum. Kept as text because it is edited in a text input. */
  minSalary: string;
  employmentType: EmploymentType | '';
}

export const EMPTY_JOB_FILTERS: JobFilterValues = {
  keyword: '',
  location: '',
  skill: '',
  minSalary: '',
  employmentType: '',
};

export interface JobSearch {
  filters: JobFilterValues;
  /** Zero-based. */
  page: number;
}

const WHOLE_NUMBER = /^\d{1,12}$/;

/** Reads a search from the URL. Values that make no sense are ignored rather than sent on. */
export function parseJobSearch(params: URLSearchParams): JobSearch {
  const employmentType = params.get('employmentType') ?? '';
  const minSalary = (params.get('minSalary') ?? '').trim();
  const pageParam = params.get('page') ?? '';
  const pageNumber = /^[1-9]\d{0,8}$/.test(pageParam) ? Number(pageParam) : 1;

  return {
    filters: {
      keyword: (params.get('keyword') ?? '').trim(),
      location: (params.get('location') ?? '').trim(),
      skill: (params.get('skill') ?? '').trim(),
      minSalary: WHOLE_NUMBER.test(minSalary) ? String(Number(minSalary)) : '',
      employmentType: isEmploymentType(employmentType) ? employmentType : '',
    },
    page: pageNumber - 1,
  };
}

/** Writes a search to the URL, leaving out anything that is at its default. */
export function buildJobSearch({ filters, page }: JobSearch): URLSearchParams {
  const params = new URLSearchParams();
  const entries: [string, string][] = [
    ['keyword', filters.keyword.trim()],
    ['location', filters.location.trim()],
    ['skill', filters.skill],
    ['minSalary', filters.minSalary],
    ['employmentType', filters.employmentType],
  ];
  for (const [name, value] of entries) {
    if (value !== '') {
      params.set(name, value);
    }
  }
  if (page > 0) {
    params.set('page', String(page + 1));
  }
  return params;
}

export function toJobSearchParams({ filters, page }: JobSearch): JobSearchParams {
  return {
    keyword: filters.keyword || undefined,
    location: filters.location || undefined,
    skill: filters.skill || undefined,
    minSalary: filters.minSalary === '' ? undefined : Number(filters.minSalary),
    employmentType: filters.employmentType || undefined,
    page,
    size: JOBS_PAGE_SIZE,
  };
}

export function hasActiveFilters(filters: JobFilterValues): boolean {
  return Object.values(filters).some((value) => value !== '');
}

/** `null` when the text is a valid minimum salary (or empty), otherwise the message to show. */
export function validateMinSalary(text: string): string | null {
  const trimmed = text.trim();
  return trimmed === '' || WHOLE_NUMBER.test(trimmed) ? null : 'Enter a whole number, like 90000.';
}
