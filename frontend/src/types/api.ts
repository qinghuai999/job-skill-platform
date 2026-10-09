/**
 * Types mirroring docs/API_CONTRACT.md. Field names and nullability follow the contract exactly;
 * anything the UI derives (labels, formatted values) lives elsewhere.
 */

// ---------- Errors ----------

export interface FieldError {
  field: string;
  message: string;
}

/** The error body every service returns. */
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: FieldError[];
}

// ---------- Pagination ----------

export interface Page<T> {
  content: T[];
  /** Zero-based. */
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

// ---------- User service ----------

export type UserRole = 'USER' | 'ADMIN';

export interface User {
  id: number;
  email: string;
  displayName: string;
  role: UserRole;
}

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  /** Token lifetime in seconds. */
  expiresIn: number;
  user: User;
}

// ---------- Job service ----------

export const EMPLOYMENT_TYPES = ['FULL_TIME', 'PART_TIME', 'CONTRACT', 'CASUAL'] as const;
export type EmploymentType = (typeof EMPLOYMENT_TYPES)[number];

export function isEmploymentType(value: string): value is EmploymentType {
  return (EMPLOYMENT_TYPES as readonly string[]).includes(value);
}

export interface SkillRef {
  id: number;
  name: string;
}

export interface JobSummary {
  id: number;
  title: string;
  roleId: number;
  roleName: string;
  companyId: number;
  companyName: string;
  location: string;
  salaryMin: number | null;
  salaryMax: number | null;
  employmentType: EmploymentType;
  /** ISO date, e.g. `2026-10-01`. */
  postedDate: string;
  skills: SkillRef[];
}

export interface JobDetail extends JobSummary {
  description: string | null;
}

export interface JobSearchParams {
  keyword?: string;
  location?: string;
  /** Exact skill name. */
  skill?: string;
  minSalary?: number;
  employmentType?: EmploymentType;
  /** Zero-based. */
  page?: number;
  size?: number;
}

/** Body of `POST /api/jobs` and `PUT /api/jobs/{id}`. */
export interface JobWriteRequest {
  roleId: number;
  title: string;
  companyName: string;
  location: string;
  salaryMin: number | null;
  salaryMax: number | null;
  employmentType: EmploymentType;
  postedDate: string;
  description: string | null;
  skillIds: number[];
}

export interface JobRole {
  id: number;
  name: string;
  /** Enum name such as `SOFTWARE_DEVELOPMENT`. Kept open so a new category does not break the UI. */
  category: string;
}

export interface Skill {
  id: number;
  name: string;
  /** Enum name such as `PROGRAMMING_LANGUAGE`. */
  category: string;
}

export interface Company {
  id: number;
  name: string;
  industry: string | null;
}

// ---------- Analytics ----------

export interface PopularRole {
  roleId: number;
  roleName: string;
  jobCount: number;
}

/** Growth over the last 30 days compared with the 30 days before. */
export interface RoleGrowth {
  currentCount: number;
  previousCount: number;
  /** Fraction (`0.18` = +18%). `null` when there is no previous period to compare with. */
  growthRate: number | null;
  /** True when the role had no postings in the previous period but has some now. */
  isNew: boolean;
}

export interface TrendingRole extends RoleGrowth {
  roleId: number;
  roleName: string;
}

export interface PopularSkill {
  skillId: number;
  skillName: string;
  category: string;
  jobCount: number;
}

export interface RoleTopSkill {
  skillId: number;
  skillName: string;
  jobCount: number;
}

export interface RoleComparisonEntry extends RoleGrowth {
  roleId: number;
  roleName: string;
  jobCount: number;
  /** `null` when none of the role's postings advertise both salary bounds. */
  averageSalary: number | null;
  topSkills: RoleTopSkill[];
}

export interface RoleComparison {
  roles: RoleComparisonEntry[];
}

// ---------- Interaction service ----------

export interface Favourite {
  jobId: number;
  createdAt: string;
}

export interface FavouriteEntry extends Favourite {
  job: JobSummary;
}

export interface HistoryRecord {
  jobId: number;
  lastViewedAt: string;
}

export interface HistoryEntry extends HistoryRecord {
  job: JobSummary;
}
