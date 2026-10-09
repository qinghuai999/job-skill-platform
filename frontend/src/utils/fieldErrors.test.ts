import { describe, expect, it } from 'vitest';

import { mapFieldErrors } from './fieldErrors';

const FIELDS = ['title', 'skillIds'] as const;

describe('mapFieldErrors', () => {
  it('puts each message on its field', () => {
    const { fields, unmatched } = mapFieldErrors([{ field: 'title', message: 'must not be blank' }], FIELDS);
    expect(fields).toEqual({ title: 'Must not be blank' });
    expect(unmatched).toEqual([]);
  });

  it('attributes a path into a collection to its root field', () => {
    const { fields } = mapFieldErrors([{ field: 'skillIds[2]', message: 'must not be null' }], FIELDS);
    expect(fields.skillIds).toBe('Must not be null');
  });

  it('joins several messages for one field', () => {
    const { fields } = mapFieldErrors(
      [
        { field: 'title', message: 'must not be blank' },
        { field: 'title', message: 'size must be between 1 and 200' },
      ],
      FIELDS,
    );
    expect(fields.title).toBe('Must not be blank; size must be between 1 and 200');
  });

  it('keeps errors for fields the form does not have', () => {
    const { fields, unmatched } = mapFieldErrors([{ field: 'companyId', message: 'is unknown' }], FIELDS);
    expect(fields).toEqual({});
    expect(unmatched).toEqual(['companyId: is unknown']);
  });

  it('copes with no field errors at all', () => {
    expect(mapFieldErrors(undefined, FIELDS)).toEqual({ fields: {}, unmatched: [] });
  });
});
