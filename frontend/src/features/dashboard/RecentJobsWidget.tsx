import { Link } from 'react-router';

import { useAsync } from '@/hooks/useAsync';
import { paths } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';
import { formatDate } from '@/utils/format';

import styles from './dashboard.module.css';
import { DashboardWidget } from './DashboardWidget';

const RECENT_JOBS_LIMIT = 10;

// Module-level so its identity is stable across renders, as useAsync requires.
const loadRecentJobs = (signal: AbortSignal) => jobApi.getRecentJobs(RECENT_JOBS_LIMIT, signal);

export function RecentJobsWidget() {
  const { state, reload } = useAsync(loadRecentJobs);

  return (
    <DashboardWidget
      title="Recent job postings"
      description="The newest postings on the platform."
      state={state}
      onRetry={reload}
      emptyMessage="New job postings will be listed here."
      footer={<Link to={paths.jobs}>Browse all jobs</Link>}
    >
      {(jobs) => (
        <ul className={styles.rows}>
          {jobs.map((job) => (
            <li key={job.id} className={styles.row}>
              <div>
                <p className={styles.rowTitle}>
                  <Link to={paths.job(job.id)}>{job.title}</Link>
                </p>
                <p className={styles.rowMeta}>
                  {job.companyName} · {job.location}
                </p>
              </div>
              <p className={styles.rowAside}>
                <span className="visually-hidden">Posted </span>
                {formatDate(job.postedDate)}
              </p>
            </li>
          ))}
        </ul>
      )}
    </DashboardWidget>
  );
}
