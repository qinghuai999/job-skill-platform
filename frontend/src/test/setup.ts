import '@testing-library/jest-dom/vitest';

import { cleanup } from '@testing-library/react';
import { afterEach, beforeEach, vi } from 'vitest';

import { sessionStore } from '@/services/sessionStore';

beforeEach(() => {
  // jsdom does not implement scrolling; the app only calls it for its side effect.
  window.scrollTo = vi.fn();
});

afterEach(() => {
  cleanup();
  // The session is module-level state mirrored to localStorage: reset both between tests.
  localStorage.clear();
  sessionStore.restore();
});
