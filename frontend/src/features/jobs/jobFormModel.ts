import { isEmploymentType, type EmploymentType, type JobDetail, type JobWriteRequest } from '@/types/api';

/**
 * The admin job form's data: what the inputs hold, the validation rules, and the conversion to
 * the request body. Pure functions, no React.
 *
 * The rules mirror `POST /api/jobs` in docs/API_CONTRACT.md so mistakes are caught before a
 * round trip. The server validates again and remains the authority.
 */

/** Input values. Everything typed into a text box is a string until it is submitted. */
export interface JobFormValues {
  roleId: string;
  title: string;
  companyName: string;
  location: string;
  salaryMin: string;
  salaryMax: string;
  employmentType: EmploymentType | '';
  postedDate: string;
  description: string;
  skillIds: number[];
}

export type JobFormField = keyof JobFormValues;
export type JobFormErrors = Partial<Record<JobFormField, string>>;

/** Also the request body's field names, which is how server `fieldErrors` find their input. */
export const JOB_FORM_FIELDS = [
  'roleId',
  'title',
  'companyName',
  'location',
  'salaryMin',
  'salaryMax',
  'employmentType',
  'postedDate',
  'description',
  'skillIds',
] as const satisfies readonly JobFormField[];

export const JOB_FIELD_LIMITS = {
  title: 200,
  companyName: 200,
  location: 150,
  description: 10_000,
} as const;

export function emptyJobForm(postedDate: string): JobFormValues {
  return {
    roleId: '',
    title: '',
    companyName: '',
    location: '',
    salaryMin: '',
    salaryMax: '',
    employmentType: '',
    postedDate,
    description: '',
    skillIds: [],
  };
}

export function jobToFormValues(job: JobDetail): JobFormValues {
  return {
    roleId: String(job.roleId),
    title: job.title,
    companyName: job.companyName,
    location: job.location,
    salaryMin: job.salaryMin === null ? '' : String(job.salaryMin),
    salaryMax: job.salaryMax === null ? '' : String(job.salaryMax),
    employmentType: isEmploymentType(job.employmentType) ? job.employmentType : '',
    postedDate: job.postedDate,
    description: job.description ?? '',
    skillIds: job.skills.map((skill) => skill.id),
  };
}

const AMOUNT = /^\d{1,12}(\.\d{1,2})?$/;
const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/;

/**
 * Reads a salary as typed. Empty means "not advertised" (`null`); a currency sign, spaces and
 * thousands separators are tolerated; anything else is `'invalid'`.
 */
export function parseSalary(input: string): number | null | 'invalid' {
  const cleaned = input.replace(/[$,\s]/g, '');
  if (cleaned === '') {
    return null;
  }
  return AMOUNT.test(cleaned) ? Number(cleaned) : 'invalid';
}

function isRealDate(value: string): boolean {
  const match = ISO_DATE.exec(value);
  if (!match) {
    return false;
  }
  const [, year, month, day] = match;
  const date = new Date(Date.UTC(Number(year), Number(month) - 1, Number(day)));
  return date.getUTCMonth() === Number(month) - 1 && date.getUTCDate() === Number(day);
}

function requiredText(value: string, label: string, max: number): string | undefined {
  const trimmed = value.trim();
  if (trimmed === '') {
    return `Enter ${label}.`;
  }
  if (trimmed.length > max) {
    return `Use ${max} characters or fewer (currently ${trimmed.length}).`;
  }
  return undefined;
}

export type JobFormResult = { ok: true; request: JobWriteRequest } | { ok: false; errors: JobFormErrors };

/**
 * Validates the form and, if it is valid, builds the request body. Returning both from one
 * function means a request can only ever be built from values that passed every rule.
 */
export function parseJobForm(values: JobFormValues): JobFormResult {
  const errors: JobFormErrors = {};
  const assign = (field: JobFormField, message: string | undefined) => {
    if (message !== undefined) {
      errors[field] = message;
    }
  };

  const roleId = /^[1-9]\d*$/.test(values.roleId) ? Number(values.roleId) : null;
  if (roleId === null) {
    errors.roleId = 'Choose a role.';
  }

  assign('title', requiredText(values.title, 'a job title', JOB_FIELD_LIMITS.title));
  assign('companyName', requiredText(values.companyName, 'a company name', JOB_FIELD_LIMITS.companyName));
  assign('location', requiredText(values.location, 'a location', JOB_FIELD_LIMITS.location));

  const salaryMin = parseSalary(values.salaryMin);
  const salaryMax = parseSalary(values.salaryMax);
  const amountMessage = 'Enter an amount in digits, like 110000, or leave it empty.';
  if (salaryMin === 'invalid') {
    errors.salaryMin = amountMessage;
  }
  if (salaryMax === 'invalid') {
    errors.salaryMax = amountMessage;
  }
  if (typeof salaryMin === 'number' && typeof salaryMax === 'number' && salaryMax < salaryMin) {
    errors.salaryMax = 'Maximum salary must be at least the minimum salary.';
  }

  const employmentType = values.employmentType === '' ? null : values.employmentType;
  if (employmentType === null) {
    errors.employmentType = 'Choose an employment type.';
  }

  if (values.postedDate === '') {
    errors.postedDate = 'Choose the date the job was posted.';
  } else if (!isRealDate(values.postedDate)) {
    errors.postedDate = 'Enter a valid date.';
  }

  const description = values.description.trim();
  if (description.length > JOB_FIELD_LIMITS.description) {
    errors.description = `Use ${JOB_FIELD_LIMITS.description.toLocaleString('en-AU')} characters or fewer (currently ${description.length.toLocaleString('en-AU')}).`;
  }

  if (
    Object.keys(errors).length > 0 ||
    roleId === null ||
    employmentType === null ||
    salaryMin === 'invalid' ||
    salaryMax === 'invalid'
  ) {
    return { ok: false, errors };
  }

  return {
    ok: true,
    request: {
      roleId,
      title: values.title.trim(),
      companyName: values.companyName.trim(),
      location: values.location.trim(),
      salaryMin,
      salaryMax,
      employmentType,
      postedDate: values.postedDate,
      description: description === '' ? null : description,
      skillIds: [...new Set(values.skillIds)],
    },
  };
}

/**
 * Today's date in UTC as `YYYY-MM-DD`: the default posted date for a new job.
 *
 * UTC rather than the browser's zone because the backend's analytics define "today" in UTC.
 * A local date that is already tomorrow in UTC (any Australian morning) would be a future
 * posting to the backend and would be left out of the current 30-day period.
 */
export function todayIsoDate(now: Date = new Date()): string {
  const month = String(now.getUTCMonth() + 1).padStart(2, '0');
  const day = String(now.getUTCDate()).padStart(2, '0');
  return `${now.getUTCFullYear()}-${month}-${day}`;
}
