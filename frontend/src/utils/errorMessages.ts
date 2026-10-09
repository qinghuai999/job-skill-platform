import type { ApiError } from '@/services/apiError';

/**
 * Wording for errors where we can say something more useful than the server's message.
 * Anything not listed falls back to the server's own text, which the backend guarantees is
 * safe to show.
 */
const FRIENDLY_MESSAGES: Record<string, string> = {
  UNAUTHENTICATED: 'Your session has expired. Please sign in again.',
  FORBIDDEN: 'You do not have permission to do that.',
  INTERNAL_ERROR: 'The server ran into a problem. Please try again shortly.',
  JOB_SERVICE_UNAVAILABLE:
    'Job details are temporarily unavailable, so this list cannot be shown right now. Nothing has been lost. Please try again in a moment.',
};

export function describeError(error: ApiError): string {
  return FRIENDLY_MESSAGES[error.code] ?? error.message;
}
