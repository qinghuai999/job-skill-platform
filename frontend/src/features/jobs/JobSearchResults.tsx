import { AsyncView } from '@/components/AsyncView';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Pagination } from '@/components/Pagination';
import type { AsyncState } from '@/hooks/useAsync';
import { paths } from '@/routes/paths';
import type { JobSummary, Page } from '@/types/api';
import { formatCount, pluralize } from '@/utils/format';

import { JobList, JobListItem } from './JobListItem';
import styles from './JobSearchResults.module.css';

interface JobSearchResultsProps {
  state: AsyncState<Page<JobSummary>>;
  onRetry: () => void;
  hasFilters: boolean;
  onClearFilters: () => void;
  hrefForPage: (page: number) => string;
  /** Shows the per-row Edit link. Display only; the backend authorises the edit itself. */
  canEdit: boolean;
}

function scrollToTop() {
  window.scrollTo({ top: 0 });
}

export function JobSearchResults({ state, onRetry, hasFilters, onClearFilters, hrefForPage, canEdit }: JobSearchResultsProps) {
  return (
    <section className={styles.results} aria-label="Search results">
      <AsyncView
        state={state}
        onRetry={onRetry}
        loadingLabel="Searching jobs…"
        errorTitle="Jobs could not be loaded"
      >
        {(page) => {
          if (page.totalElements === 0) {
            return (
              <div className={styles.panel}>
                <EmptyState
                  title={hasFilters ? 'No jobs match these filters' : 'No jobs have been posted yet'}
                  message={hasFilters ? 'Try a broader keyword or remove a filter.' : undefined}
                  action={hasFilters ? <Button onClick={onClearFilters}>Clear filters</Button> : undefined}
                />
              </div>
            );
          }
          if (page.content.length === 0) {
            // A page number past the end, e.g. from an old link after results shrank.
            return (
              <div className={styles.panel}>
                <EmptyState
                  title="There is no such page"
                  message={`These results have ${pluralize(page.totalPages, 'page')}.`}
                  action={<LinkButton to={hrefForPage(0)}>Go to the first page</LinkButton>}
                />
              </div>
            );
          }
          return (
            <>
              <div className={styles.summary}>
                <h2 className={styles.heading} aria-live="polite">
                  {pluralize(page.totalElements, 'job')} found
                </h2>
                <p className={styles.pageInfo}>
                  Page {formatCount(page.page + 1)} of {formatCount(page.totalPages)}
                </p>
              </div>
              <JobList label="Jobs">
                {page.content.map((job) => (
                  <JobListItem
                    key={job.id}
                    job={job}
                    actions={
                      canEdit ? (
                        <LinkButton size="sm" to={paths.jobEdit(job.id)} aria-label={`Edit ${job.title}`}>
                          Edit
                        </LinkButton>
                      ) : undefined
                    }
                  />
                ))}
              </JobList>
              <Pagination
                page={page.page}
                totalPages={page.totalPages}
                hrefForPage={hrefForPage}
                onNavigate={scrollToTop}
              />
            </>
          );
        }}
      </AsyncView>
    </section>
  );
}
