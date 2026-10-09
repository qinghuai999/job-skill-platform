import type { CSSProperties, ReactNode } from 'react';

import { GrowthIndicator } from '@/components/GrowthIndicator';
import type { RoleComparisonEntry } from '@/types/api';
import { formatCount, formatSalary, pluralize } from '@/utils/format';

import styles from './compare.module.css';

interface ComparisonTableProps {
  roles: RoleComparisonEntry[];
}

/** A bar sized against the larger of the compared values, so the two cells can be read at a glance. */
function ShareBar({ value, max }: { value: number; max: number }) {
  const share = max > 0 ? (value / max) * 100 : 0;
  return (
    <div className={styles.track} aria-hidden="true">
      <div className={styles.fill} style={{ '--bar-size': `${share.toFixed(1)}%` } as CSSProperties} />
    </div>
  );
}

function describeGrowth(role: RoleComparisonEntry): string {
  if (role.isNew) {
    return `${pluralize(role.currentCount, 'posting')} in the last 30 days, none in the 30 days before.`;
  }
  if (role.currentCount === 0 && role.previousCount === 0) {
    return 'No postings in the last 60 days.';
  }
  return `${pluralize(role.currentCount, 'posting')} in the last 30 days, ${formatCount(role.previousCount)} in the 30 days before.`;
}

/**
 * The side-by-side comparison from `GET /api/roles/compare`: a real table, with the roles as
 * column headers and each metric as a row header. Every figure the API may leave out
 * (`averageSalary`, `growthRate`, fewer than three skills) has an explicit fallback.
 */
export function ComparisonTable({ roles }: ComparisonTableProps) {
  const maxJobCount = Math.max(...roles.map((role) => role.jobCount), 0);
  const maxSalary = Math.max(...roles.map((role) => role.averageSalary ?? 0), 0);

  const rows: { metric: string; cell: (role: RoleComparisonEntry) => ReactNode }[] = [
    {
      metric: 'Job postings',
      cell: (role) => (
        <>
          <p className={styles.figure}>{formatCount(role.jobCount)}</p>
          <ShareBar value={role.jobCount} max={maxJobCount} />
        </>
      ),
    },
    {
      metric: 'Average salary',
      cell: (role) =>
        role.averageSalary === null ? (
          <>
            <p className={styles.figure}>Not available</p>
            <p className={styles.note}>No postings for this role advertise a full salary range.</p>
          </>
        ) : (
          <>
            <p className={styles.figure}>{formatSalary(role.averageSalary)}</p>
            <ShareBar value={role.averageSalary} max={maxSalary} />
          </>
        ),
    },
    {
      metric: '30-day growth',
      cell: (role) => (
        <>
          <p className={styles.figure}>
            <GrowthIndicator growthRate={role.growthRate} isNew={role.isNew} />
          </p>
          <p className={styles.note}>{describeGrowth(role)}</p>
        </>
      ),
    },
    {
      metric: 'Top skills',
      cell: (role) =>
        role.topSkills.length === 0 ? (
          <p className={styles.note}>No skills recorded for this role yet.</p>
        ) : (
          <ol className={styles.skills}>
            {role.topSkills.map((skill) => (
              <li key={skill.skillId} className={styles.skill}>
                <span className={styles.skillText}>
                  <span className={styles.skillName}>{skill.skillName}</span>
                  <span className={styles.skillCount}>{pluralize(skill.jobCount, 'job')}</span>
                </span>
              </li>
            ))}
          </ol>
        ),
    },
  ];

  return (
    <div className={styles.tableWrap}>
      <table className={styles.table}>
        <caption className="visually-hidden">
          Comparison of {roles.map((role) => role.roleName).join(' and ')}
        </caption>
        <thead>
          <tr>
            <th scope="col" className={styles.metricColumn}>
              <span className="visually-hidden">Metric</span>
            </th>
            {roles.map((role) => (
              <th key={role.roleId} scope="col">
                {role.roleName}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.metric}>
              <th scope="row">{row.metric}</th>
              {roles.map((role) => (
                <td key={role.roleId}>{row.cell(role)}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
