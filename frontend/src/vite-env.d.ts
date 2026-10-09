/// <reference types="vite/client" />

// Makes `import.meta.env` strictly typed: only the variables declared below exist.
interface ViteTypeOptions {
  strictImportMetaEnv: unknown;
}

interface ImportMetaEnv {
  /** Base URL for API calls. Defaults to `/api` on the current origin. */
  readonly VITE_API_BASE_URL?: string;
  /** IANA zone used for "today" and displayed times. Defaults to `Australia/Brisbane`. */
  readonly VITE_TIME_ZONE?: string;
}
