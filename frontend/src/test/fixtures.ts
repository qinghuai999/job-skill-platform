import { ApiError, type ApiErrorCode } from '@/services/apiError';
import { sessionStore } from '@/services/sessionStore';
import type { FieldError, JobDetail, JobRole, JobSummary, Skill, User } from '@/types/api';

/** Sample data shaped exactly like the examples in docs/API_CONTRACT.md. */

export const USER: User = { id: 1, email: 'kiki@example.com', displayName: 'Kiki', role: 'USER' };
export const ADMIN: User = { id: 2, email: 'admin@example.com', displayName: 'Administrator', role: 'ADMIN' };

export const ROLES: JobRole[] = [
  { id: 1, name: 'Backend Developer', category: 'SOFTWARE_DEVELOPMENT' },
  { id: 3, name: 'Data Engineer', category: 'DATA_AI' },
];

export const SKILLS: Skill[] = [
  { id: 1, name: 'Java', category: 'PROGRAMMING_LANGUAGE' },
  { id: 2, name: 'Python', category: 'PROGRAMMING_LANGUAGE' },
  { id: 11, name: 'Spring Boot', category: 'FRAMEWORK' },
];

export function makeJob(overrides: Partial<JobSummary> = {}): JobSummary {
  return {
    id: 12,
    title: 'Backend Developer',
    roleId: 1,
    roleName: 'Backend Developer',
    companyId: 7,
    companyName: 'ABC Technology',
    location: 'Sydney',
    salaryMin: 110000,
    salaryMax: 140000,
    employmentType: 'FULL_TIME',
    postedDate: '2026-10-01',
    skills: [
      { id: 1, name: 'Java' },
      { id: 11, name: 'Spring Boot' },
    ],
    ...overrides,
  };
}

export function makeJobDetail(overrides: Partial<JobDetail> = {}): JobDetail {
  return { ...makeJob(), description: 'Build and run our services.', ...overrides };
}

export function apiError(status: number, code: ApiErrorCode, message = 'Server message', fieldErrors?: FieldError[]): ApiError {
  return new ApiError({ status, code, message, fieldErrors });
}

/** Starts a session as if the user had just logged in. */
export function signIn(user: User, expiresIn = 3600): void {
  sessionStore.start({ accessToken: `token-for-${user.id}`, expiresIn, user });
}

/** A promise that never settles: keeps a request "in flight" for as long as a test needs. */
export function pending<T>(): Promise<T> {
  return new Promise<T>(() => undefined);
}

/** A promise settled by the test, for controlling the order in which requests finish. */
export function deferred<T>(): { promise: Promise<T>; resolve: (value: T) => void; reject: (reason: unknown) => void } {
  let resolve!: (value: T) => void;
  let reject!: (reason: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}
