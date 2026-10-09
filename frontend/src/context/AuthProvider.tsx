import { useCallback, useEffect, useMemo, useState, useSyncExternalStore, type ReactNode } from 'react';

import { asApiError } from '@/services/apiError';
import * as authApi from '@/services/authApi';
import { sessionStore } from '@/services/sessionStore';
import type { LoginRequest } from '@/types/api';
import { isAdmin } from '@/utils/permissions';

import { AuthContext, type AuthContextValue } from './AuthContext';

/**
 * Exposes the session to React. The session itself lives in `sessionStore` (so the HTTP client
 * can reach it too); this component subscribes to it and adds the two time-based behaviours.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const { session, endReason } = useSyncExternalStore(sessionStore.subscribe, sessionStore.getSnapshot);
  const user = session?.user ?? null;
  const expiresAt = session?.expiresAt ?? null;

  // The token a page load started with, if any. A fresh login already returns the user, so only
  // a restored session needs its cached profile checked.
  const [restoredToken] = useState(() => sessionStore.getAccessToken());

  // Sign out when the token expires instead of waiting for the next request to fail.
  useEffect(() => {
    if (expiresAt === null) {
      return;
    }
    const timer = window.setTimeout(
      () => {
        sessionStore.end('expired');
      },
      Math.max(0, expiresAt - Date.now()),
    );
    return () => {
      window.clearTimeout(timer);
    };
  }, [expiresAt]);

  // Refresh the profile kept in localStorage: the name or role may have changed, or the account
  // may be gone. A 401 is handled by the HTTP client; any other failure keeps the cached copy.
  useEffect(() => {
    if (restoredToken === null) {
      return;
    }
    const controller = new AbortController();
    const stillSameSession = () => !controller.signal.aborted && sessionStore.getAccessToken() === restoredToken;

    authApi.getCurrentUser(controller.signal).then(
      (freshUser) => {
        if (stillSameSession()) {
          sessionStore.updateUser(freshUser);
        }
      },
      (error: unknown) => {
        if (asApiError(error).code === 'USER_NOT_FOUND' && stillSameSession()) {
          sessionStore.end('expired');
        }
      },
    );
    return () => {
      controller.abort();
    };
  }, [restoredToken]);

  const login = useCallback(async (credentials: LoginRequest) => {
    const response = await authApi.login(credentials);
    return sessionStore.start(response).user;
  }, []);

  const logout = useCallback(() => {
    sessionStore.end('signed-out');
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: user !== null,
      isAdmin: isAdmin(user),
      sessionEndReason: endReason,
      login,
      logout,
    }),
    [user, endReason, login, logout],
  );

  return <AuthContext value={value}>{children}</AuthContext>;
}
