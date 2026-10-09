import { Card } from '@/components/Card';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { useAuth } from '@/context/AuthContext';
import { JobFilterBar } from '@/features/jobs/JobFilterBar';
import { JobSearchResults } from '@/features/jobs/JobSearchResults';
import { hasActiveFilters } from '@/features/jobs/jobSearchParams';
import { useJobSearch } from '@/features/jobs/useJobSearch';
import { useAsync } from '@/hooks/useAsync';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { paths } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';

import styles from './pages.module.css';

export function JobsPage() {
  useDocumentTitle('Jobs');
  const { isAdmin } = useAuth();
  const { search, filtersKey, results, applyFilters, clearFilters, hrefForPage } = useJobSearch();
  const skills = useAsync(jobApi.getSkills);

  return (
    <>
      <PageHeader
        title="Jobs"
        description="Search every job posting by keyword, location, skill, salary and employment type."
        actions={
          isAdmin ? (
            <LinkButton variant="primary" to={paths.jobNew}>
              + Add Job
            </LinkButton>
          ) : undefined
        }
      />
      <div className={styles.stack}>
        <Card>
          {/* Keyed on the applied filters so back/forward resets the form's draft values. */}
          <JobFilterBar
            key={filtersKey}
            applied={search.filters}
            skills={skills.state}
            onRetrySkills={skills.reload}
            onApply={applyFilters}
            onClear={clearFilters}
          />
        </Card>
        <JobSearchResults
          state={results.state}
          onRetry={results.reload}
          hasFilters={hasActiveFilters(search.filters)}
          onClearFilters={clearFilters}
          hrefForPage={hrefForPage}
          canEdit={isAdmin}
        />
      </div>
    </>
  );
}
