import { useState, type ReactNode } from 'react';

import { Alert } from '@/components/Alert';
import { AsyncView } from '@/components/AsyncView';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { ErrorState } from '@/components/ErrorState';
import { LinkButton } from '@/components/LinkButton';
import { useAsync, type AsyncTask } from '@/hooks/useAsync';
import { paths } from '@/routes/paths';
import { asApiError } from '@/services/apiError';
import type { JobSummary } from '@/types/api';
import { describeError } from '@/utils/errorMessages';

import { JobList, JobListItem } from './JobListItem';
import styles from './SavedJobList.module.css';

/** The interaction service returns at most this many entries, newest first (API contract). */
const SERVER_LIST_LIMIT = 100;

interface SavedJobEntry {
  jobId: number;
  job: JobSummary;
}

export interface SavedJobListText {
  /** Names the list for screen readers, e.g. "Favourite jobs". */
  listLabel: string;
  loading: string;
  /** Heading above the list, given the number of entries. */
  heading: (count: number) => string;
  emptyTitle: string;
  emptyMessage: string;
  /** Title of the error state for anything other than job-service being unavailable. */
  errorTitle: string;
  /** Reassurance shown when the list exists but job details cannot be fetched (503). */
  unavailableMessage: string;
  removeLabel: string;
  /** Shown under a full list, since the server does not return older entries. */
  limitNote: string;
}

interface SavedJobListProps<Entry extends SavedJobEntry> {
  /** Must be referentially stable (see useAsync). */
  load: AsyncTask<Entry[]>;
  remove: (jobId: number) => Promise<void>;
  /** The line under each job that is specific to this list, e.g. when it was saved. */
  describeEntry: (entry: Entry) => ReactNode;
  text: SavedJobListText;
}

/**
 * A personal list of jobs with a remove action per row. Favourites and browsing history are
 * the same screen with different data and wording, so both are this component.
 */
export function SavedJobList<Entry extends SavedJobEntry>({ load, remove, describeEntry, text }: SavedJobListProps<Entry>) {
  const { state, reload, setData } = useAsync(load);
  const [removingIds, setRemovingIds] = useState<readonly number[]>([]);
  const [removeError, setRemoveError] = useState<string | null>(null);

  async function removeEntry(entry: Entry) {
    setRemovingIds((ids) => [...ids, entry.jobId]);
    setRemoveError(null);
    try {
      await remove(entry.jobId);
      setData((entries) => entries.filter((candidate) => candidate.jobId !== entry.jobId));
    } catch (error) {
      setRemoveError(`“${entry.job.title}” could not be removed. ${describeError(asApiError(error))}`);
    } finally {
      setRemovingIds((ids) => ids.filter((id) => id !== entry.jobId));
    }
  }

  return (
    <AsyncView
      state={state}
      loadingLabel={text.loading}
      renderError={(error) => (
        <div className={styles.panel}>
          {error.code === 'JOB_SERVICE_UNAVAILABLE' ? (
            // The list itself is intact; only the job details behind it are out of reach.
            <ErrorState title="Job details are temporarily unavailable" message={text.unavailableMessage} onRetry={reload} />
          ) : (
            <ErrorState title={text.errorTitle} message={describeError(error)} onRetry={reload} />
          )}
        </div>
      )}
      isEmpty={(entries) => entries.length === 0}
      empty={
        <div className={styles.panel}>
          <EmptyState
            title={text.emptyTitle}
            message={text.emptyMessage}
            action={
              <LinkButton variant="primary" to={paths.jobs}>
                Browse jobs
              </LinkButton>
            }
          />
        </div>
      }
    >
      {(entries) => (
        <div className={styles.wrapper}>
          <h2 className={styles.heading}>{text.heading(entries.length)}</h2>
          {removeError && <Alert tone="error">{removeError}</Alert>}
          <JobList label={text.listLabel}>
            {entries.map((entry) => (
              <JobListItem
                key={entry.jobId}
                job={entry.job}
                meta={describeEntry(entry)}
                actions={
                  <Button
                    variant="danger"
                    size="sm"
                    loading={removingIds.includes(entry.jobId)}
                    aria-label={`${text.removeLabel}: ${entry.job.title}`}
                    onClick={() => {
                      void removeEntry(entry);
                    }}
                  >
                    {text.removeLabel}
                  </Button>
                }
              />
            ))}
          </JobList>
          {entries.length >= SERVER_LIST_LIMIT && <p className={styles.footnote}>{text.limitNote}</p>}
        </div>
      )}
    </AsyncView>
  );
}
