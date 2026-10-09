import { useState, type FormEvent, type ReactNode } from 'react';

import { Button } from '@/components/Button';
import { SelectField, TextField } from '@/components/Field';
import type { AsyncState } from '@/hooks/useAsync';
import { EMPLOYMENT_TYPES, isEmploymentType, type Skill } from '@/types/api';
import { EMPLOYMENT_TYPE_LABELS } from '@/utils/labels';

import styles from './JobFilterBar.module.css';
import { hasActiveFilters, validateMinSalary, type JobFilterValues } from './jobSearchParams';

interface JobFilterBarProps {
  /** The filters currently applied (from the URL). */
  applied: JobFilterValues;
  skills: AsyncState<Skill[]>;
  onRetrySkills: () => void;
  onApply: (filters: JobFilterValues) => void;
  onClear: () => void;
}

/**
 * The job search filters. Text inputs are drafts that are applied on submit (Enter or the
 * Search button), so typing never triggers a request; the two selects apply as soon as they
 * change. The parent remounts this component when the URL changes, which resets the drafts.
 */
export function JobFilterBar({ applied, skills, onRetrySkills, onApply, onClear }: JobFilterBarProps) {
  const [draft, setDraft] = useState(applied);
  const [minSalaryError, setMinSalaryError] = useState<string | null>(null);

  const setDraftField = (field: 'keyword' | 'location' | 'minSalary', value: string) => {
    setDraft((current) => ({ ...current, [field]: value }));
  };

  function apply(next: JobFilterValues) {
    const error = validateMinSalary(next.minSalary);
    setMinSalaryError(error);
    if (error === null) {
      onApply({ ...next, minSalary: next.minSalary.trim() });
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    apply(draft);
  }

  function applySelect(change: Pick<JobFilterValues, 'skill'> | Pick<JobFilterValues, 'employmentType'>) {
    const next = { ...draft, ...change };
    setDraft(next);
    apply(next);
  }

  // The applied skill stays selectable even if the lookup failed or no longer lists it.
  const skillNames = skills.status === 'success' ? skills.data.map((skill) => skill.name) : [];
  if (draft.skill !== '' && !skillNames.includes(draft.skill)) {
    skillNames.unshift(draft.skill);
  }

  let skillHint: ReactNode;
  if (skills.status === 'loading') {
    skillHint = 'Loading skills…';
  } else if (skills.status === 'error') {
    skillHint = (
      <span className={styles.lookupError}>
        Skills could not be loaded.
        <button type="button" className={styles.inlineButton} onClick={onRetrySkills}>
          Retry
        </button>
      </span>
    );
  }

  return (
    <form className={styles.form} onSubmit={handleSubmit} role="search" aria-label="Job filters" noValidate>
      <TextField
        className={styles.keyword}
        label="Keyword"
        name="keyword"
        type="search"
        placeholder="Title, company or description"
        optional
        hideOptionalMark
        value={draft.keyword}
        onChange={(event) => {
          setDraftField('keyword', event.target.value);
        }}
      />
      <TextField
        label="Location"
        name="location"
        placeholder="e.g. Sydney"
        optional
        hideOptionalMark
        value={draft.location}
        onChange={(event) => {
          setDraftField('location', event.target.value);
        }}
      />
      <SelectField
        label="Skill"
        name="skill"
        optional
        hideOptionalMark
        hint={skillHint}
        value={draft.skill}
        onChange={(event) => {
          applySelect({ skill: event.target.value });
        }}
      >
        <option value="">Any skill</option>
        {skillNames.map((name) => (
          <option key={name} value={name}>
            {name}
          </option>
        ))}
      </SelectField>
      <TextField
        label="Minimum salary"
        name="minSalary"
        inputMode="numeric"
        placeholder="e.g. 90000"
        optional
        hideOptionalMark
        value={draft.minSalary}
        error={minSalaryError ?? undefined}
        onChange={(event) => {
          setDraftField('minSalary', event.target.value);
        }}
      />
      <SelectField
        label="Employment type"
        name="employmentType"
        optional
        hideOptionalMark
        value={draft.employmentType}
        onChange={(event) => {
          const { value } = event.target;
          applySelect({ employmentType: isEmploymentType(value) ? value : '' });
        }}
      >
        <option value="">Any type</option>
        {EMPLOYMENT_TYPES.map((type) => (
          <option key={type} value={type}>
            {EMPLOYMENT_TYPE_LABELS[type]}
          </option>
        ))}
      </SelectField>

      <div className={styles.actions}>
        <Button type="submit" variant="primary">
          Search
        </Button>
        {hasActiveFilters(applied) && (
          <Button variant="ghost" onClick={onClear}>
            Clear filters
          </Button>
        )}
      </div>
    </form>
  );
}
