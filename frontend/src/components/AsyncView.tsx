import type { ReactNode } from 'react';

import type { AsyncState } from '@/hooks/useAsync';
import type { ApiError } from '@/services/apiError';
import { describeError } from '@/utils/errorMessages';

import { ErrorState } from './ErrorState';
import { Spinner } from './Spinner';

interface AsyncViewProps<T> {
  state: AsyncState<T>;
  /** Shown as a "Try again" button in the default error state. */
  onRetry?: () => void;
  loadingLabel?: string;
  errorTitle?: string;
  /** Replaces the default error state, e.g. to show "not found" differently from "failed". */
  renderError?: (error: ApiError) => ReactNode;
  /** When it returns true, `empty` is rendered instead of `children`. */
  isEmpty?: (data: T) => boolean;
  empty?: ReactNode;
  /** Use the tighter spacing suited to a widget rather than a whole page. */
  compact?: boolean;
  children: (data: T) => ReactNode;
}

/**
 * Renders exactly one of the four states every data-driven view has (spec 40.13): loading,
 * error, empty or success. Using it everywhere is what guarantees there are no blank screens.
 */
export function AsyncView<T>({
  state,
  onRetry,
  loadingLabel,
  errorTitle,
  renderError,
  isEmpty,
  empty,
  compact,
  children,
}: AsyncViewProps<T>) {
  if (state.status === 'loading') {
    return <Spinner block label={loadingLabel} />;
  }
  if (state.status === 'error') {
    return renderError ? (
      renderError(state.error)
    ) : (
      <ErrorState title={errorTitle} message={describeError(state.error)} onRetry={onRetry} compact={compact} />
    );
  }
  if (isEmpty?.(state.data)) {
    return empty ?? null;
  }
  return children(state.data);
}
