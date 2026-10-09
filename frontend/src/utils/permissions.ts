import type { User } from '@/types/api';

/**
 * The single place the UI asks "is this an administrator?".
 *
 * This only decides what to show. It is not a security boundary: the token's role claim is
 * checked by the backend on every request, and a forged role here gains nothing but buttons
 * whose requests are answered with 403.
 */
export function isAdmin(user: User | null): boolean {
  return user?.role === 'ADMIN';
}
