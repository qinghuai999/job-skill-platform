import { useCallback } from 'react';

import { combineAsyncStates } from '@/hooks/asyncState';
import { useAsync, type AsyncState } from '@/hooks/useAsync';
import * as jobApi from '@/services/jobApi';
import type { Company, JobRole, Skill } from '@/types/api';

export interface JobFormOptions {
  roles: JobRole[];
  skills: Skill[];
  companies: Company[];
}

interface UseJobFormOptions {
  state: AsyncState<JobFormOptions>;
  reload: () => void;
}

const NO_COMPANIES: Company[] = [];

/**
 * Loads the lookups the job form chooses from, in parallel. Roles and skills are required: the
 * form cannot be filled in without them. Companies are only suggestions for a free-text input,
 * so if that request is slow or fails the form is shown anyway, without suggestions.
 */
export function useJobFormOptions(): UseJobFormOptions {
  const roles = useAsync(jobApi.getRoles);
  const skills = useAsync(jobApi.getSkills);
  const companies = useAsync(jobApi.getCompanies);

  const required = combineAsyncStates(roles.state, skills.state);
  const companyList = companies.state.status === 'success' ? companies.state.data : NO_COMPANIES;

  const state: AsyncState<JobFormOptions> =
    required.status === 'success'
      ? { status: 'success', data: { roles: required.data[0], skills: required.data[1], companies: companyList } }
      : required;

  const { reload: reloadRoles } = roles;
  const { reload: reloadSkills } = skills;
  const reload = useCallback(() => {
    reloadRoles();
    reloadSkills();
  }, [reloadRoles, reloadSkills]);

  return { state, reload };
}
