import { Navigate, Route, Routes } from 'react-router';

import { AppShell } from '@/components/layout/AppShell';
import { ComparePage } from '@/pages/ComparePage';
import { DashboardPage } from '@/pages/DashboardPage';
import { FavouritesPage } from '@/pages/FavouritesPage';
import { HistoryPage } from '@/pages/HistoryPage';
import { JobCreatePage } from '@/pages/JobCreatePage';
import { JobDetailPage } from '@/pages/JobDetailPage';
import { JobEditPage } from '@/pages/JobEditPage';
import { JobsPage } from '@/pages/JobsPage';
import { LoginPage } from '@/pages/LoginPage';
import { NotFoundPage } from '@/pages/NotFoundPage';
import { RegisterPage } from '@/pages/RegisterPage';

import { AdminRoute } from './AdminRoute';
import { GuestRoute } from './GuestRoute';
import { ProtectedRoute } from './ProtectedRoute';
import { paths } from './paths';

/** The route table. Access rules are expressed by nesting, so each is written exactly once. */
export function AppRoutes() {
  return (
    <Routes>
      <Route element={<GuestRoute />}>
        <Route path={paths.login} element={<LoginPage />} />
        <Route path={paths.register} element={<RegisterPage />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route element={<AppShell />}>
          <Route index element={<Navigate to={paths.dashboard} replace />} />
          <Route path={paths.dashboard} element={<DashboardPage />} />
          <Route path={paths.jobs} element={<JobsPage />} />
          <Route element={<AdminRoute />}>
            <Route path={paths.jobNew} element={<JobCreatePage />} />
            <Route path="/jobs/:id/edit" element={<JobEditPage />} />
          </Route>
          <Route path="/jobs/:id" element={<JobDetailPage />} />
          <Route path={paths.compare} element={<ComparePage />} />
          <Route path={paths.favourites} element={<FavouritesPage />} />
          <Route path={paths.history} element={<HistoryPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  );
}
