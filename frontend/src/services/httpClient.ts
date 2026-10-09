import axios, { type AxiosAdapter, type AxiosRequestConfig, type AxiosResponse } from 'axios';

import type { FieldError } from '@/types/api';

import { ApiError, GENERIC_ERROR_MESSAGE, type ApiErrorCode } from './apiError';
import { sessionStore } from './sessionStore';

const DEFAULT_BASE_URL = '/api';
const DEFAULT_TIMEOUT_MS = 15_000;

export type QueryParams = Record<string, string | number | boolean | undefined>;

export interface RequestOptions {
  params?: QueryParams;
  /** Aborts the request, e.g. when the component that asked for it unmounts. */
  signal?: AbortSignal;
  /**
   * Public endpoint (register, login): no token is sent and a 401 means "wrong credentials",
   * not "your session expired".
   */
  anonymous?: boolean;
}

export interface HttpClient {
  get<T>(url: string, options?: RequestOptions): Promise<T>;
  post<T>(url: string, body?: unknown, options?: RequestOptions): Promise<T>;
  put<T>(url: string, body?: unknown, options?: RequestOptions): Promise<T>;
  delete(url: string, options?: RequestOptions): Promise<void>;
}

export interface HttpClientConfig {
  baseURL?: string;
  timeoutMs?: number;
  /** Replaces the transport; tests use it to answer requests without a network. */
  adapter?: AxiosAdapter;
}

// ---------- Error mapping ----------

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function parseFieldErrors(value: unknown): FieldError[] | undefined {
  if (!Array.isArray(value)) {
    return undefined;
  }
  const fieldErrors = value.filter(
    (item): item is FieldError => isRecord(item) && typeof item.field === 'string' && typeof item.message === 'string',
  );
  return fieldErrors.length > 0 ? fieldErrors : undefined;
}

/** Used when the response is not the contract's error body (a proxy or gateway answered instead). */
function fallbackForStatus(status: number): { code: ApiErrorCode; message: string } {
  if (status === 401) {
    return { code: 'UNAUTHENTICATED', message: 'Please sign in to continue.' };
  }
  if (status === 403) {
    return { code: 'FORBIDDEN', message: 'You do not have permission to do that.' };
  }
  if (status === 404) {
    return { code: 'NOT_FOUND', message: 'The requested resource was not found.' };
  }
  if (status === 502 || status === 503 || status === 504) {
    return { code: 'SERVICE_UNAVAILABLE', message: 'The service is temporarily unavailable. Please try again shortly.' };
  }
  if (status >= 500) {
    return { code: 'INTERNAL_ERROR', message: 'The server ran into a problem. Please try again shortly.' };
  }
  return { code: 'UNKNOWN', message: GENERIC_ERROR_MESSAGE };
}

function fromResponse(status: number, data: unknown, cause: unknown): ApiError {
  const fallback = fallbackForStatus(status);
  if (!isRecord(data) || typeof data.error !== 'string' || data.error === '') {
    return new ApiError({ status, ...fallback, cause });
  }
  return new ApiError({
    status,
    code: data.error,
    message: typeof data.message === 'string' && data.message !== '' ? data.message : fallback.message,
    fieldErrors: parseFieldErrors(data.fieldErrors),
    cause,
  });
}

/** Converts whatever the transport threw into the one error type the rest of the app handles. */
export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }
  if (axios.isCancel(error)) {
    return new ApiError({ status: 0, code: 'CANCELLED', message: 'The request was cancelled.', cause: error });
  }
  if (!axios.isAxiosError<unknown>(error)) {
    return new ApiError({ status: 0, code: 'UNKNOWN', message: GENERIC_ERROR_MESSAGE, cause: error });
  }
  if (error.response) {
    return fromResponse(error.response.status, error.response.data, error);
  }
  if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
    return new ApiError({
      status: 0,
      code: 'TIMEOUT',
      message: 'The server took too long to respond. Please try again.',
      cause: error,
    });
  }
  return new ApiError({
    status: 0,
    code: 'NETWORK_ERROR',
    message: 'Could not reach the server. Check your connection and try again.',
    cause: error,
  });
}

/**
 * A 2xx whose body is not JSON means something other than our API answered (typically a proxy
 * or Ingress serving index.html for an unrouted path). Fail loudly here rather than letting a
 * component try to `.map` over a string.
 */
function assertJson(response: AxiosResponse<unknown>): void {
  if (typeof response.data !== 'string' || response.data === '') {
    return;
  }
  throw new ApiError({
    status: response.status,
    code: 'INVALID_RESPONSE',
    message: 'The server sent a response the app could not read.',
  });
}

// ---------- Client ----------

export function createHttpClient(config: HttpClientConfig = {}): HttpClient {
  const instance = axios.create({
    baseURL: config.baseURL ?? DEFAULT_BASE_URL,
    timeout: config.timeoutMs ?? DEFAULT_TIMEOUT_MS,
    headers: { Accept: 'application/json' },
    ...(config.adapter ? { adapter: config.adapter } : {}),
  });

  async function request<T>(requestConfig: AxiosRequestConfig, options: RequestOptions = {}): Promise<T> {
    const token = options.anonymous ? null : sessionStore.getAccessToken();
    try {
      const response = await instance.request<T>({
        ...requestConfig,
        params: options.params,
        signal: options.signal,
        headers: token ? { Authorization: `Bearer ${token}` } : undefined,
      });
      assertJson(response);
      return response.data;
    } catch (error) {
      const apiError = toApiError(error);
      // Only the token this request was sent with can be declared dead: a late 401 from a
      // previous session must not sign out a user who has since logged in again.
      if (apiError.status === 401 && token !== null && sessionStore.getAccessToken() === token) {
        sessionStore.end('expired');
      }
      throw apiError;
    }
  }

  return {
    get: (url, options) => request({ method: 'GET', url }, options),
    post: (url, body, options) => request({ method: 'POST', url, data: body }, options),
    put: (url, body, options) => request({ method: 'PUT', url, data: body }, options),
    delete: async (url, options) => {
      await request<unknown>({ method: 'DELETE', url }, options);
    },
  };
}

/** The application's client. API modules in this directory are its only callers. */
export const http: HttpClient = createHttpClient({
  baseURL: import.meta.env.VITE_API_BASE_URL || DEFAULT_BASE_URL,
});
