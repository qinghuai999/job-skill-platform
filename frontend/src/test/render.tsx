import { render, type RenderResult } from '@testing-library/react';
import type { ReactElement } from 'react';
import { MemoryRouter, useLocation } from 'react-router';

import { AuthProvider } from '@/context/AuthProvider';

/** Shows the current URL so a test can assert where navigation ended up. */
export function LocationDisplay() {
  const location = useLocation();
  return <output data-testid="location">{location.pathname + location.search}</output>;
}

/**
 * Renders inside the same providers as the real app (router and auth), starting at `route`.
 * Sign a user in first with `signIn()` from fixtures; the file must mock `@/services/authApi`.
 */
export function renderWithProviders(ui: ReactElement, route = '/'): RenderResult {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        {ui}
        <LocationDisplay />
      </AuthProvider>
    </MemoryRouter>,
  );
}
