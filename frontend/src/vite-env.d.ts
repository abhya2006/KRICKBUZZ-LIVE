/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Base URL for API calls, e.g. "/api" (proxied) or "https://api.example.com/api". */
  readonly VITE_API_BASE_URL?: string;
  /** Backend origin used for top-level OAuth redirects so session cookies stay on the API host. */
  readonly VITE_OAUTH_BASE_URL?: string;
  readonly VITE_GOOGLE_AUTH_ENABLED?: string;
  readonly VITE_WS_URL?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
