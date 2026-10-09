import { describe, expect, it, vi } from 'vitest';

import { USER } from '@/test/fixtures';

import { SESSION_STORAGE_KEY, sessionStore, type Session } from './sessionStore';

const NOW = Date.parse('2026-10-09T10:00:00Z');

function store(session: unknown): void {
  localStorage.setItem(SESSION_STORAGE_KEY, typeof session === 'string' ? session : JSON.stringify(session));
}

describe('sessionStore', () => {
  it('starts a session that expires when the token does and persists it', () => {
    const session = sessionStore.start({ accessToken: 'abc', expiresIn: 3600, user: USER }, NOW);

    expect(session.expiresAt).toBe(NOW + 3_600_000);
    expect(sessionStore.getAccessToken()).toBe('abc');
    expect(JSON.parse(localStorage.getItem(SESSION_STORAGE_KEY) ?? 'null')).toEqual(session);
  });

  it('restores a stored session that is still valid', () => {
    const stored: Session = { accessToken: 'abc', user: USER, expiresAt: NOW + 1000 };
    store(stored);

    sessionStore.restore(NOW);

    expect(sessionStore.getSnapshot()).toEqual({ session: stored, endReason: null });
  });

  it('discards a stored session whose token has expired', () => {
    store({ accessToken: 'abc', user: USER, expiresAt: NOW - 1 });

    sessionStore.restore(NOW);

    expect(sessionStore.getSnapshot()).toEqual({ session: null, endReason: 'expired' });
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it.each([
    ['not JSON', '{oops'],
    ['the wrong shape', { accessToken: 'abc' }],
    ['an unknown role', { accessToken: 'abc', expiresAt: NOW + 1000, user: { ...USER, role: 'ROOT' } }],
  ])('discards stored data that is %s', (_label, value) => {
    store(value);

    sessionStore.restore(NOW);

    expect(sessionStore.getSnapshot().session).toBeNull();
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('ends a session, records why, and tells subscribers', () => {
    sessionStore.start({ accessToken: 'abc', expiresIn: 3600, user: USER }, NOW);
    const listener = vi.fn();
    const unsubscribe = sessionStore.subscribe(listener);

    sessionStore.end('signed-out');

    expect(sessionStore.getSnapshot()).toEqual({ session: null, endReason: 'signed-out' });
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
    expect(listener).toHaveBeenCalledTimes(1);

    unsubscribe();
    sessionStore.start({ accessToken: 'def', expiresIn: 3600, user: USER }, NOW);
    expect(listener).toHaveBeenCalledTimes(1);
  });
});
