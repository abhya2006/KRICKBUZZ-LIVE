/**
 * Central API configuration.
 * Every request to the Spring Boot backend goes through `apiFetch` so the
 * base URL, headers and error handling live in one place.
 */

// Production serves the app and API on the same origin.
// Local development still supports an explicit backend URL through VITE_API_BASE_URL.
export const API_BASE_URL: string = (import.meta.env.PROD ? '/api' : (import.meta.env.VITE_API_BASE_URL ?? '/api')).replace(/\/+$/, '');

// The standalone scoreboard is available alongside the API.
export const LIVE_SCORE_URL = API_BASE_URL.startsWith('http')
  ? `${API_BASE_URL.replace(/\/api$/, '')}/live.html`
  : import.meta.env.PROD ? '/live.html' : 'http://localhost:8080/live.html';

export const LIVE_DASHBOARD_URL = API_BASE_URL.startsWith('http')
  ? `${API_BASE_URL.replace(/\/api$/, '')}/matches/demo`
  : '/matches/demo';

export class ApiError extends Error {
  readonly status: number;
  readonly body: unknown;

  constructor(status: number, message: string, body: unknown = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.body = body;
  }
}

export interface ApiFetchOptions extends Omit<RequestInit, 'body'> {
  /** Plain object (sent as JSON) or a ready-to-send BodyInit. */
  body?: unknown;
}

/** Thin wrapper around fetch that builds a full API URL and throws ApiError on failure. */
export async function apiFetch<T>(path: string, options: ApiFetchOptions = {}): Promise<T> {
  const { body, headers, ...rest } = options;
  const url = `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`;

  const isJsonBody = body !== undefined && body !== null && typeof body === 'object' && !(body instanceof FormData);
  const token = typeof localStorage === 'undefined' ? null : localStorage.getItem('krickbuzz.token');

  const response = await fetch(url, {
    ...rest,
    headers: {
      Accept: 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(isJsonBody ? { 'Content-Type': 'application/json' } : {}),
      ...headers,
    },
    body: body === undefined || body === null ? undefined : isJsonBody ? JSON.stringify(body) : (body as BodyInit),
  });

  const contentType = response.headers.get('content-type') ?? '';
  const isJson = contentType.includes('json');
  const parsed: unknown = isJson ? await response.json().catch(() => null) : await response.text().catch(() => '');

  if (!response.ok) {
    if (response.status === 401 && !/^\/?auth\/(login|signup)$/.test(path)) {
      window.dispatchEvent(new Event('krickbuzz:unauthorized'));
    }
    const message =
      parsed !== null && typeof parsed === 'object' && 'message' in parsed && typeof parsed.message === 'string' && parsed.message
        ? parsed.message
        : parsed !== null && typeof parsed === 'object' && 'detail' in parsed && typeof parsed.detail === 'string' && parsed.detail
          ? parsed.detail
        : `Request failed with status ${response.status}`;
    throw new ApiError(response.status, message, parsed);
  }

  if (!isJson || parsed === null) {
    throw new ApiError(502, 'The server returned an invalid response. Please try again.');
  }
  return parsed as T;
}
