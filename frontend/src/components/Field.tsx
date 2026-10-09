import {
  useId,
  type InputHTMLAttributes,
  type ReactNode,
  type SelectHTMLAttributes,
  type TextareaHTMLAttributes,
} from 'react';

import { cx } from '@/utils/classNames';

import styles from './Field.module.css';

interface FieldCommonProps {
  label: string;
  /** Short guidance shown under the control. */
  hint?: ReactNode;
  /** Validation message. Its presence marks the control invalid. */
  error?: string;
  /** Adds "(optional)" to the label. Required is the default and is not marked. */
  optional?: boolean;
  /** Keeps an optional field's label bare, for forms such as filters where everything is optional. */
  hideOptionalMark?: boolean;
}

interface FieldIds {
  controlId: string;
  hintId: string;
  errorId: string;
  describedBy: string | undefined;
}

/** Ids that tie a control to its label, hint and error for assistive technology. */
function useFieldIds(id: string | undefined, hint: ReactNode, error: string | undefined): FieldIds {
  const generatedId = useId();
  const controlId = id ?? generatedId;
  const hintId = `${controlId}-hint`;
  const errorId = `${controlId}-error`;
  const describedBy = [error ? errorId : null, hint ? hintId : null].filter(Boolean).join(' ') || undefined;
  return { controlId, hintId, errorId, describedBy };
}

interface FieldShellProps extends FieldCommonProps {
  ids: FieldIds;
  className?: string;
  children: ReactNode;
}

function FieldShell({ label, hint, error, optional, hideOptionalMark, ids, className, children }: FieldShellProps) {
  return (
    <div className={cx(styles.field, className)}>
      <label className={styles.label} htmlFor={ids.controlId}>
        {label}
        {optional && !hideOptionalMark && <span className={styles.optional}>(optional)</span>}
      </label>
      {children}
      {error && (
        <p id={ids.errorId} className={styles.error}>
          {error}
        </p>
      )}
      {hint && (
        <p id={ids.hintId} className={styles.hint}>
          {hint}
        </p>
      )}
    </div>
  );
}

type TextFieldProps = FieldCommonProps & Omit<InputHTMLAttributes<HTMLInputElement>, 'aria-invalid' | 'aria-describedby'>;

export function TextField({ label, hint, error, optional, hideOptionalMark, id, className, ...input }: TextFieldProps) {
  const ids = useFieldIds(id, hint, error);
  return (
    <FieldShell
      label={label}
      hint={hint}
      error={error}
      optional={optional}
      hideOptionalMark={hideOptionalMark}
      ids={ids}
      className={className}
    >
      <input
        id={ids.controlId}
        className={styles.control}
        aria-invalid={error ? true : undefined}
        aria-describedby={ids.describedBy}
        aria-required={optional ? undefined : true}
        {...input}
      />
    </FieldShell>
  );
}

type SelectFieldProps = FieldCommonProps & Omit<SelectHTMLAttributes<HTMLSelectElement>, 'aria-invalid' | 'aria-describedby'>;

export function SelectField({
  label,
  hint,
  error,
  optional,
  hideOptionalMark,
  id,
  className,
  children,
  ...select
}: SelectFieldProps) {
  const ids = useFieldIds(id, hint, error);
  return (
    <FieldShell
      label={label}
      hint={hint}
      error={error}
      optional={optional}
      hideOptionalMark={hideOptionalMark}
      ids={ids}
      className={className}
    >
      <select
        id={ids.controlId}
        className={cx(styles.control, styles.select)}
        aria-invalid={error ? true : undefined}
        aria-describedby={ids.describedBy}
        aria-required={optional ? undefined : true}
        {...select}
      >
        {children}
      </select>
    </FieldShell>
  );
}

type TextAreaFieldProps = FieldCommonProps &
  Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'aria-invalid' | 'aria-describedby'>;

export function TextAreaField({
  label,
  hint,
  error,
  optional,
  hideOptionalMark,
  id,
  className,
  ...textarea
}: TextAreaFieldProps) {
  const ids = useFieldIds(id, hint, error);
  return (
    <FieldShell
      label={label}
      hint={hint}
      error={error}
      optional={optional}
      hideOptionalMark={hideOptionalMark}
      ids={ids}
      className={className}
    >
      <textarea
        id={ids.controlId}
        className={cx(styles.control, styles.textarea)}
        aria-invalid={error ? true : undefined}
        aria-describedby={ids.describedBy}
        aria-required={optional ? undefined : true}
        {...textarea}
      />
    </FieldShell>
  );
}
