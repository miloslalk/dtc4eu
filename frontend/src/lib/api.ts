import { cycleStore, tokenStore } from './tokenStore';
import i18n from './i18n';
import { createClient, isHttpError } from './http';
import type { ApiErrorBody, TokenResponse } from './types';

let refreshPromise: Promise<string> | null = null;

async function refreshAccessToken(): Promise<string> {
  const refreshToken = tokenStore.getRefresh();
  if (!refreshToken) {
    throw new Error('No refresh token');
  }
  // plain fetch: must not run through the client's own 401 handling
  const response = await fetch('/api/v1/auth/refresh', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken }),
  });
  if (!response.ok) {
    throw new Error(`Refresh failed with status ${response.status}`);
  }
  const data = await response.json() as TokenResponse;
  tokenStore.set(data.accessToken, data.refreshToken);
  return data.accessToken;
}

/**
 * Client for the DTC4EU API. Attaches the Bearer token and the selected cycle
 * (X-Cycle-Id, spec §6) to every request, and transparently retries once
 * after refreshing an expired access token.
 */
export const api = createClient({
  baseURL: '/api/v1',
  headers: () => {
    const token = tokenStore.getAccess();
    const cycleId = cycleStore.get();
    return {
      Authorization: token ? `Bearer ${token}` : undefined,
      'X-Cycle-Id': cycleId !== null ? String(cycleId) : undefined,
    };
  },
  onUnauthorized: async ({ url }) => {
    if (url.startsWith('/auth/login') || url.startsWith('/auth/refresh')) {
      return false;
    }
    try {
      refreshPromise = refreshPromise ?? refreshAccessToken();
      await refreshPromise;
      refreshPromise = null;
      return true;
    } catch {
      refreshPromise = null;
      tokenStore.clear();
      if (!window.location.pathname.startsWith('/login')) {
        window.location.assign('/login');
      }
      return false;
    }
  },
});

/** Human-readable message from an API error, falling back to a generic one. */
export function apiErrorMessage(error: unknown): string {
  if (isHttpError<ApiErrorBody>(error)) {
    const body = error.data;
    if (body?.details?.length) {
      return body.details.map((d) => `${d.field}: ${d.message}`).join('; ');
    }
    if (body?.message) {
      return body.message;
    }
    if (error.status === undefined) {
      return i18n.t('common.errorNetwork');
    }
  }
  return i18n.t('common.errorGeneric');
}

/** Triggers a browser download for a blob response (CSV exports). */
export async function downloadFile(url: string, params: Record<string, unknown>, filename: string) {
  const response = await api.get<Blob>(url, { params, responseType: 'blob' });
  const href = URL.createObjectURL(response.data);
  const link = document.createElement('a');
  link.href = href;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(href);
}
