/**
 * Typed helpers for the small pieces of state passed along with a navigation.
 * `location.state` is `unknown` (it survives reloads and can be anything), so reads are guarded.
 */

interface NavigationState {
  /** Where to return to after signing in. */
  from?: string;
  /** A one-off confirmation to show on the destination page. */
  flash?: string;
}

function asRecord(state: unknown): Record<string, unknown> | null {
  return typeof state === 'object' && state !== null ? (state as Record<string, unknown>) : null;
}

export function redirectState(from: string): NavigationState {
  return { from };
}

/** The in-app path to return to after login. Anything that is not a local path is ignored. */
export function readRedirect(state: unknown): string | null {
  const from = asRecord(state)?.from;
  return typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') ? from : null;
}

export function flashState(message: string): NavigationState {
  return { flash: message };
}

export function readFlash(state: unknown): string | null {
  const flash = asRecord(state)?.flash;
  return typeof flash === 'string' && flash !== '' ? flash : null;
}
