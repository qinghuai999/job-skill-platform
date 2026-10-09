import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { describe, expect, it } from 'vitest';

import { ADMIN, USER, signIn } from '@/test/fixtures';

import { ApiError } from './apiError';
import { createHttpClient } from './httpClient';
import { SESSION_STORAGE_KEY, sessionStore } from './sessionStore';

/**
 * The client is exercised for real; only the transport is replaced, by an axios adapter that
 * answers from memory. No network, no mocked modules.
 */

const JSON_HEADERS = { 'content-type': 'application/json' };

interface Recorded {
  requests: InternalAxiosRequestConfig[];
}

/** An adapter that answers every request with `status` and `data`, recording what it was sent. */
function respondWith(status: number, data: unknown, headers: Record<string, string> = JSON_HEADERS): AxiosAdapter & Recorded {
  const requests: InternalAxiosRequestConfig[] = [];
  const adapter: AxiosAdapter = (config) => {
    requests.push(config);
    const response = { data, status, statusText: '', headers, config };
    if (status >= 200 && status < 300) {
      return Promise.resolve(response);
    }
    return Promise.reject(new AxiosError(`Request failed with status code ${status}`, AxiosError.ERR_BAD_RESPONSE, config, null, response));
  };
  return Object.assign(adapter, { requests });
}

/** An adapter that fails before any response arrives, as the browser does when offline. */
function failWith(code: string): AxiosAdapter {
  return (config) => Promise.reject(new AxiosError('transport failure', code, config));
}

async function captureError(action: Promise<unknown>): Promise<ApiError> {
  try {
    await action;
  } catch (error) {
    expect(error).toBeInstanceOf(ApiError);
    return error as ApiError;
  }
  throw new Error('Expected the request to fail');
}

describe('httpClient: successful responses', () => {
  it('resolves with the response body', async () => {
    const http = createHttpClient({ adapter: respondWith(200, [{ id: 1 }]) });
    await expect(http.get('/roles')).resolves.toEqual([{ id: 1 }]);
  });

  it('sends the method, body and query parameters it was given', async () => {
    const adapter = respondWith(201, { id: 5 });
    const http = createHttpClient({ adapter });

    await http.post('/jobs', { title: 'Backend Developer' });
    await http.get('/jobs', { params: { keyword: 'java', page: 2, skill: undefined } });

    expect(adapter.requests[0]?.method).toBe('post');
    expect(JSON.parse(adapter.requests[0]?.data as string)).toEqual({ title: 'Backend Developer' });
    expect(adapter.requests[1]?.params).toEqual({ keyword: 'java', page: 2, skill: undefined });
  });

  it('resolves a 204 delete with nothing', async () => {
    const http = createHttpClient({ adapter: respondWith(204, '') });
    await expect(http.delete('/interactions/favourites/12')).resolves.toBeUndefined();
  });

  it('rejects a 2xx that is not JSON instead of handing a string to the caller', async () => {
    const http = createHttpClient({ adapter: respondWith(200, '<!doctype html><html></html>', { 'content-type': 'text/html' }) });
    const error = await captureError(http.get('/roles'));
    expect(error.code).toBe('INVALID_RESPONSE');
  });
});

describe('httpClient: error mapping', () => {
  it('maps the contract error body to an ApiError', async () => {
    const http = createHttpClient({
      adapter: respondWith(404, {
        timestamp: '2026-10-09T10:30:00Z',
        status: 404,
        error: 'JOB_NOT_FOUND',
        message: 'Job posting 123 does not exist',
        path: '/api/jobs/123',
      }),
    });

    const error = await captureError(http.get('/jobs/123'));

    expect(error.status).toBe(404);
    expect(error.code).toBe('JOB_NOT_FOUND');
    expect(error.message).toBe('Job posting 123 does not exist');
    expect(error.fieldErrors).toBeUndefined();
  });

  it('carries fieldErrors from a validation failure', async () => {
    const fieldErrors = [
      { field: 'title', message: 'must not be blank' },
      { field: 'salaryMax', message: 'must be at least salaryMin' },
    ];
    const http = createHttpClient({
      adapter: respondWith(400, { status: 400, error: 'VALIDATION_ERROR', message: 'Request is invalid', fieldErrors }),
    });

    const error = await captureError(http.post('/jobs', {}));

    expect(error.status).toBe(400);
    expect(error.code).toBe('VALIDATION_ERROR');
    expect(error.fieldErrors).toEqual(fieldErrors);
  });

  it('keeps the 503 code that interaction-service sends when job-service is down', async () => {
    const http = createHttpClient({
      adapter: respondWith(503, { status: 503, error: 'JOB_SERVICE_UNAVAILABLE', message: 'job-service is unavailable' }),
    });
    const error = await captureError(http.get('/interactions/favourites'));
    expect(error.status).toBe(503);
    expect(error.code).toBe('JOB_SERVICE_UNAVAILABLE');
  });

  it('falls back on the status when the body is not the contract shape', async () => {
    const proxyError = await captureError(createHttpClient({ adapter: respondWith(500, 'proxy error', {}) }).get('/jobs'));
    expect(proxyError.status).toBe(500);
    expect(proxyError.code).toBe('INTERNAL_ERROR');
    expect(proxyError.message).not.toBe('');

    const gatewayError = await captureError(createHttpClient({ adapter: respondWith(503, '', {}) }).get('/jobs'));
    expect(gatewayError.code).toBe('SERVICE_UNAVAILABLE');

    const forbidden = await captureError(createHttpClient({ adapter: respondWith(403, null) }).post('/jobs', {}));
    expect(forbidden.code).toBe('FORBIDDEN');
  });

  it('reports a request that never got a response as a network error', async () => {
    const error = await captureError(createHttpClient({ adapter: failWith(AxiosError.ERR_NETWORK) }).get('/jobs'));
    expect(error.status).toBe(0);
    expect(error.code).toBe('NETWORK_ERROR');
  });

  it('reports a timeout', async () => {
    const error = await captureError(createHttpClient({ adapter: failWith(AxiosError.ECONNABORTED) }).get('/jobs'));
    expect(error.status).toBe(0);
    expect(error.code).toBe('TIMEOUT');
  });

  it('reports an aborted request as cancelled', async () => {
    const controller = new AbortController();
    controller.abort();
    const http = createHttpClient({ adapter: respondWith(200, []) });
    const error = await captureError(http.get('/jobs', { signal: controller.signal }));
    expect(error.code).toBe('CANCELLED');
  });
});

describe('httpClient: authentication', () => {
  it('sends the bearer token of the current session', async () => {
    signIn(USER);
    const adapter = respondWith(200, []);
    await createHttpClient({ adapter }).get('/jobs');
    expect(adapter.requests[0]?.headers.get('Authorization')).toBe(`Bearer ${sessionStore.getAccessToken()}`);
  });

  it('sends no token when signed out or when the request is anonymous', async () => {
    const adapter = respondWith(200, {});
    const http = createHttpClient({ adapter });

    await http.get('/jobs');
    signIn(USER);
    await http.post('/auth/login', {}, { anonymous: true });

    expect(adapter.requests[0]?.headers.has('Authorization')).toBe(false);
    expect(adapter.requests[1]?.headers.has('Authorization')).toBe(false);
  });

  it('ends the session when an authenticated call is answered with 401', async () => {
    signIn(USER);
    const http = createHttpClient({
      adapter: respondWith(401, { status: 401, error: 'UNAUTHENTICATED', message: 'Token expired' }),
    });

    const error = await captureError(http.get('/jobs'));

    expect(error.status).toBe(401);
    expect(error.code).toBe('UNAUTHENTICATED');
    expect(sessionStore.getSnapshot()).toEqual({ session: null, endReason: 'expired' });
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('treats a 401 from login as wrong credentials, not as an expired session', async () => {
    const http = createHttpClient({
      adapter: respondWith(401, { status: 401, error: 'INVALID_CREDENTIALS', message: 'Invalid email or password' }),
    });

    const error = await captureError(http.post('/auth/login', { email: 'a@b.c', password: 'x' }, { anonymous: true }));

    expect(error.code).toBe('INVALID_CREDENTIALS');
    expect(sessionStore.getSnapshot()).toEqual({ session: null, endReason: null });
  });

  it('leaves an existing session alone when an anonymous call gets a 401', async () => {
    signIn(USER);
    const http = createHttpClient({ adapter: respondWith(401, { error: 'INVALID_CREDENTIALS', message: 'no' }) });

    await captureError(http.post('/auth/login', {}, { anonymous: true }));

    expect(sessionStore.getSnapshot().session?.user).toEqual(USER);
  });

  it('does not let a late 401 from an old token sign out a newer session', async () => {
    signIn(USER);
    let rejectOldRequest: (() => void) | undefined;
    const adapter: AxiosAdapter = (config) =>
      new Promise((_resolve, reject) => {
        rejectOldRequest = () => {
          const response = { data: { error: 'UNAUTHENTICATED', message: 'expired' }, status: 401, statusText: '', headers: JSON_HEADERS, config };
          reject(new AxiosError('401', AxiosError.ERR_BAD_REQUEST, config, null, response));
        };
      });
    const request = captureError(createHttpClient({ adapter }).get('/jobs'));

    // The user signs in again (as someone else) before the old request is answered.
    await Promise.resolve();
    signIn(ADMIN);
    rejectOldRequest?.();
    await request;

    expect(sessionStore.getSnapshot().session?.user).toEqual(ADMIN);
  });
});
