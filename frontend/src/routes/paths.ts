/** Every route in the app. Components link through these so a path is only ever written once. */
export const paths = {
  login: '/login',
  register: '/register',
  dashboard: '/dashboard',
  jobs: '/jobs',
  jobNew: '/jobs/new',
  job: (id: number) => `/jobs/${id}`,
  jobEdit: (id: number) => `/jobs/${id}/edit`,
  compare: '/compare',
  favourites: '/favourites',
  history: '/history',
} as const;

/** The job search filtered to one skill. */
export function jobsWithSkill(skillName: string): string {
  return `${paths.jobs}?${new URLSearchParams({ skill: skillName }).toString()}`;
}

/** A route parameter as a positive integer id, or `null` if it is anything else. */
export function parseIdParam(value: string | undefined): number | null {
  if (value === undefined || !/^[1-9]\d*$/.test(value)) {
    return null;
  }
  const id = Number(value);
  return Number.isSafeInteger(id) ? id : null;
}
