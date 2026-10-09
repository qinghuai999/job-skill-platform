import { useCallback, useState } from 'react';

import { useAsync } from '@/hooks/useAsync';
import { asApiError } from '@/services/apiError';
import * as interactionApi from '@/services/interactionApi';
import { describeError } from '@/utils/errorMessages';

interface FavouriteToggle {
  /** Whether the favourite ids have loaded; the state is unknown until they have. */
  status: 'loading' | 'ready' | 'unavailable';
  isFavourite: boolean;
  /** A save or remove request is in flight. */
  pending: boolean;
  /** Why the last save or remove failed, if it did. */
  error: string | null;
  toggle: () => void;
  /** Reloads the favourite ids after they failed to load. */
  retry: () => void;
}

/**
 * Favourite state for one job, read from `GET /interactions/favourites/ids` (which never calls
 * job-service) and changed with POST / DELETE. The UI flips only after the server confirms.
 */
export function useFavouriteToggle(jobId: number): FavouriteToggle {
  const { state, reload, setData } = useAsync(interactionApi.getFavouriteIds);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const ready = state.status === 'success';
  const isFavourite = ready && state.data.includes(jobId);

  const toggle = useCallback(() => {
    if (!ready || pending) {
      return;
    }

    async function save() {
      try {
        await interactionApi.addFavourite(jobId);
      } catch (cause) {
        // Already a favourite (saved in another tab): the outcome the user wanted.
        if (asApiError(cause).code !== 'FAVOURITE_ALREADY_EXISTS') {
          throw cause;
        }
      }
      setData((ids) => (ids.includes(jobId) ? ids : [...ids, jobId]));
    }

    async function remove() {
      await interactionApi.removeFavourite(jobId);
      setData((ids) => ids.filter((id) => id !== jobId));
    }

    setPending(true);
    setError(null);
    (isFavourite ? remove() : save())
      .catch((cause: unknown) => {
        setError(describeError(asApiError(cause)));
      })
      .finally(() => {
        setPending(false);
      });
  }, [ready, pending, isFavourite, jobId, setData]);

  const status = state.status === 'success' ? 'ready' : state.status === 'loading' ? 'loading' : 'unavailable';
  return { status, isFavourite, pending, error, toggle, retry: reload };
}
