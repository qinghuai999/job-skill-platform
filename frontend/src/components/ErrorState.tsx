import { cx } from '@/utils/classNames';

import { Button } from './Button';
import styles from './StatePanel.module.css';

interface ErrorStateProps {
  title?: string;
  message: string;
  /** When given, a "Try again" button is shown. */
  onRetry?: () => void;
  compact?: boolean;
}

export function ErrorState({ title = 'Something went wrong', message, onRetry, compact = false }: ErrorStateProps) {
  return (
    <div className={cx(styles.panel, styles.error, compact && styles.compact)} role="alert">
      <span className={styles.icon} aria-hidden="true">
        <svg width="20" height="20" viewBox="0 0 20 20" fill="none">
          <path d="M10 6v5m0 3h.01M10 2.5 18 17H2l8-14.5Z" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </span>
      <p className={styles.title}>{title}</p>
      <p className={styles.message}>{message}</p>
      {onRetry && (
        <div className={styles.action}>
          <Button size="sm" onClick={onRetry}>
            Try again
          </Button>
        </div>
      )}
    </div>
  );
}
