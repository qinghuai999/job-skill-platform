import { BarList } from '@/components/BarList';
import { useAsync } from '@/hooks/useAsync';
import * as jobApi from '@/services/jobApi';
import { pluralize } from '@/utils/format';

import { DashboardWidget } from './DashboardWidget';

export function PopularRolesWidget() {
  const { state, reload } = useAsync(jobApi.getPopularRoles);

  return (
    <DashboardWidget
      title="Popular roles"
      description="Roles with the most job postings overall."
      state={state}
      onRetry={reload}
      emptyMessage="Popular roles appear once job postings have been added."
    >
      {(roles) => (
        <BarList
          items={roles.map((role) => ({
            key: role.roleId,
            label: role.roleName,
            value: role.jobCount,
            valueLabel: pluralize(role.jobCount, 'job'),
          }))}
        />
      )}
    </DashboardWidget>
  );
}
