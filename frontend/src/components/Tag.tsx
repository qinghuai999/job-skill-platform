import type { ReactNode } from 'react';
import { Link } from 'react-router';

import styles from './Tag.module.css';

interface TagProps {
  /** When given, the tag is a link. */
  to?: string;
  title?: string;
  children: ReactNode;
}

export function Tag({ to, title, children }: TagProps) {
  if (to) {
    return (
      <Link className={styles.tag} to={to} title={title}>
        {children}
      </Link>
    );
  }
  return (
    <span className={styles.tag} title={title}>
      {children}
    </span>
  );
}

interface TagListProps {
  /** Names the list for screen readers, e.g. "Skills". */
  label: string;
  children: ReactNode;
}

/** Lays tags out in a wrapping row. Each child should be an `<li>`. */
export function TagList({ label, children }: TagListProps) {
  return (
    <ul className={styles.list} aria-label={label}>
      {children}
    </ul>
  );
}
