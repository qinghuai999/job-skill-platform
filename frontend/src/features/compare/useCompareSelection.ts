import { useCallback } from 'react';
import { useSearchParams } from 'react-router';

import { parseIdParam } from '@/routes/paths';

export type CompareSlot = 'a' | 'b';

interface CompareSelection {
  firstId: number | null;
  secondId: number | null;
  /** Sets or clears (`null`) one side of the comparison. */
  select: (slot: CompareSlot, roleId: number | null) => void;
  swap: () => void;
}

/**
 * The two roles being compared, kept in the query string as `?a=<roleId>&b=<roleId>` so a
 * comparison can be shared and the back button undoes a change of role.
 */
export function useCompareSelection(): CompareSelection {
  const [searchParams, setSearchParams] = useSearchParams();
  const firstId = parseIdParam(searchParams.get('a') ?? undefined);
  const secondId = parseIdParam(searchParams.get('b') ?? undefined);

  const write = useCallback(
    (first: number | null, second: number | null) => {
      const next = new URLSearchParams();
      if (first !== null) {
        next.set('a', String(first));
      }
      if (second !== null) {
        next.set('b', String(second));
      }
      setSearchParams(next);
    },
    [setSearchParams],
  );

  const select = useCallback(
    (slot: CompareSlot, roleId: number | null) => {
      if (slot === 'a') {
        write(roleId, secondId);
      } else {
        write(firstId, roleId);
      }
    },
    [write, firstId, secondId],
  );

  const swap = useCallback(() => {
    write(secondId, firstId);
  }, [write, firstId, secondId]);

  return { firstId, secondId, select, swap };
}
