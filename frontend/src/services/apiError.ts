import type { FieldError } from '@/types/api';

/** `error` values the backend documents in docs/API_CONTRACT.md. */
export type ServerErrorCode =
  | 'VALIDATION_ERROR'
  | 'UNAUTHENTICATED'
  | 'INVALID_CREDENTIALS'
  | 'FORBIDDEN'
  | 'USER_NOT_FOUND'
  | 'JOB_NOT_FOUND'
  | 'ROLE_NOT_FOUND'
  | 'NOT_FOUND'
  | 'EMAIL_ALREADY_REGISTERED'
  | 'FAVOURITE_ALREADY_EXISTS'
  | 'INTERNAL_ERROR'
  | 'JOB_SERVICE_UNAVAILABLE';

/** Codes the frontend assigns when no usable error body came back. */
export type ClientErrorCode =
  | 'NETWORK_ERROR'
  | 'TIMEOUT'
  | 'CANCELLED'
  | 'SERVICE_UNAVAILABLE'
  | 'INVALID_RESPONSE'
  | 'UNKNOWN';

/** Known codes autocomplete; an unrecognised server code is still carried through as a string. */
export type ApiErrorCode = ServerErrorCode | ClientErrorCode | (string & {});

interface ApiErrorInit {
  status: number;
  code: ApiErrorCode;
  message: string;
  fieldErrors?: FieldError[];
  cause?: unknown;
}

/**
 * The single error type the service layer throws. Everything above it (hooks, components) can
 * rely on `status` and `code` without knowing how the request was made.
 */
export class ApiError extends Error {
  /** HTTP status, or `0` when no response was received. */
  readonly status: number;
  readonly code: ApiErrorCode;
  /** Present only on request-validation failures. */
  readonly fieldErrors?: FieldError[];

  constructor({ status, code, message, fieldErrors, cause }: ApiErrorInit) {
    super(message, { cause });
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    if (fieldErrors && fieldErrors.length > 0) {
      this.fieldErrors = fieldErrors;
    }
  }
}

export const GENERIC_ERROR_MESSAGE = 'Something went wrong. Please try again.';

/** Wraps anything thrown (including programming errors) so callers only ever handle `ApiError`. */
export function asApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }
  return new ApiError({ status: 0, code: 'UNKNOWN', message: GENERIC_ERROR_MESSAGE, cause: error });
}
