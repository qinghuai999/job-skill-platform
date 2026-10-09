import { Navigate, Outlet } from 'react-router';

import { useAuth } from '@/context/AuthContext';

import { paths } from './paths';

/**
 * Keeps non-administrators out of the job form pages by sending them back to the job list.
 *
 * This is a courtesy, not protection: it stops a USER from landing on a form whose submit
 * would only be rejected. The backend answers 403 to any non-admin write regardless.
 */
export function AdminRoute() {
  const { isAdmin } = useAuth();
  return isAdmin ? <Outlet /> : <Navigate to={paths.jobs} replace />;
}
