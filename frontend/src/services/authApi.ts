import type { LoginRequest, LoginResponse, RegisterRequest, User } from '@/types/api';

import { http } from './httpClient';

/** user-service endpoints. */

export function register(details: RegisterRequest): Promise<User> {
  return http.post<User>('/auth/register', details, { anonymous: true });
}

export function login(credentials: LoginRequest): Promise<LoginResponse> {
  return http.post<LoginResponse>('/auth/login', credentials, { anonymous: true });
}

export function getCurrentUser(signal?: AbortSignal): Promise<User> {
  return http.get<User>('/users/me', { signal });
}
