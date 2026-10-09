import { useEffect } from 'react';

import * as interactionApi from '@/services/interactionApi';

/**
 * Tells the interaction service that the user viewed a job (spec 7 and 10).
 *
 * Fire-and-forget on purpose: browsing history is a convenience, so the request is not awaited
 * and a failure is swallowed. The job page must look and behave the same whether or not this
 * call succeeds. Pass `null` until the job is known to exist, so views of missing jobs are
 * never recorded.
 */
export function useRecordView(jobId: number | null): void {
  useEffect(() => {
    if (jobId === null) {
      return;
    }
    interactionApi.recordView(jobId).catch(() => {
      // Intentionally ignored; see above.
    });
  }, [jobId]);
}
