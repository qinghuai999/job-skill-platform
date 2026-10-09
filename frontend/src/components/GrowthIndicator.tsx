import type { RoleGrowth } from '@/types/api';
import { cx } from '@/utils/classNames';
import { formatGrowth, growthDirection, NOT_AVAILABLE } from '@/utils/format';

import { Badge } from './Badge';
import styles from './GrowthIndicator.module.css';

const ARROW_PATHS = {
  up: 'M6 9.5v-7m0 0L2.5 6M6 2.5 9.5 6',
  down: 'M6 2.5v7m0 0L2.5 6M6 9.5 9.5 6',
  flat: 'M2.5 6h7',
} as const;

type GrowthIndicatorProps = Pick<RoleGrowth, 'growthRate' | 'isNew'>;

/**
 * 30-day growth as a signed percentage. Three cases from the contract:
 * a new role (no previous period to divide by) gets a "New" badge, a missing rate with no
 * postings at all shows a dash, and everything else shows the percentage with a direction
 * arrow so colour is never the only cue.
 */
export function GrowthIndicator({ growthRate, isNew }: GrowthIndicatorProps) {
  if (isNew) {
    return <Badge tone="accent">New</Badge>;
  }
  if (growthRate === null) {
    return (
      <span className={cx(styles.growth, styles.none)}>
        <span aria-hidden="true">{NOT_AVAILABLE}</span>
        <span className="visually-hidden">No growth figure</span>
      </span>
    );
  }

  const direction = growthDirection(growthRate);
  return (
    <span className={cx(styles.growth, styles[direction])}>
      <svg width="12" height="12" viewBox="0 0 12 12" fill="none" aria-hidden="true">
        <path d={ARROW_PATHS[direction]} stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      {formatGrowth(growthRate)}
    </span>
  );
}
