/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Base URL for API calls, e.g. "/api" (proxied) or "https://api.example.com/api". */
  readonly VITE_API_BASE_URL?: string;
  readonly VITE_WS_URL?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
