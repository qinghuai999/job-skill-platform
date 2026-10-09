import { useState } from 'react';
import { useNavigate } from 'react-router';

import { AsyncView } from '@/components/AsyncView';
import { Card } from '@/components/Card';
import { PageHeader } from '@/components/PageHeader';
import { JobForm } from '@/features/jobs/JobForm';
import { emptyJobForm, todayIsoDate } from '@/features/jobs/jobFormModel';
import { useJobFormOptions } from '@/features/jobs/useJobFormOptions';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { flashState } from '@/routes/navigationState';
import { paths } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';
import type { JobWriteRequest } from '@/types/api';

import styles from './pages.module.css';

/** `/jobs/new`. Reached through AdminRoute; the backend still authorises the save. */
export function JobCreatePage() {
  useDocumentTitle('Add job');
  const navigate = useNavigate();
  const options = useJobFormOptions();
  const [initialValues] = useState(() => emptyJobForm(todayIsoDate()));

  async function createJob(request: JobWriteRequest) {
    const job = await jobApi.createJob(request);
    void navigate(paths.job(job.id), { state: flashState('Job posting created.') });
  }

  return (
    <div className={styles.narrow}>
      <PageHeader title="Add job" description="Create a job posting and link the skills it requires." />
      <Card>
        <AsyncView
          state={options.state}
          onRetry={options.reload}
          loadingLabel="Loading form…"
          errorTitle="The form could not be loaded"
        >
          {({ roles, skills, companies }) => (
            <JobForm
              initialValues={initialValues}
              roles={roles}
              skills={skills}
              companies={companies}
              submitLabel="Create job"
              cancelTo={paths.jobs}
              onSubmit={createJob}
            />
          )}
        </AsyncView>
      </Card>
    </div>
  );
}
