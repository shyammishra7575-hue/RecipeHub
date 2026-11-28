import type { FieldError } from '../types';

/**
 * Thin fetch wrapper for the RecipeHub API.
 * - Auth uses HttpOnly cookies set by the server; no token is ever stored in JavaScript.
 * - State-changing requests echo the XSRF-TOKEN cookie in the X-XSRF-TOKEN header (CSRF protection).
 * - On 401 the client tries one silent refresh (rotating refresh token) and retries the request.
 */
export const API_BASE = '/api/v1';

export class ApiError extends Error {
  status: number;
  fieldErrors: FieldError[];

  constructor(status: number, message: string, fieldErrors: FieldError[] = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

function readCookie(name: string): string | null {
  const match = document.cookie.split('; ').find((c) => c.startsWith(name + '='));
  return match ? decodeURIComponent(match.substring(name.length + 1)) : null;
}

let csrfPromise: Promise<void> | null = null;

async function ensureCsrf(): Promise<string | null> {
  let token = readCookie('XSRF-TOKEN');
  if (!token) {
    csrfPromise ??= fetch(`${API_BASE}/auth/csrf`, { credentials: 'same-origin' }).then(() => undefined).finally(() => {
      csrfPromise = null;
    });
    await csrfPromise;
    token = readCookie('XSRF-TOKEN');
  }
  return token;
}

let refreshPromise: Promise<boolean> | null = null;

async function refreshSession(): Promise<boolean> {
  refreshPromise ??= (async () => {
    try {
      const token = await ensureCsrf();
      const res = await fetch(`${API_BASE}/auth/refresh`, {
        method: 'POST',
        credentials: 'same-origin',
        headers: token ? { 'X-XSRF-TOKEN': token } : {},
      });
      return res.ok;
    } catch {
      return false;
    } finally {
      setTimeout(() => (refreshPromise = null), 0);
    }
  })();
  return refreshPromise;
}

type Listener = () => void;
const sessionExpiredListeners = new Set<Listener>();
export function onSessionExpired(l: Listener) {
  sessionExpiredListeners.add(l);
  return () => { sessionExpiredListeners.delete(l); };
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  query?: Record<string, string | number | boolean | string[] | undefined | null>;
  /** Skip the automatic refresh-and-retry (used by auth endpoints themselves). */
  noRefresh?: boolean;
  signal?: AbortSignal;
}

export function buildQuery(query?: RequestOptions['query']): string {
  if (!query) return '';
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === '') continue;
    if (Array.isArray(value)) value.filter(Boolean).forEach((v) => params.append(key, v));
    else params.append(key, String(value));
  }
  const s = params.toString();
  return s ? `?${s}` : '';
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}, retried = false): Promise<T> {
  const method = options.method ?? 'GET';
  const headers: Record<string, string> = { Accept: 'application/json' };
  let body: BodyInit | undefined;
  if (options.body instanceof FormData) {
    body = options.body;
  } else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(options.body);
  }
  if (method !== 'GET') {
    const token = await ensureCsrf();
    if (token) headers['X-XSRF-TOKEN'] = token;
  }

  let res: Response;
  try {
    res = await fetch(`${API_BASE}${path}${buildQuery(options.query)}`, {
      method,
      headers,
      body,
      credentials: 'same-origin',
      signal: options.signal,
    });
  } catch (e) {
    if ((e as Error).name === 'AbortError') throw e;
    throw new ApiError(0, 'Cannot reach the server. Check your connection and try again.');
  }

  if (res.status === 401 && !options.noRefresh && !retried) {
    const ok = await refreshSession();
    if (ok) return apiRequest<T>(path, options, true);
    sessionExpiredListeners.forEach((l) => l());
  }

  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    let fieldErrors: FieldError[] = [];
    try {
      const data = await res.json();
      if (data?.message) message = data.message;
      if (Array.isArray(data?.fieldErrors)) fieldErrors = data.fieldErrors;
    } catch {
      /* non-JSON error body */
    }
    if (res.status === 429 && !message.includes('wait')) message = 'Too many requests. Please slow down.';
    throw new ApiError(res.status, message, fieldErrors);
  }

  if (res.status === 204) return undefined as T;
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Human-friendly message for any thrown error. */
export function errorMessage(e: unknown): string {
  if (e instanceof ApiError) {
    if (e.fieldErrors.length > 0) return e.fieldErrors.map((f) => f.message).join('. ');
    return e.message;
  }
  return 'Something went wrong. Please try again.';
}
