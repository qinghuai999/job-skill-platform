import { cx } from '@/utils/classNames';

import styles from './Spinner.module.css';

interface SpinnerProps {
  /** Announced to screen readers and shown next to the spinner. */
  label?: string;
  /** Centres the spinner in the space a loaded section will occupy. */
  block?: boolean;
}

export function Spinner({ label = 'Loading…', block = false }: SpinnerProps) {
  return (
    <div className={cx(styles.wrapper, block && styles.block)} role="status">
      <span className={styles.spinner} aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}
