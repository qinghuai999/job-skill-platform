import { GrowthIndicator } from '@/components/GrowthIndicator';
import { useAsync } from '@/hooks/useAsync';
import * as jobApi from '@/services/jobApi';
import type { TrendingRole } from '@/types/api';
import { formatCount, pluralize } from '@/utils/format';

import styles from './dashboard.module.css';
import { DashboardWidget } from './DashboardWidget';

function describeCounts(role: TrendingRole): string {
  const current = `${pluralize(role.currentCount, 'posting')} in the last 30 days`;
  return role.isNew ? `${current}, none in the 30 days before` : `${current}, ${formatCount(role.previousCount)} in the 30 days before`;
}

export function TrendingRolesWidget() {
  const { state, reload } = useAsync(jobApi.getTrendingRoles);

  return (
    <DashboardWidget
      title="Trending roles"
      description="Fastest growth in postings: the last 30 days against the 30 days before."
      state={state}
      onRetry={reload}
      emptyMessage="No role has had postings in the last 60 days."
    >
      {(roles) => (
        <ol className={styles.rows}>
          {roles.map((role, index) => (
            <li key={role.roleId} className={styles.row}>
              <div className={styles.rowMain}>
                <span className={styles.rank} aria-hidden="true">
                  {index + 1}
                </span>
                <div>
                  <p className={styles.rowTitle}>{role.roleName}</p>
                  <p className={styles.rowMeta}>{describeCounts(role)}</p>
                </div>
              </div>
              <GrowthIndicator growthRate={role.growthRate} isNew={role.isNew} />
            </li>
          ))}
        </ol>
      )}
    </DashboardWidget>
  );
}
