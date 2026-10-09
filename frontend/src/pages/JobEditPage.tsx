import { useCallback } from 'react';
import { useNavigate, useParams } from 'react-router';

import { AsyncView } from '@/components/AsyncView';
import { Card } from '@/components/Card';
import { ErrorState } from '@/components/ErrorState';
import { PageHeader } from '@/components/PageHeader';
import { JobForm } from '@/features/jobs/JobForm';
import { jobToFormValues } from '@/features/jobs/jobFormModel';
import { JobNotFound } from '@/features/jobs/JobNotFound';
import { useJobFormOptions } from '@/features/jobs/useJobFormOptions';
import { combineAsyncStates } from '@/hooks/asyncState';
import { useAsync } from '@/hooks/useAsync';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { flashState } from '@/routes/navigationState';
import { parseIdParam, paths } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';
import type { JobWriteRequest } from '@/types/api';
import { describeError } from '@/utils/errorMessages';

import styles from './pages.module.css';

/** `/jobs/:id/edit`. Reached through AdminRoute; the backend still authorises the save. */
export function JobEditPage() {
  const jobId = parseIdParam(useParams().id);
  return jobId === null ? <JobNotFound /> : <JobEditContent key={jobId} jobId={jobId} />;
}

function JobEditContent({ jobId }: { jobId: number }) {
  useDocumentTitle('Edit job');
  const navigate = useNavigate();
  const loadJob = useCallback((signal: AbortSignal) => jobApi.getJob(jobId, signal), [jobId]);
  const job = useAsync(loadJob);
  const options = useJobFormOptions();

  async function updateJob(request: JobWriteRequest) {
    const updated = await jobApi.updateJob(jobId, request);
    void navigate(paths.job(updated.id), { state: flashState('Job posting updated.') });
  }

  const reloadAll = () => {
    job.reload();
    options.reload();
  };

  return (
    <div className={styles.narrow}>
      <PageHeader title="Edit job" description="Saving replaces every field and the full set of required skills." />
      <AsyncView
        state={combineAsyncStates(job.state, options.state)}
        loadingLabel="Loading job…"
        renderError={(error) =>
          error.code === 'JOB_NOT_FOUND' ? (
            <JobNotFound />
          ) : (
            <Card>
              <ErrorState title="The form could not be loaded" message={describeError(error)} onRetry={reloadAll} />
            </Card>
          )
        }
      >
        {([loadedJob, { roles, skills, companies }]) => (
          <Card>
            <JobForm
              initialValues={jobToFormValues(loadedJob)}
              roles={roles}
              skills={skills}
              companies={companies}
              submitLabel="Save changes"
              cancelTo={paths.job(jobId)}
              onSubmit={updateJob}
            />
          </Card>
        )}
      </AsyncView>
    </div>
  );
}
