import { useId, useState, type FormEvent } from 'react';

import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { SelectField, TextAreaField, TextField } from '@/components/Field';
import { LinkButton } from '@/components/LinkButton';
import { useFocusFirstInvalid } from '@/hooks/useFocusFirstInvalid';
import { asApiError, type ApiError } from '@/services/apiError';
import { EMPLOYMENT_TYPES, isEmploymentType, type Company, type JobRole, type JobWriteRequest, type Skill } from '@/types/api';
import { describeError } from '@/utils/errorMessages';
import { mapFieldErrors } from '@/utils/fieldErrors';
import { groupByCategory } from '@/utils/groupByCategory';
import { EMPLOYMENT_TYPE_LABELS } from '@/utils/labels';

import styles from './JobForm.module.css';
import { JOB_FIELD_LIMITS, JOB_FORM_FIELDS, parseJobForm, type JobFormErrors, type JobFormValues } from './jobFormModel';
import { SkillPicker } from './SkillPicker';

interface JobFormProps {
  initialValues: JobFormValues;
  roles: JobRole[];
  skills: Skill[];
  /** Existing companies, offered as suggestions. May be empty; any name can still be typed. */
  companies: Company[];
  submitLabel: string;
  /** Where Cancel goes. */
  cancelTo: string;
  /**
   * Saves the job. If it rejects, the error is shown here (on the fields it concerns where
   * possible) and the form stays open; if it resolves, the caller navigates away.
   */
  onSubmit: (request: JobWriteRequest) => Promise<void>;
}

/** What to tell the user when the save was rejected for a reason that is not field-specific. */
function describeSaveError(error: ApiError): string {
  if (error.status === 403) {
    return 'Your account is not allowed to add or edit job postings. Only administrators can do this.';
  }
  if (error.code === 'JOB_NOT_FOUND') {
    return 'This job posting no longer exists, so it cannot be updated.';
  }
  return describeError(error);
}

/** The one form used to both add and edit a job posting (spec 11). */
export function JobForm({ initialValues, roles, skills, companies, submitLabel, cancelTo, onSubmit }: JobFormProps) {
  const [values, setValues] = useState(initialValues);
  const [errors, setErrors] = useState<JobFormErrors>({});
  const [formErrors, setFormErrors] = useState<string[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const { formRef, focusFirstInvalid } = useFocusFirstInvalid();
  const companyListId = useId();

  function setField<Field extends keyof JobFormValues>(field: Field, value: JobFormValues[Field]) {
    setValues((current) => ({ ...current, [field]: value }));
  }

  async function save(request: JobWriteRequest) {
    setSubmitting(true);
    setFormErrors([]);
    try {
      await onSubmit(request);
    } catch (error) {
      const apiError = asApiError(error);
      const mapped = mapFieldErrors(apiError.fieldErrors, JOB_FORM_FIELDS);
      const hasFieldErrors = Object.keys(mapped.fields).length > 0;
      setErrors(mapped.fields);
      // Field errors speak for themselves; otherwise explain the failure at form level.
      setFormErrors(hasFieldErrors || mapped.unmatched.length > 0 ? mapped.unmatched : [describeSaveError(apiError)]);
      if (hasFieldErrors) {
        focusFirstInvalid();
      }
      setSubmitting(false);
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const result = parseJobForm(values);
    if (!result.ok) {
      setErrors(result.errors);
      setFormErrors([]);
      focusFirstInvalid();
      return;
    }
    setErrors({});
    void save(result.request);
  }

  return (
    <form ref={formRef} className={styles.form} onSubmit={handleSubmit} noValidate>
      {formErrors.length > 0 && (
        <div className={styles.full}>
          <Alert tone="error">
            {formErrors.length === 1 ? (
              formErrors[0]
            ) : (
              <>
                The job could not be saved:
                <ul>
                  {formErrors.map((message) => (
                    <li key={message}>{message}</li>
                  ))}
                </ul>
              </>
            )}
          </Alert>
        </div>
      )}

      <TextField
        className={styles.full}
        label="Job title"
        name="title"
        maxLength={JOB_FIELD_LIMITS.title}
        value={values.title}
        error={errors.title}
        onChange={(event) => {
          setField('title', event.target.value);
        }}
      />

      <SelectField
        label="Role"
        name="roleId"
        hint="The career direction this posting counts towards in the analytics."
        value={values.roleId}
        error={errors.roleId}
        onChange={(event) => {
          setField('roleId', event.target.value);
        }}
      >
        <option value="">Choose a role</option>
        {groupByCategory(roles).map((group) => (
          <optgroup key={group.category} label={group.label}>
            {group.items.map((role) => (
              <option key={role.id} value={role.id}>
                {role.name}
              </option>
            ))}
          </optgroup>
        ))}
      </SelectField>

      <TextField
        label="Company"
        name="companyName"
        list={companyListId}
        autoComplete="off"
        maxLength={JOB_FIELD_LIMITS.companyName}
        hint="Pick an existing company or type a new name; a new company is created on save."
        value={values.companyName}
        error={errors.companyName}
        onChange={(event) => {
          setField('companyName', event.target.value);
        }}
      />
      <datalist id={companyListId}>
        {companies.map((company) => (
          <option key={company.id} value={company.name}>
            {company.industry ?? undefined}
          </option>
        ))}
      </datalist>

      <TextField
        label="Location"
        name="location"
        maxLength={JOB_FIELD_LIMITS.location}
        value={values.location}
        error={errors.location}
        onChange={(event) => {
          setField('location', event.target.value);
        }}
      />

      <SelectField
        label="Employment type"
        name="employmentType"
        value={values.employmentType}
        error={errors.employmentType}
        onChange={(event) => {
          const { value } = event.target;
          setField('employmentType', isEmploymentType(value) ? value : '');
        }}
      >
        <option value="">Choose a type</option>
        {EMPLOYMENT_TYPES.map((type) => (
          <option key={type} value={type}>
            {EMPLOYMENT_TYPE_LABELS[type]}
          </option>
        ))}
      </SelectField>

      <TextField
        label="Minimum salary"
        name="salaryMin"
        inputMode="decimal"
        placeholder="e.g. 110000"
        optional
        hint="Annual amount. Leave empty if not advertised."
        value={values.salaryMin}
        error={errors.salaryMin}
        onChange={(event) => {
          setField('salaryMin', event.target.value);
        }}
      />

      <TextField
        label="Maximum salary"
        name="salaryMax"
        inputMode="decimal"
        placeholder="e.g. 140000"
        optional
        hint="Annual amount. Leave empty if not advertised."
        value={values.salaryMax}
        error={errors.salaryMax}
        onChange={(event) => {
          setField('salaryMax', event.target.value);
        }}
      />

      <TextField
        label="Posted date"
        name="postedDate"
        type="date"
        value={values.postedDate}
        error={errors.postedDate}
        onChange={(event) => {
          setField('postedDate', event.target.value);
        }}
      />

      <TextAreaField
        className={styles.full}
        label="Description"
        name="description"
        optional
        rows={8}
        value={values.description}
        error={errors.description}
        onChange={(event) => {
          setField('description', event.target.value);
        }}
      />

      <div className={styles.full}>
        <SkillPicker
          skills={skills}
          selected={values.skillIds}
          error={errors.skillIds}
          onChange={(skillIds) => {
            setField('skillIds', skillIds);
          }}
        />
      </div>

      <div className={styles.actions}>
        <Button type="submit" variant="primary" loading={submitting}>
          {submitting ? 'Saving…' : submitLabel}
        </Button>
        <LinkButton to={cancelTo}>Cancel</LinkButton>
      </div>
    </form>
  );
}
