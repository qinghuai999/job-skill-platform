import type { ReactNode } from 'react';

import { cx } from '@/utils/classNames';

import styles from './StatePanel.module.css';

interface EmptyStateProps {
  title: string;
  message?: string;
  /** A link or button that helps the user out of the empty state. */
  action?: ReactNode;
  compact?: boolean;
}

export function EmptyState({ title, message, action, compact = false }: EmptyStateProps) {
  return (
    <div className={cx(styles.panel, compact && styles.compact)}>
      <span className={styles.icon} aria-hidden="true">
        <svg width="20" height="20" viewBox="0 0 20 20" fill="none">
          <path d="M3 6.5 10 3l7 3.5v7L10 17l-7-3.5v-7Zm0 0L10 10m0 0 7-3.5M10 10v7" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </span>
      <p className={styles.title}>{title}</p>
      {message && <p className={styles.message}>{message}</p>}
      {action && <div className={styles.action}>{action}</div>}
    </div>
  );
}
