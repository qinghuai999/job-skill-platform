import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router';

import { useAsync, type UseAsyncResult } from '@/hooks/useAsync';
import { paths } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';
import type { JobSummary, Page } from '@/types/api';

import {
  buildJobSearch,
  EMPTY_JOB_FILTERS,
  parseJobSearch,
  toJobSearchParams,
  type JobFilterValues,
  type JobSearch,
} from './jobSearchParams';

interface UseJobSearch {
  search: JobSearch;
  /** Changes whenever the applied filters change; lets the filter form reset its drafts. */
  filtersKey: string;
  results: UseAsyncResult<Page<JobSummary>>;
  /** Applies new filters and returns to the first page. */
  applyFilters: (filters: JobFilterValues) => void;
  clearFilters: () => void;
  hrefForPage: (page: number) => string;
}

/**
 * The job list's state, with the URL as its only store: reading the query string gives the
 * current search, and every change is a navigation. One request is made per distinct URL.
 */
export function useJobSearch(): UseJobSearch {
  const [searchParams, setSearchParams] = useSearchParams();
  const searchKey = searchParams.toString();

  // Keyed on the string so the search object (and the request below) only changes when the
  // query actually does.
  const search = useMemo(() => parseJobSearch(new URLSearchParams(searchKey)), [searchKey]);

  const loadJobs = useCallback(
    (signal: AbortSignal) => jobApi.searchJobs(toJobSearchParams(search), signal),
    [search],
  );
  const results = useAsync(loadJobs);

  const applyFilters = useCallback(
    (filters: JobFilterValues) => {
      setSearchParams(buildJobSearch({ filters, page: 0 }));
    },
    [setSearchParams],
  );

  const clearFilters = useCallback(() => {
    applyFilters(EMPTY_JOB_FILTERS);
  }, [applyFilters]);

  const hrefForPage = useCallback(
    (page: number) => {
      const query = buildJobSearch({ filters: search.filters, page }).toString();
      return query ? `${paths.jobs}?${query}` : paths.jobs;
    },
    [search.filters],
  );

  const filtersKey = useMemo(() => buildJobSearch({ filters: search.filters, page: 0 }).toString(), [search.filters]);

  return { search, filtersKey, results, applyFilters, clearFilters, hrefForPage };
}
