import type { ReactNode } from 'react';

import { cx } from '@/utils/classNames';

import styles from './Alert.module.css';

interface AlertProps {
  tone: 'info' | 'success' | 'error';
  /** When given, a "Dismiss" button is shown. */
  onDismiss?: () => void;
  children: ReactNode;
}

/** An inline message. Errors interrupt screen-reader users; the other tones wait their turn. */
export function Alert({ tone, onDismiss, children }: AlertProps) {
  return (
    <div className={cx(styles.alert, styles[tone])} role={tone === 'error' ? 'alert' : 'status'}>
      <div className={styles.content}>{children}</div>
      {onDismiss && (
        <button type="button" className={styles.dismiss} onClick={onDismiss}>
          Dismiss
        </button>
      )}
    </div>
  );
}
