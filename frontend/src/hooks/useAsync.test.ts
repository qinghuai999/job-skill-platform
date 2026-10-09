import { act, renderHook, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import { apiError, deferred } from '@/test/fixtures';

import { combineAsyncStates } from './asyncState';
import { useAsync, type AsyncTask } from './useAsync';

describe('useAsync', () => {
  it('goes from loading to success', async () => {
    const task: AsyncTask<string> = () => Promise.resolve('data');
    const { result } = renderHook(() => useAsync(task));

    expect(result.current.state).toEqual({ status: 'loading' });
    await waitFor(() => {
      expect(result.current.state).toEqual({ status: 'success', data: 'data' });
    });
  });

  it('reports a rejection as an ApiError, wrapping anything else that was thrown', async () => {
    const failure = apiError(503, 'JOB_SERVICE_UNAVAILABLE');
    const failing: AsyncTask<string> = () => Promise.reject(failure);
    const { result } = renderHook(() => useAsync(failing));
    await waitFor(() => {
      expect(result.current.state).toEqual({ status: 'error', error: failure });
    });

    const throwing: AsyncTask<string> = () => {
      throw new TypeError('bug');
    };
    const second = renderHook(() => useAsync(throwing));
    await waitFor(() => {
      expect(second.result.current.state).toMatchObject({ status: 'error', error: { code: 'UNKNOWN' } });
    });
  });

  it('runs the task again on reload, showing loading in between', async () => {
    const task = vi.fn<AsyncTask<string>>().mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR')).mockResolvedValueOnce('second');
    const { result } = renderHook(() => useAsync(task));
    await waitFor(() => {
      expect(result.current.state.status).toBe('error');
    });

    act(() => {
      result.current.reload();
    });

    expect(result.current.state).toEqual({ status: 'loading' });
    await waitFor(() => {
      expect(result.current.state).toEqual({ status: 'success', data: 'second' });
    });
    expect(task).toHaveBeenCalledTimes(2);
  });

  it('ignores a slow response that arrives after the task changed', async () => {
    const slow = deferred<string>();
    const first: AsyncTask<string> = () => slow.promise;
    const second: AsyncTask<string> = () => Promise.resolve('new');
    const { result, rerender } = renderHook(({ task }) => useAsync(task), { initialProps: { task: first } });

    rerender({ task: second });
    await waitFor(() => {
      expect(result.current.state).toEqual({ status: 'success', data: 'new' });
    });

    await act(async () => {
      slow.resolve('stale');
      await slow.promise;
    });
    expect(result.current.state).toEqual({ status: 'success', data: 'new' });
  });

  it('aborts the request when the component unmounts', () => {
    let seen: AbortSignal | undefined;
    const task: AsyncTask<string> = (signal) => {
      seen = signal;
      return new Promise<string>(() => undefined);
    };
    const { unmount } = renderHook(() => useAsync(task));
    expect(seen?.aborted).toBe(false);

    unmount();
    expect(seen?.aborted).toBe(true);
  });

  it('lets loaded data be edited in place', async () => {
    const task: AsyncTask<number[]> = () => Promise.resolve([1, 2, 3]);
    const { result } = renderHook(() => useAsync(task));
    await waitFor(() => {
      expect(result.current.state.status).toBe('success');
    });

    act(() => {
      result.current.setData((items) => items.filter((item) => item !== 2));
    });

    expect(result.current.state).toEqual({ status: 'success', data: [1, 3] });
  });
});

describe('combineAsyncStates', () => {
  const error = apiError(500, 'INTERNAL_ERROR');

  it('is an error if either side failed', () => {
    expect(combineAsyncStates({ status: 'error', error }, { status: 'loading' })).toEqual({ status: 'error', error });
    expect(combineAsyncStates({ status: 'success', data: 1 }, { status: 'error', error })).toEqual({ status: 'error', error });
  });

  it('is loading until both sides have loaded', () => {
    expect(combineAsyncStates({ status: 'success', data: 1 }, { status: 'loading' })).toEqual({ status: 'loading' });
  });

  it('pairs the data when both succeeded', () => {
    expect(combineAsyncStates({ status: 'success', data: 1 }, { status: 'success', data: 'a' })).toEqual({
      status: 'success',
      data: [1, 'a'],
    });
  });
});
