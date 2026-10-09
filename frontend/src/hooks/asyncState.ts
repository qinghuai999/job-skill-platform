import type { AsyncState } from './useAsync';

/**
 * Merges two independent requests that one view needs together: an error in either wins,
 * then loading in either, and only when both have succeeded is there data.
 */
export function combineAsyncStates<A, B>(first: AsyncState<A>, second: AsyncState<B>): AsyncState<[A, B]> {
  if (first.status === 'error') {
    return first;
  }
  if (second.status === 'error') {
    return second;
  }
  if (first.status === 'loading' || second.status === 'loading') {
    return { status: 'loading' };
  }
  return { status: 'success', data: [first.data, second.data] };
}
