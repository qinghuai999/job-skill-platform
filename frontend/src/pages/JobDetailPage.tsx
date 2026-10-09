import { useCallback, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';

import { Alert } from '@/components/Alert';
import { AsyncView } from '@/components/AsyncView';
import { Card } from '@/components/Card';
import { ErrorState } from '@/components/ErrorState';
import { LinkButton } from '@/components/LinkButton';
import { useAuth } from '@/context/AuthContext';
import { FavouriteButton } from '@/features/favourites/FavouriteButton';
import { useRecordView } from '@/features/history/useRecordView';
import { JobDetailView } from '@/features/jobs/JobDetailView';
import { JobNotFound } from '@/features/jobs/JobNotFound';
import { useAsync } from '@/hooks/useAsync';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { readFlash } from '@/routes/navigationState';
import { parseIdParam, paths } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';
import { describeError } from '@/utils/errorMessages';

import styles from './pages.module.css';

export function JobDetailPage() {
  const jobId = parseIdParam(useParams().id);
  // Keyed so that moving between two jobs starts from a clean slate.
  return jobId === null ? <JobNotFound /> : <JobDetailContent key={jobId} jobId={jobId} />;
}

function JobDetailContent({ jobId }: { jobId: number }) {
  const { isAdmin } = useAuth();
  const loadJob = useCallback((signal: AbortSignal) => jobApi.getJob(jobId, signal), [jobId]);
  const { state, reload } = useAsync(loadJob);

  const flash = readFlash(useLocation().state);
  const [flashDismissed, setFlashDismissed] = useState(false);

  useDocumentTitle(state.status === 'success' ? state.data.title : 'Job');
  // Recorded once the job has loaded, so a mistyped id never ends up in the history.
  useRecordView(state.status === 'success' ? state.data.id : null);

  return (
    <div className={styles.stack}>
      <p>
        <Link to={paths.jobs}>← Back to jobs</Link>
      </p>
      {flash && !flashDismissed && (
        <Alert
          tone="success"
          onDismiss={() => {
            setFlashDismissed(true);
          }}
        >
          {flash}
        </Alert>
      )}
      <AsyncView
        state={state}
        loadingLabel="Loading job…"
        renderError={(error) =>
          error.code === 'JOB_NOT_FOUND' ? (
            <JobNotFound />
          ) : (
            <Card>
              <ErrorState title="This job could not be loaded" message={describeError(error)} onRetry={reload} />
            </Card>
          )
        }
      >
        {(job) => (
          <Card>
            <JobDetailView
              job={job}
              actions={
                <>
                  {isAdmin && <LinkButton to={paths.jobEdit(job.id)}>Edit</LinkButton>}
                  <FavouriteButton jobId={job.id} />
                </>
              }
            />
          </Card>
        )}
      </AsyncView>
    </div>
  );
}
