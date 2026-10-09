import { Link } from 'react-router';

import { BarList } from '@/components/BarList';
import { useAsync } from '@/hooks/useAsync';
import { jobsWithSkill } from '@/routes/paths';
import * as jobApi from '@/services/jobApi';
import { pluralize } from '@/utils/format';
import { formatCategory } from '@/utils/labels';

import { DashboardWidget } from './DashboardWidget';

export function PopularSkillsWidget() {
  const { state, reload } = useAsync(jobApi.getPopularSkills);

  return (
    <DashboardWidget
      title="Popular skills"
      description="Skills required by the most job postings. Select one to see its jobs."
      state={state}
      onRetry={reload}
      emptyMessage="Popular skills appear once job postings list their required skills."
    >
      {(skills) => (
        <BarList
          items={skills.map((skill) => ({
            key: skill.skillId,
            label: <Link to={jobsWithSkill(skill.skillName)}>{skill.skillName}</Link>,
            caption: formatCategory(skill.category),
            value: skill.jobCount,
            valueLabel: pluralize(skill.jobCount, 'job'),
          }))}
        />
      )}
    </DashboardWidget>
  );
}
