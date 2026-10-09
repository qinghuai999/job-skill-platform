import { Button } from '@/components/Button';
import { cx } from '@/utils/classNames';

import styles from './FavouriteButton.module.css';
import { useFavouriteToggle } from './useFavouriteToggle';

function StarIcon({ filled }: { filled: boolean }) {
  return (
    <svg width="16" height="16" viewBox="0 0 16 16" fill={filled ? 'currentColor' : 'none'} aria-hidden="true">
      <path
        d="m8 1.8 1.9 3.9 4.3.6-3.1 3 .7 4.3L8 11.6l-3.8 2 .7-4.3-3.1-3 4.3-.6L8 1.8Z"
        stroke="currentColor"
        strokeWidth="1.3"
        strokeLinejoin="round"
      />
    </svg>
  );
}

/**
 * Saves or unsaves one job. It is a toggle button (`aria-pressed`), and it degrades on its
 * own: if the interaction service is down, the rest of the job page is unaffected.
 */
export function FavouriteButton({ jobId }: { jobId: number }) {
  const { status, isFavourite, pending, error, toggle, retry } = useFavouriteToggle(jobId);

  return (
    <div className={styles.wrapper}>
      <Button
        className={cx(isFavourite && styles.saved)}
        aria-pressed={isFavourite}
        disabled={status !== 'ready'}
        loading={pending}
        onClick={toggle}
      >
        {!pending && <StarIcon filled={isFavourite} />}
        {isFavourite ? 'Saved to favourites' : 'Save to favourites'}
      </Button>
      {status === 'unavailable' && (
        <p className={styles.note} role="status">
          Favourites are unavailable right now.
          <Button variant="ghost" size="sm" onClick={retry}>
            Retry
          </Button>
        </p>
      )}
      {error && (
        <p className={cx(styles.note, styles.error)} role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
