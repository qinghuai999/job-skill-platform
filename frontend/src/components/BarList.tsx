import type { CSSProperties, ReactNode } from 'react';

import styles from './BarList.module.css';

export interface BarListItem {
  key: string | number;
  label: ReactNode;
  /** Secondary text after the label, e.g. a category. */
  caption?: string;
  value: number;
  /** The value as text, e.g. "1,420 jobs". */
  valueLabel: string;
}

interface BarListProps {
  items: BarListItem[];
}

/**
 * A ranked list with a proportional bar per row: a bar chart drawn with CSS.
 * The numbers are real text, so the bars are decoration and hidden from screen readers.
 */
export function BarList({ items }: BarListProps) {
  const max = Math.max(...items.map((item) => item.value), 0);

  return (
    <ol className={styles.list}>
      {items.map((item, index) => {
        const share = max > 0 ? (item.value / max) * 100 : 0;
        return (
          <li key={item.key} className={styles.item}>
            <span className={styles.rank} aria-hidden="true">
              {index + 1}
            </span>
            <div>
              <div className={styles.row}>
                <span className={styles.label}>
                  {item.label}
                  {item.caption && <span className={styles.caption}>{item.caption}</span>}
                </span>
                <span className={styles.value}>{item.valueLabel}</span>
              </div>
              <div className={styles.track} aria-hidden="true">
                <div className={styles.fill} style={{ '--bar-size': `${share.toFixed(1)}%` } as CSSProperties} />
              </div>
            </div>
          </li>
        );
      })}
    </ol>
  );
}
