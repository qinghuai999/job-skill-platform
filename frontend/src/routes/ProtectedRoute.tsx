import { Navigate, Outlet, useLocation } from 'react-router';

import { useAuth } from '@/context/AuthContext';

import { redirectState } from './navigationState';
import { paths } from './paths';

/**
 * Everything inside requires a signed-in user. Anyone else is sent to the login page, which
 * brings them back here afterwards unless they signed out on purpose.
 */
export function ProtectedRoute() {
  const { isAuthenticated, sessionEndReason } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    const state = sessionEndReason === 'signed-out' ? undefined : redirectState(location.pathname + location.search);
    return <Navigate to={paths.login} replace state={state} />;
  }
  return <Outlet />;
}
