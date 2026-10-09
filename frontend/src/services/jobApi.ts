import type {
  Company,
  JobDetail,
  JobRole,
  JobSearchParams,
  JobSummary,
  JobWriteRequest,
  Page,
  PopularRole,
  PopularSkill,
  RoleComparison,
  Skill,
  TrendingRole,
} from '@/types/api';

import { http } from './httpClient';

/** job-service endpoints. */

// ---------- Job postings ----------

export function searchJobs(params: JobSearchParams, signal?: AbortSignal): Promise<Page<JobSummary>> {
  return http.get<Page<JobSummary>>('/jobs', {
    signal,
    // Blank filters are left out entirely; `undefined` values are dropped by the client.
    params: {
      keyword: params.keyword?.trim() || undefined,
      location: params.location?.trim() || undefined,
      skill: params.skill || undefined,
      minSalary: params.minSalary,
      employmentType: params.employmentType,
      page: params.page,
      size: params.size,
    },
  });
}

export function getRecentJobs(limit?: number, signal?: AbortSignal): Promise<JobSummary[]> {
  return http.get<JobSummary[]>('/jobs/recent', { signal, params: { limit } });
}

export function getJob(id: number, signal?: AbortSignal): Promise<JobDetail> {
  return http.get<JobDetail>(`/jobs/${id}`, { signal });
}

/** ADMIN only; the backend enforces it. */
export function createJob(job: JobWriteRequest): Promise<JobDetail> {
  return http.post<JobDetail>('/jobs', job);
}

/** ADMIN only; the backend enforces it. */
export function updateJob(id: number, job: JobWriteRequest): Promise<JobDetail> {
  return http.put<JobDetail>(`/jobs/${id}`, job);
}

// ---------- Lookups ----------

export function getRoles(signal?: AbortSignal): Promise<JobRole[]> {
  return http.get<JobRole[]>('/roles', { signal });
}

export function getSkills(signal?: AbortSignal): Promise<Skill[]> {
  return http.get<Skill[]>('/skills', { signal });
}

export function getCompanies(signal?: AbortSignal): Promise<Company[]> {
  return http.get<Company[]>('/companies', { signal });
}

// ---------- Analytics ----------

export function getPopularRoles(signal?: AbortSignal): Promise<PopularRole[]> {
  return http.get<PopularRole[]>('/roles/popular', { signal });
}

export function getTrendingRoles(signal?: AbortSignal): Promise<TrendingRole[]> {
  return http.get<TrendingRole[]>('/roles/trending', { signal });
}

export function getPopularSkills(signal?: AbortSignal): Promise<PopularSkill[]> {
  return http.get<PopularSkill[]>('/skills/popular', { signal });
}

export function compareRoles(firstRoleId: number, secondRoleId: number, signal?: AbortSignal): Promise<RoleComparison> {
  return http.get<RoleComparison>('/roles/compare', {
    signal,
    params: { ids: `${firstRoleId},${secondRoleId}` },
  });
}
