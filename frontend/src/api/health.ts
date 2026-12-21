import { apiFetch } from './client';

/** Response shape of GET /api/health — the backend returns exactly {"status":"ok"}. */
export interface HealthResponse {
  status: string;
}

export function getHealth(signal?: AbortSignal): Promise<HealthResponse> {
  return apiFetch<HealthResponse>('/health', { signal });
}
