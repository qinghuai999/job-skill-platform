import { Alert } from '@/components/Alert';
import { AsyncView } from '@/components/AsyncView';
import { Card } from '@/components/Card';
import { EmptyState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { ComparisonResult } from '@/features/compare/ComparisonResult';
import { RoleSelectors } from '@/features/compare/RoleSelectors';
import { useCompareSelection } from '@/features/compare/useCompareSelection';
import { useAsync } from '@/hooks/useAsync';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import * as jobApi from '@/services/jobApi';

import styles from './pages.module.css';

export function ComparePage() {
  useDocumentTitle('Compare roles');
  const roles = useAsync(jobApi.getRoles);
  const { firstId, secondId, select, swap } = useCompareSelection();

  let result;
  if (firstId === null || secondId === null) {
    result = (
      <EmptyState
        title="Choose two roles to compare"
        message="You will see their job counts, average salary, 30-day growth and most requested skills side by side."
      />
    );
  } else if (firstId === secondId) {
    // Only reachable by editing the URL: the selectors never offer the same role twice.
    result = <Alert tone="error">Choose two different roles to compare.</Alert>;
  } else {
    result = <ComparisonResult firstId={firstId} secondId={secondId} />;
  }

  return (
    <>
      <PageHeader
        title="Compare roles"
        description="Pick two career directions and see how demand, pay and required skills differ."
      />
      <div className={styles.stack}>
        <Card title="Roles">
          <AsyncView
            state={roles.state}
            onRetry={roles.reload}
            compact
            loadingLabel="Loading roles…"
            errorTitle="Roles could not be loaded"
            isEmpty={(list) => list.length === 0}
            empty={<EmptyState compact title="No roles yet" message="Roles appear once they have been added." />}
          >
            {(list) => (
              <RoleSelectors roles={list} firstId={firstId} secondId={secondId} onSelect={select} onSwap={swap} />
            )}
          </AsyncView>
        </Card>
        <Card title="Comparison">{result}</Card>
      </div>
    </>
  );
}
