/** Small fetch wrapper: bearer token, JSON, RFC 7807 problem details mapped to ApiError. */
const TOKEN_KEY = 'atok.token';

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

export const tokenStore = {
  get: (): string | null => sessionStorage.getItem(TOKEN_KEY),
  set: (token: string | null) => (token ? sessionStorage.setItem(TOKEN_KEY, token) : sessionStorage.removeItem(TOKEN_KEY)),
};

let onUnauthorized: (() => void) | null = null;
export function setUnauthorizedHandler(handler: (() => void) | null) {
  onUnauthorized = handler;
}

/**
 * Server origin. Same origin by default (dev proxy / nginx). A hosted console (e.g. GitHub Pages) can be
 * pointed at a server once with ?api=https://atok.example.org; the choice is remembered in this browser.
 */
function resolveApiBase(): string {
  const fromEnv = import.meta.env.VITE_API_BASE as string | undefined;
  if (fromEnv) return fromEnv;
  if (typeof window === 'undefined') return '';
  const fromQuery = new URLSearchParams(window.location.search).get('api');
  if (fromQuery !== null) {
    localStorage.setItem('atok.api', fromQuery.replace(/\/+$/, ''));
  }
  return localStorage.getItem('atok.api') ?? '';
}

export const apiBase = resolveApiBase();

export async function api<T>(path: string, init: RequestInit & { json?: unknown } = {}): Promise<T> {
  const headers = new Headers(init.headers);
  const token = tokenStore.get();
  if (token) headers.set('Authorization', `Bearer ${token}`);
  let body = init.body;
  if (init.json !== undefined) {
    headers.set('Content-Type', 'application/json');
    body = JSON.stringify(init.json);
  }
  const res = await fetch(apiBase + path, { ...init, headers, body });
  if (res.status === 401 && token) onUnauthorized?.();
  if (!res.ok) {
    let code = `HTTP_${res.status}`;
    let message = res.statusText;
    try {
      const problem = await res.json();
      code = problem.code ?? code;
      message = problem.detail ?? message;
    } catch {
      /* not JSON */
    }
    throw new ApiError(res.status, code, message);
  }
  if (res.status === 204) return undefined as T;
  const type = res.headers.get('Content-Type') ?? '';
  return (type.includes('json') ? res.json() : res.text()) as Promise<T>;
}

export const get = <T>(path: string) => api<T>(path);
export const post = <T>(path: string, json?: unknown) => api<T>(path, { method: 'POST', json });
export const put = <T>(path: string, json?: unknown) => api<T>(path, { method: 'PUT', json });
export const patch = <T>(path: string, json?: unknown) => api<T>(path, { method: 'PATCH', json });
export const del = <T>(path: string) => api<T>(path, { method: 'DELETE' });

/** Simulator admin API (fault injection). Only used by the PoC console. */
export async function sim<T>(path: string, init: RequestInit & { json?: unknown } = {}): Promise<T> {
  const simBase = (import.meta.env.VITE_SIM_BASE as string | undefined) ?? '';
  const headers = new Headers(init.headers);
  let body = init.body;
  if (init.json !== undefined) {
    headers.set('Content-Type', 'application/json');
    body = JSON.stringify(init.json);
  }
  const res = await fetch(simBase + path, { ...init, headers, body });
  if (!res.ok) throw new ApiError(res.status, `HTTP_${res.status}`, res.statusText);
  return res.json() as Promise<T>;
}
