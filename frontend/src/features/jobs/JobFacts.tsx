import type { ReactNode } from 'react';

import type { JobSummary } from '@/types/api';
import { formatDate, formatSalaryRange } from '@/utils/format';
import { formatEmploymentType } from '@/utils/labels';

import styles from './JobListItem.module.css';

const ICONS = {
  location: 'M8 14s4.5-3.9 4.5-7.5a4.5 4.5 0 1 0-9 0C3.5 10.1 8 14 8 14Zm0-6a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3Z',
  salary: 'M8 2v12M10.8 4.6H6.6a1.8 1.8 0 0 0 0 3.6h2.8a1.8 1.8 0 0 1 0 3.6H5',
  type: 'M2.5 5.5h11v7h-11v-7Zm3-0V4a1 1 0 0 1 1-1h3a1 1 0 0 1 1 1v1.5',
  posted: 'M3 4h10v9H3V4Zm0 3h10M5.5 2.5v3m5-3v3',
} as const;

interface FactProps {
  term: string;
  icon: keyof typeof ICONS;
  className?: string;
  children: ReactNode;
}

function Fact({ term, icon, className, children }: FactProps) {
  return (
    <div className={styles.fact}>
      <svg width="14" height="14" viewBox="0 0 16 16" fill="none" aria-hidden="true">
        <path d={ICONS[icon]} stroke="currentColor" strokeWidth="1.3" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      <dt className="visually-hidden">{term}</dt>
      <dd className={className}>{children}</dd>
    </div>
  );
}

/** The four facts shown for every job: where, how much, what kind, and when it was posted. */
export function JobFacts({ job }: { job: JobSummary }) {
  return (
    <dl className={styles.facts}>
      <Fact term="Location" icon="location">
        {job.location}
      </Fact>
      <Fact term="Salary" icon="salary" className={styles.salary}>
        {formatSalaryRange(job.salaryMin, job.salaryMax)}
      </Fact>
      <Fact term="Employment type" icon="type">
        {formatEmploymentType(job.employmentType)}
      </Fact>
      <Fact term="Posted" icon="posted">
        {formatDate(job.postedDate)}
      </Fact>
    </dl>
  );
}
