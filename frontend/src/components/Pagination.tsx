import { Link } from 'react-router';

import { cx } from '@/utils/classNames';

import styles from './Pagination.module.css';
import { getPaginationItems } from './paginationItems';

interface PaginationProps {
  /** Zero-based, as the API reports it. Shown to the user one-based. */
  page: number;
  totalPages: number;
  /** URL for a zero-based page. Pages are links so they can be opened, shared and bookmarked. */
  hrefForPage: (page: number) => string;
  /** Called after a page link is followed, e.g. to scroll back to the top of the list. */
  onNavigate?: () => void;
}

export function Pagination({ page, totalPages, hrefForPage, onNavigate }: PaginationProps) {
  if (totalPages <= 1) {
    return null;
  }

  const stepLink = (label: string, target: number, enabled: boolean) =>
    enabled ? (
      <Link className={cx(styles.item, styles.step)} to={hrefForPage(target)} onClick={onNavigate}>
        {label}
      </Link>
    ) : (
      <span className={cx(styles.item, styles.step, styles.disabled)} aria-disabled="true">
        {label}
      </span>
    );

  return (
    <nav className={styles.pagination} aria-label="Pagination">
      {stepLink('Previous', page - 1, page > 0)}
      {getPaginationItems(page, totalPages).map((item, index) =>
        item === 'gap' ? (
          // The index is a stable key here: gaps have no identity of their own.
          <span key={`gap-${index}`} className={cx(styles.item, styles.gap)} aria-hidden="true">
            …
          </span>
        ) : (
          <Link
            key={item}
            className={cx(styles.item, item === page && styles.current)}
            to={hrefForPage(item)}
            aria-label={`Page ${item + 1}`}
            aria-current={item === page ? 'page' : undefined}
            onClick={onNavigate}
          >
            {item + 1}
          </Link>
        ),
      )}
      {stepLink('Next', page + 1, page < totalPages - 1)}
    </nav>
  );
}
