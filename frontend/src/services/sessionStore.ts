import type { LoginResponse, User } from '@/types/api';

/**
 * The signed-in session: one in-memory copy mirrored to localStorage.
 *
 * It lives outside React so the HTTP client can read the token and end the session on a 401
 * without importing any component code. React subscribes through `useSyncExternalStore`
 * (see context/AuthProvider), so there is exactly one source of truth.
 */

const STORAGE_KEY = 'job-skill-platform.session';

export interface Session {
  accessToken: string;
  user: User;
  /** Epoch milliseconds after which the token is no longer accepted. */
  expiresAt: number;
}

export type SessionEndReason = 'signed-out' | 'expired';

export interface SessionSnapshot {
  session: Session | null;
  /** Why the most recent session ended; `null` while signed in or if there never was one. */
  endReason: SessionEndReason | null;
}

type Listener = () => void;

function isUser(value: unknown): value is User {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const user = value as Record<string, unknown>;
  return (
    typeof user.id === 'number' &&
    typeof user.email === 'string' &&
    typeof user.displayName === 'string' &&
    (user.role === 'USER' || user.role === 'ADMIN')
  );
}

function isSession(value: unknown): value is Session {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const session = value as Record<string, unknown>;
  return typeof session.accessToken === 'string' && typeof session.expiresAt === 'number' && isUser(session.user);
}

function removeStored(): void {
  try {
    localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Storage unavailable (private mode, blocked): the in-memory copy is still correct.
  }
}

function writeStored(session: Session): void {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  } catch {
    // Same as above: the session simply will not survive a reload.
  }
}

/** Reads the persisted session, discarding anything malformed or already expired. */
function readStored(now: number): SessionSnapshot {
  let raw: string | null;
  try {
    raw = localStorage.getItem(STORAGE_KEY);
  } catch {
    return { session: null, endReason: null };
  }
  if (raw === null) {
    return { session: null, endReason: null };
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    parsed = null;
  }
  if (!isSession(parsed)) {
    removeStored();
    return { session: null, endReason: null };
  }
  if (parsed.expiresAt <= now) {
    removeStored();
    return { session: null, endReason: 'expired' };
  }
  return { session: parsed, endReason: null };
}

let snapshot: SessionSnapshot = readStored(Date.now());
const listeners = new Set<Listener>();

function publish(next: SessionSnapshot): void {
  snapshot = next;
  listeners.forEach((listener) => {
    listener();
  });
}

function subscribe(listener: Listener): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** Stable between changes, as `useSyncExternalStore` requires. */
function getSnapshot(): SessionSnapshot {
  return snapshot;
}

function getAccessToken(): string | null {
  return snapshot.session?.accessToken ?? null;
}

/** Starts a session from a successful login. */
function start(login: LoginResponse, now: number = Date.now()): Session {
  const session: Session = {
    accessToken: login.accessToken,
    user: login.user,
    expiresAt: now + login.expiresIn * 1000,
  };
  writeStored(session);
  publish({ session, endReason: null });
  return session;
}

/** Replaces the cached user (e.g. after re-reading the profile) without touching the token. */
function updateUser(user: User): void {
  const current = snapshot.session;
  if (!current) {
    return;
  }
  const session: Session = { ...current, user };
  writeStored(session);
  publish({ session, endReason: null });
}

/** Ends the session. There is no logout endpoint: discarding the token is the logout. */
function end(reason: SessionEndReason): void {
  if (!snapshot.session) {
    return;
  }
  removeStored();
  publish({ session: null, endReason: reason });
}

/** Re-reads localStorage. Used when another tab signs in or out, and by tests. */
function restore(now: number = Date.now()): void {
  publish(readStored(now));
}

export const sessionStore = { subscribe, getSnapshot, getAccessToken, start, updateUser, end, restore };

if (typeof window !== 'undefined') {
  // Keep tabs consistent: signing out in one tab signs out the others.
  window.addEventListener('storage', (event) => {
    if (event.key === STORAGE_KEY || event.key === null) {
      sessionStore.restore();
    }
  });
}

export const SESSION_STORAGE_KEY = STORAGE_KEY;
