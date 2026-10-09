import { useCallback, useEffect, useState } from 'react';

import { asApiError, type ApiError } from '@/services/apiError';

/** Work to run. It receives a signal that is aborted when the result is no longer wanted. */
export type AsyncTask<T> = (signal: AbortSignal) => Promise<T>;

export type AsyncState<T> =
  | { status: 'loading' }
  | { status: 'success'; data: T }
  | { status: 'error'; error: ApiError };

type SettledState<T> = Exclude<AsyncState<T>, { status: 'loading' }>;

interface Settled<T> {
  task: AsyncTask<T>;
  attempt: number;
  state: SettledState<T>;
}

export interface UseAsyncResult<T> {
  state: AsyncState<T>;
  /** Runs the task again (the retry button). */
  reload: () => void;
  /** Edits loaded data in place, e.g. dropping a list item after it was deleted on the server. */
  setData: (update: (current: T) => T) => void;
}

const LOADING = { status: 'loading' } as const;

/**
 * Runs `task` on mount and whenever its identity changes, and reports loading / success / error.
 *
 * `task` must be referentially stable between renders that want the same data: pass a
 * module-level function (`useAsync(jobApi.getRoles)`) or wrap it in `useCallback`. A result
 * that arrives after the task changed or the component unmounted is discarded, so a slow
 * response can never overwrite a newer one.
 */
export function useAsync<T>(task: AsyncTask<T>): UseAsyncResult<T> {
  const [attempt, setAttempt] = useState(0);
  const [settled, setSettled] = useState<Settled<T> | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    const settle = (state: SettledState<T>) => {
      if (!controller.signal.aborted) {
        setSettled({ task, attempt, state });
      }
    };

    // The Promise constructor turns a synchronous throw inside `task` into a rejection.
    new Promise<T>((resolve) => {
      resolve(task(controller.signal));
    }).then(
      (data) => {
        settle({ status: 'success', data });
      },
      (error: unknown) => {
        settle({ status: 'error', error: asApiError(error) });
      },
    );

    return () => {
      controller.abort();
    };
  }, [task, attempt]);

  const reload = useCallback(() => {
    setAttempt((current) => current + 1);
  }, []);

  const setData = useCallback((update: (current: T) => T) => {
    setSettled((current) => {
      if (current?.state.status !== 'success') {
        return current;
      }
      return { ...current, state: { status: 'success', data: update(current.state.data) } };
    });
  }, []);

  // "Loading" is derived rather than stored: until a result for exactly this task and attempt
  // has arrived, whatever is in `settled` belongs to an earlier request.
  const isCurrent = settled !== null && settled.task === task && settled.attempt === attempt;
  return { state: isCurrent ? settled.state : LOADING, reload, setData };
}
