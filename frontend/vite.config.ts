import { fileURLToPath } from 'node:url';

import react from '@vitejs/plugin-react';
import { loadEnv, type ProxyOptions } from 'vite';
import { defineConfig } from 'vitest/config';

/**
 * The browser always calls one origin (`/api/...`). In development this server forwards each
 * path prefix to the service that owns it, mirroring the Routing table in docs/API_CONTRACT.md;
 * in the cloud an Ingress does the same job.
 */
const ROUTES = [
  { prefixes: ['/api/auth', '/api/users'], envVar: 'USER_SERVICE_URL', fallback: 'http://localhost:8081' },
  {
    prefixes: ['/api/jobs', '/api/roles', '/api/skills', '/api/companies'],
    envVar: 'JOB_SERVICE_URL',
    fallback: 'http://localhost:8082',
  },
  { prefixes: ['/api/interactions'], envVar: 'INTERACTION_SERVICE_URL', fallback: 'http://localhost:8083' },
] as const;

function buildProxy(env: Record<string, string>): Record<string, ProxyOptions> {
  const proxy: Record<string, ProxyOptions> = {};
  for (const route of ROUTES) {
    const target = env[route.envVar] || route.fallback;
    for (const prefix of route.prefixes) {
      proxy[prefix] = { target, changeOrigin: true };
    }
  }
  return proxy;
}

export default defineConfig(({ mode }) => {
  // Third argument '' loads variables without the VITE_ prefix; they stay on the dev server
  // and are never exposed to browser code.
  const env = loadEnv(mode, process.cwd(), '');

  return {
    plugins: [react()],
    resolve: {
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
    },
    server: {
      port: 5173,
      proxy: buildProxy(env),
    },
    test: {
      environment: 'jsdom',
      setupFiles: ['./src/test/setup.ts'],
      css: false,
      // Every test starts with clean mocks: no implementation or call history leaks between tests.
      mockReset: true,
      restoreMocks: true,
    },
  };
});
