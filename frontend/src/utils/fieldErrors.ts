import type { FieldError } from '@/types/api';

export interface MappedFieldErrors<Field extends string> {
  /** One message per form field. */
  fields: Partial<Record<Field, string>>;
  /** Messages for fields the form does not have; shown at form level so nothing is swallowed. */
  unmatched: string[];
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/**
 * Maps the server's `fieldErrors` onto a form's fields. Paths into collections or nested
 * objects (`skillIds[2]`, `salary.min`) are attributed to their root property.
 */
export function mapFieldErrors<Field extends string>(
  fieldErrors: readonly FieldError[] | undefined,
  knownFields: readonly Field[],
): MappedFieldErrors<Field> {
  const fields: Partial<Record<Field, string>> = {};
  const unmatched: string[] = [];

  for (const { field, message } of fieldErrors ?? []) {
    const root = field.split(/[.[]/)[0] ?? field;
    const known = knownFields.find((candidate) => candidate === root);
    const text = capitalize(message.trim());
    if (known === undefined) {
      unmatched.push(root ? `${root}: ${message}` : text);
      continue;
    }
    const existing = fields[known];
    fields[known] = existing === undefined ? text : `${existing}; ${message}`;
  }

  return { fields, unmatched };
}
