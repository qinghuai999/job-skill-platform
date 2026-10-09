import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { LoginPage } from '@/pages/LoginPage';
import { RegisterPage } from '@/pages/RegisterPage';
import { GuestRoute } from '@/routes/GuestRoute';
import * as authApi from '@/services/authApi';
import { sessionStore } from '@/services/sessionStore';
import { USER, apiError, pending } from '@/test/fixtures';
import { renderWithProviders } from '@/test/render';

vi.mock('@/services/authApi');

/** The two auth pages behind their real guard, plus a marker for where a signed-in user lands. */
function renderAuthPages(route: string) {
  const user = userEvent.setup();
  renderWithProviders(
    <Routes>
      <Route element={<GuestRoute />}>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
      </Route>
      <Route path="/dashboard" element={<p>Dashboard page</p>} />
    </Routes>,
    route,
  );
  return user;
}

const currentLocation = () => screen.getByTestId('location').textContent;

beforeEach(() => {
  vi.mocked(authApi.getCurrentUser).mockReturnValue(pending());
});

describe('login', () => {
  it('validates on the client before calling the server', async () => {
    const user = renderAuthPages('/login');

    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(authApi.login).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Email')).toHaveAccessibleDescription('Enter your email address.');
    expect(screen.getByLabelText('Password')).toHaveAccessibleDescription('Enter your password.');
    expect(screen.getByLabelText('Email')).toHaveFocus();
  });

  it('signs in and goes to the dashboard', async () => {
    vi.mocked(authApi.login).mockResolvedValue({ accessToken: 'abc', expiresIn: 3600, user: USER });
    const user = renderAuthPages('/login');

    await user.type(screen.getByLabelText('Email'), '  kiki@example.com ');
    await user.type(screen.getByLabelText('Password'), 'Password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Dashboard page')).toBeInTheDocument();
    expect(authApi.login).toHaveBeenCalledWith({ email: 'kiki@example.com', password: 'Password123' });
    expect(sessionStore.getAccessToken()).toBe('abc');
  });

  it('says clearly when the credentials are wrong', async () => {
    vi.mocked(authApi.login).mockRejectedValue(apiError(401, 'INVALID_CREDENTIALS', 'Invalid email or password'));
    const user = renderAuthPages('/login');

    await user.type(screen.getByLabelText('Email'), 'kiki@example.com');
    await user.type(screen.getByLabelText('Password'), 'wrong-password');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Incorrect email or password');
    expect(currentLocation()).toBe('/login');
    expect(screen.getByRole('button', { name: 'Sign in' })).toBeEnabled();
    expect(screen.getByLabelText('Password')).toHaveValue('wrong-password');
  });

  it('shows server fieldErrors next to the fields', async () => {
    vi.mocked(authApi.login).mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', 'Request is invalid', [{ field: 'email', message: 'must be a well-formed email address' }]),
    );
    const user = renderAuthPages('/login');

    await user.type(screen.getByLabelText('Email'), 'not-an-email');
    await user.type(screen.getByLabelText('Password'), 'Password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    await waitFor(() => {
      expect(screen.getByLabelText('Email')).toHaveAccessibleDescription('Must be a well-formed email address');
    });
  });

  it('shows a readable message when the server cannot be reached', async () => {
    vi.mocked(authApi.login).mockRejectedValue(apiError(0, 'NETWORK_ERROR', 'Could not reach the server. Check your connection and try again.'));
    const user = renderAuthPages('/login');

    await user.type(screen.getByLabelText('Email'), 'kiki@example.com');
    await user.type(screen.getByLabelText('Password'), 'Password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Could not reach the server');
  });
});

describe('register', () => {
  async function fillIn(user: ReturnType<typeof userEvent.setup>, password = 'Password123') {
    await user.type(screen.getByLabelText('Display name'), 'Kiki');
    await user.type(screen.getByLabelText('Email'), 'kiki@example.com');
    await user.type(screen.getByLabelText('Password'), password);
    await user.click(screen.getByRole('button', { name: 'Create account' }));
  }

  it('enforces the contract rules on the client', async () => {
    const user = renderAuthPages('/register');

    await user.type(screen.getByLabelText('Email'), 'no-at-sign');
    await user.type(screen.getByLabelText('Password'), 'short');
    await user.click(screen.getByRole('button', { name: 'Create account' }));

    expect(authApi.register).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Display name')).toHaveAccessibleDescription('Enter a display name.');
    expect(screen.getByLabelText('Email')).toHaveAccessibleDescription(expect.stringContaining('valid email address'));
    expect(screen.getByLabelText('Password')).toHaveAccessibleDescription(expect.stringContaining('at least 8 characters'));
  });

  it('registers, then logs in with the same credentials and goes to the dashboard', async () => {
    vi.mocked(authApi.register).mockResolvedValue(USER);
    vi.mocked(authApi.login).mockResolvedValue({ accessToken: 'abc', expiresIn: 3600, user: USER });
    const user = renderAuthPages('/register');

    await fillIn(user);

    expect(await screen.findByText('Dashboard page')).toBeInTheDocument();
    expect(authApi.register).toHaveBeenCalledWith({ email: 'kiki@example.com', password: 'Password123', displayName: 'Kiki' });
    expect(authApi.login).toHaveBeenCalledWith({ email: 'kiki@example.com', password: 'Password123' });
    expect(sessionStore.getSnapshot().session?.user).toEqual(USER);
  });

  it('says clearly when the email is already registered, on the email field', async () => {
    vi.mocked(authApi.register).mockRejectedValue(apiError(409, 'EMAIL_ALREADY_REGISTERED', 'Email is already registered'));
    const user = renderAuthPages('/register');

    await fillIn(user);

    await waitFor(() => {
      expect(screen.getByLabelText('Email')).toHaveAccessibleDescription(expect.stringContaining('already exists'));
    });
    expect(screen.getByLabelText('Email')).toBeInvalid();
    expect(authApi.login).not.toHaveBeenCalled();
    expect(currentLocation()).toBe('/register');
  });

  it('shows server fieldErrors next to the fields', async () => {
    vi.mocked(authApi.register).mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', 'Request is invalid', [{ field: 'password', message: 'size must be between 8 and 72' }]),
    );
    const user = renderAuthPages('/register');

    await fillIn(user);

    await waitFor(() => {
      expect(screen.getByLabelText('Password')).toHaveAccessibleDescription(expect.stringContaining('Size must be between 8 and 72'));
    });
  });

  it('sends the user to sign in if the account was created but the automatic login failed', async () => {
    vi.mocked(authApi.register).mockResolvedValue(USER);
    vi.mocked(authApi.login).mockRejectedValue(apiError(0, 'NETWORK_ERROR'));
    const user = renderAuthPages('/register');

    await fillIn(user);

    expect(await screen.findByText('Your account was created. Sign in to continue.')).toBeInTheDocument();
    expect(currentLocation()).toBe('/login');
  });
});
