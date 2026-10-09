import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthProvider } from '@/context/AuthProvider';
import * as authApi from '@/services/authApi';
import { sessionStore } from '@/services/sessionStore';
import { ADMIN, USER, pending, signIn } from '@/test/fixtures';
import { LocationDisplay } from '@/test/render';

import { AppRoutes } from './AppRoutes';

/**
 * The real route table and guards, with the data-driven pages replaced by markers so the tests
 * are about access rules only. Login and register are left real (they load nothing).
 */
vi.mock('@/services/authApi');
vi.mock('@/pages/DashboardPage', () => ({ DashboardPage: () => <p>Dashboard page</p> }));
vi.mock('@/pages/JobsPage', () => ({ JobsPage: () => <p>Jobs page</p> }));
vi.mock('@/pages/JobDetailPage', () => ({ JobDetailPage: () => <p>Job detail page</p> }));
vi.mock('@/pages/JobCreatePage', () => ({ JobCreatePage: () => <p>Job create page</p> }));
vi.mock('@/pages/JobEditPage', () => ({ JobEditPage: () => <p>Job edit page</p> }));
vi.mock('@/pages/ComparePage', () => ({ ComparePage: () => <p>Compare page</p> }));
vi.mock('@/pages/FavouritesPage', () => ({ FavouritesPage: () => <p>Favourites page</p> }));
vi.mock('@/pages/HistoryPage', () => ({ HistoryPage: () => <p>History page</p> }));

function renderAt(route: string) {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <AppRoutes />
        <LocationDisplay />
      </AuthProvider>
    </MemoryRouter>,
  );
}

const currentLocation = () => screen.getByTestId('location').textContent;

beforeEach(() => {
  vi.mocked(authApi.getCurrentUser).mockReturnValue(pending());
});

describe('anonymous visitors', () => {
  it.each(['/', '/dashboard', '/jobs', '/jobs/12', '/jobs/new', '/jobs/12/edit', '/compare', '/favourites', '/history', '/no-such-page'])(
    'are sent from %s to /login',
    (route) => {
      renderAt(route);

      expect(currentLocation()).toBe('/login');
      expect(screen.getByRole('heading', { name: 'Sign in' })).toBeInTheDocument();
    },
  );

  it('can open the register page', () => {
    renderAt('/register');

    expect(currentLocation()).toBe('/register');
    expect(screen.getByRole('heading', { name: 'Create your account' })).toBeInTheDocument();
  });

  it('return to the page they asked for after signing in', async () => {
    vi.mocked(authApi.login).mockResolvedValue({ accessToken: 'abc', expiresIn: 3600, user: USER });
    const user = userEvent.setup();
    renderAt('/favourites?from=email');
    expect(currentLocation()).toBe('/login');

    await user.type(screen.getByLabelText('Email'), USER.email);
    await user.type(screen.getByLabelText('Password'), 'Password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Favourites page')).toBeInTheDocument();
    expect(currentLocation()).toBe('/favourites?from=email');
  });
});

describe('a signed-in USER', () => {
  beforeEach(() => {
    signIn(USER);
  });

  it('is redirected from / to the dashboard', () => {
    renderAt('/');

    expect(currentLocation()).toBe('/dashboard');
    expect(screen.getByText('Dashboard page')).toBeInTheDocument();
  });

  it.each([
    ['/jobs', 'Jobs page'],
    ['/jobs/12', 'Job detail page'],
    ['/compare', 'Compare page'],
    ['/favourites', 'Favourites page'],
    ['/history', 'History page'],
  ])('can open %s', (route, marker) => {
    renderAt(route);

    expect(currentLocation()).toBe(route);
    expect(screen.getByText(marker)).toBeInTheDocument();
  });

  it.each(['/jobs/new', '/jobs/12/edit'])('is turned away from the admin route %s', (route) => {
    renderAt(route);

    expect(currentLocation()).toBe('/jobs');
    expect(screen.getByText('Jobs page')).toBeInTheDocument();
    expect(screen.queryByText('Job create page')).not.toBeInTheDocument();
    expect(screen.queryByText('Job edit page')).not.toBeInTheDocument();
  });

  it('sees the app shell with their name and role, and a 404 page for unknown URLs', () => {
    renderAt('/no-such-page');

    expect(screen.getByRole('navigation', { name: 'Main' })).toBeInTheDocument();
    expect(screen.getByText(USER.displayName)).toBeInTheDocument();
    expect(screen.getByText('User')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
  });

  it.each(['/login', '/register'])('is sent on from %s to the dashboard', (route) => {
    renderAt(route);

    expect(currentLocation()).toBe('/dashboard');
  });

  it('is taken to the login page on logout, and does not come back to the old page by default', async () => {
    const user = userEvent.setup();
    renderAt('/history');

    await user.click(screen.getByRole('button', { name: 'Log out' }));

    expect(currentLocation()).toBe('/login');
    expect(sessionStore.getSnapshot().session).toBeNull();
    expect(screen.queryByText(/session has expired/i)).not.toBeInTheDocument();
  });

  it('is taken to the login page, with an explanation, when the session is rejected (401)', () => {
    renderAt('/jobs');

    // What the HTTP client does when any authenticated call is answered with 401.
    act(() => {
      sessionStore.end('expired');
    });

    expect(currentLocation()).toBe('/login');
    expect(screen.getByText(/session has expired/i)).toBeInTheDocument();
  });
});

describe('a signed-in ADMIN', () => {
  beforeEach(() => {
    signIn(ADMIN);
  });

  it.each([
    ['/jobs/new', 'Job create page'],
    ['/jobs/12/edit', 'Job edit page'],
  ])('can open the admin route %s', (route, marker) => {
    renderAt(route);

    expect(currentLocation()).toBe(route);
    expect(screen.getByText(marker)).toBeInTheDocument();
  });

  it('is shown as an administrator in the app shell', () => {
    renderAt('/jobs');

    expect(screen.getByText(ADMIN.displayName)).toBeInTheDocument();
    expect(screen.getByText('Admin')).toBeInTheDocument();
  });
});
