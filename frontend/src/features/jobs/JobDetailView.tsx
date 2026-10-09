import type { ReactNode } from 'react';

import { Tag, TagList } from '@/components/Tag';
import { jobsWithSkill } from '@/routes/paths';
import type { JobDetail } from '@/types/api';
import { formatDate, formatSalaryRange } from '@/utils/format';
import { formatEmploymentType } from '@/utils/labels';

import styles from './JobDetailView.module.css';

interface JobDetailViewProps {
  job: JobDetail;
  /** Controls shown beside the title (favourite toggle, edit link). */
  actions?: ReactNode;
}

/** Everything about one job posting. Presentational: it is given the job and draws it. */
export function JobDetailView({ job, actions }: JobDetailViewProps) {
  const facts: [term: string, value: string][] = [
    ['Role', job.roleName],
    ['Location', job.location],
    ['Salary', formatSalaryRange(job.salaryMin, job.salaryMax)],
    ['Employment type', formatEmploymentType(job.employmentType)],
    ['Posted', formatDate(job.postedDate)],
  ];
  const description = job.description?.trim() ?? '';

  return (
    <article>
      <header className={styles.header}>
        <div>
          <h1 className={styles.title}>{job.title}</h1>
          <p className={styles.company}>{job.companyName}</p>
        </div>
        {actions && <div className={styles.actions}>{actions}</div>}
      </header>

      <dl className={styles.facts}>
        {facts.map(([term, value]) => (
          <div key={term}>
            <dt className={styles.factTerm}>{term}</dt>
            <dd className={styles.factValue}>{value}</dd>
          </div>
        ))}
      </dl>

      <section className={styles.section} aria-labelledby="job-skills-heading">
        <h2 id="job-skills-heading" className={styles.sectionTitle}>
          Required skills
        </h2>
        {job.skills.length > 0 ? (
          <TagList label="Required skills">
            {job.skills.map((skill) => (
              <li key={skill.id}>
                <Tag to={jobsWithSkill(skill.name)} title={`Find jobs that require ${skill.name}`}>
                  {skill.name}
                </Tag>
              </li>
            ))}
          </TagList>
        ) : (
          <p className={styles.muted}>No skills are listed for this job.</p>
        )}
      </section>

      <section className={styles.section} aria-labelledby="job-description-heading">
        <h2 id="job-description-heading" className={styles.sectionTitle}>
          Description
        </h2>
        {description !== '' ? (
          <p className={styles.description}>{description}</p>
        ) : (
          <p className={styles.muted}>No description was provided for this job.</p>
        )}
      </section>
    </article>
  );
}
