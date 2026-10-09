import styles from './dashboard.module.css';
import { PopularRolesWidget } from './PopularRolesWidget';
import { PopularSkillsWidget } from './PopularSkillsWidget';
import { RecentJobsWidget } from './RecentJobsWidget';
import { TrendingRolesWidget } from './TrendingRolesWidget';

/**
 * The four dashboard widgets side by side. They are siblings that each start their own request
 * when they mount, so the four requests go out in parallel and settle independently.
 */
export function Dashboard() {
  return (
    <div className={styles.grid}>
      <PopularRolesWidget />
      <TrendingRolesWidget />
      <PopularSkillsWidget />
      <RecentJobsWidget />
    </div>
  );
}
