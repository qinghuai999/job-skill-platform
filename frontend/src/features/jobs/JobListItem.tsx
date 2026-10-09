import type { ReactNode } from 'react';
import { Link } from 'react-router';

import { Tag, TagList } from '@/components/Tag';
import { paths } from '@/routes/paths';
import type { JobSummary } from '@/types/api';

import { JobFacts } from './JobFacts';
import styles from './JobListItem.module.css';

const MAX_SKILLS_SHOWN = 6;

interface JobListItemProps {
  job: JobSummary;
  /** A line specific to the list this row is in, e.g. when the job was saved. */
  meta?: ReactNode;
  /** Buttons or links for this row. */
  actions?: ReactNode;
}

/** One job in a list. Used by the search results, favourites and history. */
export function JobListItem({ job, meta, actions }: JobListItemProps) {
  const shownSkills = job.skills.slice(0, MAX_SKILLS_SHOWN);
  const hiddenSkills = job.skills.slice(MAX_SKILLS_SHOWN);

  return (
    <li className={styles.item}>
      <div className={styles.main}>
        <div>
          <h3 className={styles.title}>
            <Link to={paths.job(job.id)}>{job.title}</Link>
          </h3>
          <p className={styles.company}>
            {job.companyName} · {job.roleName}
          </p>
        </div>
        <JobFacts job={job} />
        {job.skills.length > 0 && (
          <TagList label="Required skills">
            {shownSkills.map((skill) => (
              <li key={skill.id}>
                <Tag>{skill.name}</Tag>
              </li>
            ))}
            {hiddenSkills.length > 0 && (
              <li>
                <Tag title={hiddenSkills.map((skill) => skill.name).join(', ')}>+{hiddenSkills.length} more</Tag>
              </li>
            )}
          </TagList>
        )}
        {meta && <p className={styles.meta}>{meta}</p>}
      </div>
      {actions && <div className={styles.actions}>{actions}</div>}
    </li>
  );
}

/** The list element that lays out `JobListItem` rows. */
export function JobList({ label, children }: { label: string; children: ReactNode }) {
  return (
    <ul className={styles.list} aria-label={label}>
      {children}
    </ul>
  );
}
