import { Navigate, Outlet, useLocation } from 'react-router';

import { useAuth } from '@/context/AuthContext';

import { readRedirect } from './navigationState';
import { paths } from './paths';

/**
 * Login and register are for signed-out visitors. As soon as a session exists (the user just
 * signed in here, or in another tab) this sends them on: back to the page that asked them to
 * sign in, or to the dashboard.
 */
export function GuestRoute() {
  const { isAuthenticated } = useAuth();
  const location = useLocation();

  if (isAuthenticated) {
    return <Navigate to={readRedirect(location.state) ?? paths.dashboard} replace />;
  }
  return <Outlet />;
}
