import { act, renderHook, waitFor } from '@testing-library/react';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import * as authApi from '@/services/authApi';
import { SESSION_STORAGE_KEY, sessionStore, type Session } from '@/services/sessionStore';
import { ADMIN, USER, apiError, pending } from '@/test/fixtures';

import { useAuth } from './AuthContext';
import { AuthProvider } from './AuthProvider';

vi.mock('@/services/authApi');

const wrapper = ({ children }: { children: ReactNode }) => <AuthProvider>{children}</AuthProvider>;

/** Puts a session in localStorage and loads it, as a page reload would. */
function storeSession(session: Session): void {
  localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  sessionStore.restore();
}

beforeEach(() => {
  // The profile refresh that follows a restore stays in flight unless a test says otherwise.
  vi.mocked(authApi.getCurrentUser).mockReturnValue(pending());
});

afterEach(() => {
  vi.useRealTimers();
});

describe('AuthProvider', () => {
  it('starts signed out when nothing is stored', () => {
    const { result } = renderHook(() => useAuth(), { wrapper });

    expect(result.current.user).toBeNull();
    expect(result.current.isAuthenticated).toBe(false);
    expect(result.current.isAdmin).toBe(false);
    expect(result.current.sessionEndReason).toBeNull();
    expect(authApi.getCurrentUser).not.toHaveBeenCalled();
  });

  it('restores a stored session on load', () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });

    const { result } = renderHook(() => useAuth(), { wrapper });

    expect(result.current.user).toEqual(USER);
    expect(result.current.isAuthenticated).toBe(true);
    expect(result.current.isAdmin).toBe(false);
  });

  it('discards a stored session that has already expired', () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() - 1 });

    const { result } = renderHook(() => useAuth(), { wrapper });

    expect(result.current.isAuthenticated).toBe(false);
    expect(result.current.sessionEndReason).toBe('expired');
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('signs the user out at the moment the token expires', () => {
    vi.useFakeTimers();
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });
    const { result } = renderHook(() => useAuth(), { wrapper });
    expect(result.current.isAuthenticated).toBe(true);

    act(() => {
      vi.advanceTimersByTime(59_000);
    });
    expect(result.current.isAuthenticated).toBe(true);

    act(() => {
      vi.advanceTimersByTime(1_000);
    });
    expect(result.current.isAuthenticated).toBe(false);
    expect(result.current.sessionEndReason).toBe('expired');
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('logs in: keeps the token, user and expiry and exposes the user', async () => {
    vi.mocked(authApi.login).mockResolvedValue({ accessToken: 'new-token', expiresIn: 3600, user: ADMIN });
    const { result } = renderHook(() => useAuth(), { wrapper });
    const before = Date.now();

    await act(async () => {
      await result.current.login({ email: ADMIN.email, password: 'Password123' });
    });

    expect(authApi.login).toHaveBeenCalledWith({ email: ADMIN.email, password: 'Password123' });
    expect(result.current.user).toEqual(ADMIN);
    expect(result.current.isAdmin).toBe(true);

    const stored = JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY) ?? 'null') as Session;
    expect(stored.accessToken).toBe('new-token');
    expect(stored.user).toEqual(ADMIN);
    expect(stored.expiresAt).toBeGreaterThanOrEqual(before + 3_600_000);
  });

  it('leaves the user signed out when login is rejected', async () => {
    vi.mocked(authApi.login).mockRejectedValue(apiError(401, 'INVALID_CREDENTIALS'));
    const { result } = renderHook(() => useAuth(), { wrapper });

    await act(async () => {
      await expect(result.current.login({ email: USER.email, password: 'wrong' })).rejects.toMatchObject({
        code: 'INVALID_CREDENTIALS',
      });
    });

    expect(result.current.isAuthenticated).toBe(false);
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('logs out by discarding the session', () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });
    const { result } = renderHook(() => useAuth(), { wrapper });

    act(() => {
      result.current.logout();
    });

    expect(result.current.user).toBeNull();
    expect(result.current.isAuthenticated).toBe(false);
    expect(result.current.sessionEndReason).toBe('signed-out');
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('reacts when the HTTP client ends the session after a 401', () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });
    const { result } = renderHook(() => useAuth(), { wrapper });

    act(() => {
      sessionStore.end('expired');
    });

    expect(result.current.isAuthenticated).toBe(false);
    expect(result.current.sessionEndReason).toBe('expired');
  });

  it('refreshes the cached profile of a restored session', async () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });
    const promoted = { ...USER, displayName: 'Kiki K', role: 'ADMIN' as const };
    vi.mocked(authApi.getCurrentUser).mockResolvedValue(promoted);

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.user).toEqual(promoted);
    });
    expect(result.current.isAdmin).toBe(true);
    expect(sessionStore.getAccessToken()).toBe('abc');
  });

  it('keeps the cached profile when the refresh fails for a reason other than a missing account', async () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });
    vi.mocked(authApi.getCurrentUser).mockRejectedValue(apiError(0, 'NETWORK_ERROR'));

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(authApi.getCurrentUser).toHaveBeenCalled();
    });
    expect(result.current.user).toEqual(USER);
  });

  it('signs out when the account behind a restored session no longer exists', async () => {
    storeSession({ accessToken: 'abc', user: USER, expiresAt: Date.now() + 60_000 });
    vi.mocked(authApi.getCurrentUser).mockRejectedValue(apiError(404, 'USER_NOT_FOUND'));

    const { result } = renderHook(() => useAuth(), { wrapper });

    await waitFor(() => {
      expect(result.current.isAuthenticated).toBe(false);
    });
  });
});
