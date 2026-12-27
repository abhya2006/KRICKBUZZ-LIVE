/**
 * Central API configuration.
 * Every request to the Spring Boot backend goes through `apiFetch` so the
 * base URL, headers and error handling live in one place.
 */

// Production serves the app and API on the same origin.
// Local development still supports an explicit backend URL through VITE_API_BASE_URL.
export const API_BASE_URL: string = (import.meta.env.PROD ? '/api' : (import.meta.env.VITE_API_BASE_URL ?? '/api')).replace(/\/+$/, '');

let readyUntil = 0;
let waking: Promise<boolean> | undefined;

/** Share one uncached readiness check across requests in this tab. */
export function wakeBackend(): Promise<boolean> {
  if (!navigator.onLine) return Promise.resolve(false);
  if (Date.now() < readyUntil) return Promise.resolve(true);
  if (waking) return waking;
  waking = (async () => {
    for (const delay of [0, 1500, 3000, 6000]) {
      if (delay) await new Promise(resolve => setTimeout(resolve, delay));
      if (!navigator.onLine) return false;
      if (Date.now() < readyUntil) return true;
      const controller = new AbortController();
      const timeout = setTimeout(() => controller.abort(), 10000);
      try {
        const response = await fetch(`${API_BASE_URL}/health`, {
          cache: 'no-store', credentials: 'omit', signal: controller.signal,
        });
        if (response.ok && (await response.json()).status === 'ok') {
          readyUntil = Date.now() + 300000;
          return true;
        }
        if (response.status >= 400 && response.status < 500) return false;
      } catch {
        // The hosting proxy may time out or return HTML during startup.
      } finally {
        clearTimeout(timeout);
      }
    }
    return false;
  })().finally(() => { waking = undefined; });
  return waking;
}

export function resumeBackend() {
  readyUntil = 0;
  void wakeBackend();
}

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

  // Reads stay immediate for offline scorecards. Never queue time-sensitive
  // admin actions or predictions, and never replay a submitted POST.
  const ready = path === '/health' ? undefined : wakeBackend();
  if (/^\/?auth\/(login|signup|me)$/.test(path)) {
    await ready;
    rest.signal?.throwIfAborted();
  }

  const response = await fetch(url, {
    ...rest,
    headers: {
      Accept: 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(isJsonBody ? { 'Content-Type': 'application/json' } : {}),
      ...headers,
    },
    body: body === undefined || body === null ? undefined : isJsonBody ? JSON.stringify(body) : (body as BodyInit),
  }).catch((error: unknown) => {
    if (!rest.signal?.aborted && !waking) resumeBackend();
    throw error;
  });

  const contentType = response.headers.get('content-type') ?? '';
  const isJson = contentType.includes('json');
  if ([502, 503, 504].includes(response.status) || (response.ok && !isJson)) {
    if (!waking) resumeBackend();
  }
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
