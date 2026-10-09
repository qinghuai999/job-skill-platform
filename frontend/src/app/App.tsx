import { BrowserRouter } from 'react-router';

import { ErrorBoundary } from '@/components/ErrorBoundary';
import { AuthProvider } from '@/context/AuthProvider';
import { AppRoutes } from '@/routes/AppRoutes';

/** Application root: global providers around the route table. */
export function App() {
  return (
    <ErrorBoundary>
      <BrowserRouter>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </BrowserRouter>
    </ErrorBoundary>
  );
}
