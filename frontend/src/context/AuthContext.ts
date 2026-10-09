import { createContext, useContext } from 'react';

import type { SessionEndReason } from '@/services/sessionStore';
import type { LoginRequest, User } from '@/types/api';

export interface AuthContextValue {
  /** The signed-in user, or `null`. */
  user: User | null;
  isAuthenticated: boolean;
  /** Cosmetic only; see utils/permissions. */
  isAdmin: boolean;
  /** Why the previous session ended, so the login page can explain an unexpected sign-out. */
  sessionEndReason: SessionEndReason | null;
  login: (credentials: LoginRequest) => Promise<User>;
  logout: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (value === null) {
    throw new Error('useAuth must be used inside <AuthProvider>');
  }
  return value;
}
