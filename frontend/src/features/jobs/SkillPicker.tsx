import { useId } from 'react';

import type { Skill } from '@/types/api';
import { cx } from '@/utils/classNames';
import { pluralize } from '@/utils/format';
import { groupByCategory } from '@/utils/groupByCategory';

import styles from './SkillPicker.module.css';

interface SkillPickerProps {
  skills: Skill[];
  selected: number[];
  onChange: (selected: number[]) => void;
  error?: string;
}

/**
 * Multi-select for a job's required skills, grouped by skill category. Each skill is a real
 * checkbox styled as a chip, so it works with the keyboard and screen readers as checkboxes do.
 */
export function SkillPicker({ skills, selected, onChange, error }: SkillPickerProps) {
  const baseId = useId();
  const errorId = `${baseId}-error`;
  const selectedSet = new Set(selected);

  const toggle = (skillId: number, checked: boolean) => {
    onChange(checked ? [...selected, skillId] : selected.filter((id) => id !== skillId));
  };

  return (
    <fieldset className={styles.picker} aria-describedby={error ? errorId : undefined}>
      <legend className={styles.legend}>Required skills</legend>
      <p className={styles.summary}>
        {selected.length === 0 ? 'None selected. A job can be saved without skills.' : `${pluralize(selected.length, 'skill')} selected.`}
        {selected.length > 0 && (
          <button
            type="button"
            className={styles.clear}
            onClick={() => {
              onChange([]);
            }}
          >
            Clear selection
          </button>
        )}
      </p>

      <div className={cx(styles.groups, error && styles.invalid)}>
        {groupByCategory(skills).map((group) => {
          const groupId = `${baseId}-${group.category}`;
          return (
            <div key={group.category} role="group" aria-labelledby={groupId}>
              <p id={groupId} className={styles.groupLabel}>
                {group.label}
              </p>
              <div className={styles.options}>
                {group.items.map((skill) => (
                  <label key={skill.id} className={styles.option}>
                    <input
                      type="checkbox"
                      className={styles.checkbox}
                      name="skillIds"
                      value={skill.id}
                      checked={selectedSet.has(skill.id)}
                      onChange={(event) => {
                        toggle(skill.id, event.target.checked);
                      }}
                    />
                    <span className={styles.chip}>{skill.name}</span>
                  </label>
                ))}
              </div>
            </div>
          );
        })}
      </div>

      {error && (
        <p id={errorId} className={styles.error}>
          {error}
        </p>
      )}
    </fieldset>
  );
}
