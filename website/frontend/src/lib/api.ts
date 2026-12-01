import { createClient, isHttpError } from './http';

/** Anonymous client for /api/public. */
export const publicApi = createClient({ baseURL: '/api/public' });

/* ----------------------- admin client with JWT ----------------------- */

const ACCESS_KEY = 'dtc4eu-web.access';
const REFRESH_KEY = 'dtc4eu-web.refresh';

export const tokenStore = {
  get access() {
    return localStorage.getItem(ACCESS_KEY);
  },
  get refresh() {
    return localStorage.getItem(REFRESH_KEY);
  },
  set(access: string, refresh: string) {
    localStorage.setItem(ACCESS_KEY, access);
    localStorage.setItem(REFRESH_KEY, refresh);
  },
  clear() {
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(REFRESH_KEY);
  },
};

let refreshing: Promise<void> | null = null;

async function refreshTokens(): Promise<void> {
  // plain fetch: must not run through the admin client's own 401 handling
  const response = await fetch('/api/admin/auth/refresh', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken: tokenStore.refresh }),
  });
  if (!response.ok) {
    throw new Error(`Refresh failed with status ${response.status}`);
  }
  const data = await response.json() as { accessToken: string; refreshToken: string };
  tokenStore.set(data.accessToken, data.refreshToken);
}

export const adminApi = createClient({
  baseURL: '/api/admin',
  headers: () => ({ Authorization: tokenStore.access ? `Bearer ${tokenStore.access}` : undefined }),
  onUnauthorized: async () => {
    if (!tokenStore.refresh) {
      return false;
    }
    refreshing ??= refreshTokens().finally(() => {
      refreshing = null;
    });
    try {
      await refreshing;
      return true;
    } catch {
      tokenStore.clear();
      return false;
    }
  },
});

export function apiErrorMessage(error: unknown): string {
  if (isHttpError<{ message?: string; details?: { field: string; message: string }[] }>(error)) {
    const data = error.data;
    if (data?.details?.length) {
      return data.details.map((d) => `${d.field}: ${d.message}`).join('; ');
    }
    if (data?.message) {
      return data.message;
    }
    return error.message;
  }
  return String(error);
}
