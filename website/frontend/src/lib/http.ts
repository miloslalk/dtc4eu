/**
 * Minimal fetch client with the call shape the app used from axios
 * (`client.get<T>(url, { params })` → `{ data }`), at a fraction of the bundle.
 * The same file lives in frontend/src/lib/http.ts (platform) — keep them in step.
 */

export interface RequestConfig {
  /** Query parameters; undefined and null values are left out. */
  params?: Record<string, unknown>;
  headers?: Record<string, string>;
  /** 'blob' for downloads; otherwise JSON (or nothing, for an empty body). */
  responseType?: 'json' | 'blob';
}

export interface HttpResponse<T> {
  data: T;
  status: number;
  headers: Headers;
}

interface Request extends RequestConfig {
  method: string;
  url: string;
  body?: unknown;
}

/** A non-2xx response (status and parsed body), or a network failure (status undefined). */
export class HttpError<T = unknown> extends Error {
  readonly status: number | undefined;
  readonly data: T | undefined;

  constructor(message: string, status?: number, data?: T) {
    super(message);
    this.name = 'HttpError';
    this.status = status;
    this.data = data;
  }
}

export function isHttpError<T = unknown>(error: unknown): error is HttpError<T> {
  return error instanceof HttpError;
}

export interface ClientOptions {
  baseURL: string;
  /** Headers for every request, read when it is sent (tokens, selected cycle). */
  headers?: () => Record<string, string | undefined>;
  /** Called once per request on a 401; resolve true to send it again. */
  onUnauthorized?: (request: { url: string }, error: HttpError) => Promise<boolean>;
}

export function buildUrl(baseURL: string, url: string, params?: Record<string, unknown>): string {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params ?? {})) {
    if (value !== undefined && value !== null) query.append(key, String(value));
  }
  const qs = query.toString();
  return baseURL + url + (qs ? (url.includes('?') ? '&' : '?') + qs : '');
}

async function readBody(response: Response, responseType: RequestConfig['responseType']): Promise<unknown> {
  if (responseType === 'blob') return response.blob();
  const text = await response.text();
  if (!text) return undefined;
  return (response.headers.get('Content-Type') ?? '').includes('json') ? JSON.parse(text) : text;
}

export function createClient(options: ClientOptions) {
  async function send<T>(request: Request, retried = false): Promise<HttpResponse<T>> {
    const headers: Record<string, string> = {};
    for (const [key, value] of Object.entries(options.headers?.() ?? {})) {
      if (value !== undefined) headers[key] = value;
    }
    Object.assign(headers, request.headers);
    let body: BodyInit | undefined;
    if (request.body instanceof FormData || request.body instanceof Blob) {
      body = request.body; // the browser sets the multipart boundary
    } else if (request.body !== undefined) {
      body = JSON.stringify(request.body);
      headers['Content-Type'] = 'application/json';
    }

    let response: Response;
    try {
      response = await fetch(buildUrl(options.baseURL, request.url, request.params),
        { method: request.method, headers, body });
    } catch (cause) {
      throw new HttpError(cause instanceof Error ? cause.message : 'Network error');
    }
    if (!response.ok) {
      const data = await readBody(response, 'json').catch(() => undefined);
      const error = new HttpError(`Request failed with status ${response.status}`, response.status, data);
      if (response.status === 401 && !retried && options.onUnauthorized
          && await options.onUnauthorized({ url: request.url }, error)) {
        return send<T>(request, true);
      }
      throw error;
    }
    const data = await readBody(response, request.responseType);
    return { data: data as T, status: response.status, headers: response.headers };
  }

  return {
    get: <T = unknown>(url: string, config?: RequestConfig) => send<T>({ ...config, method: 'GET', url }),
    delete: <T = unknown>(url: string, config?: RequestConfig) => send<T>({ ...config, method: 'DELETE', url }),
    post: <T = unknown>(url: string, body?: unknown, config?: RequestConfig) =>
      send<T>({ ...config, method: 'POST', url, body }),
    put: <T = unknown>(url: string, body?: unknown, config?: RequestConfig) =>
      send<T>({ ...config, method: 'PUT', url, body }),
  };
}
