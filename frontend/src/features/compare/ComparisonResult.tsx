import { useCallback } from 'react';

import { AsyncView } from '@/components/AsyncView';
import { EmptyState } from '@/components/EmptyState';
import { ErrorState } from '@/components/ErrorState';
import { useAsync } from '@/hooks/useAsync';
import * as jobApi from '@/services/jobApi';
import { describeError } from '@/utils/errorMessages';

import { ComparisonTable } from './ComparisonTable';

interface ComparisonResultProps {
  firstId: number;
  secondId: number;
}

/** Fetches and shows the comparison for two different roles. One request; the backend aggregates. */
export function ComparisonResult({ firstId, secondId }: ComparisonResultProps) {
  const loadComparison = useCallback(
    (signal: AbortSignal) => jobApi.compareRoles(firstId, secondId, signal),
    [firstId, secondId],
  );
  const { state, reload } = useAsync(loadComparison);

  return (
    <AsyncView
      state={state}
      loadingLabel="Comparing roles…"
      isEmpty={(comparison) => comparison.roles.length === 0}
      empty={<EmptyState title="No comparison data" message="The server returned no data for these roles." />}
      renderError={(error) =>
        error.code === 'ROLE_NOT_FOUND' ? (
          <ErrorState
            title="Role not found"
            message="One of the selected roles no longer exists. Choose another role above."
          />
        ) : (
          <ErrorState title="The comparison could not be loaded" message={describeError(error)} onRetry={reload} />
        )
      }
    >
      {(comparison) => <ComparisonTable roles={comparison.roles} />}
    </AsyncView>
  );
}
