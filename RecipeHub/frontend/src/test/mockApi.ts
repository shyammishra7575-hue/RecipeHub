import { vi } from 'vitest';
import type { User } from '../types';

export interface MockCall { method: string; path: string; url: URL; body: unknown }
type Handler = (call: MockCall) => { status?: number; body?: unknown } | undefined;

export const demoUser: User = {
  id: 2, email: 'maria@recipehub.local', displayName: 'Maria', role: 'USER', createdAt: '2026-01-01T00:00:00Z',
};

/**
 * Stubs global fetch. Routes are "METHOD /path" keys (path without /api/v1, no query string).
 * Unmatched requests return 404 so a forgotten route fails loudly instead of hanging.
 */
export function mockApi(routes: Record<string, Handler | { status?: number; body?: unknown }>, opts: { user?: User | null } = {}) {
  const calls: MockCall[] = [];
  const all: Record<string, Handler | { status?: number; body?: unknown }> = {
    'GET /auth/me': opts.user ? { body: opts.user } : { status: 401, body: { message: 'Not signed in' } },
    'POST /auth/refresh': { status: 401, body: { message: 'No session' } },
    'GET /auth/csrf': { status: 204 },
    'GET /notifications/unread-count': { body: { count: 0 } },
    ...routes,
  };
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), 'http://localhost');
    const method = (init?.method ?? 'GET').toUpperCase();
    const path = url.pathname.replace(/^\/api\/v1/, '');
    let body: unknown;
    if (typeof init?.body === 'string') body = JSON.parse(init.body);
    const call = { method, path, url, body };
    calls.push(call);
    const h = all[`${method} ${path}`];
    const res = typeof h === 'function' ? h(call) : h;
    const status = res?.status ?? (h ? 200 : 404);
    const payload = res?.body ?? (h ? undefined : { message: `No mock for ${method} ${path}` });
    return new Response(status === 204 || payload === undefined ? null : JSON.stringify(payload), {
      status, headers: { 'Content-Type': 'application/json' },
    });
  });
  vi.stubGlobal('fetch', fetchMock);
  return { calls, fetchMock };
}

export function page<T>(content: T[], totalPages = 1) {
  return { content, page: 0, size: 12, totalElements: content.length, totalPages, first: true, last: true };
}
