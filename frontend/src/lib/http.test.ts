import { afterEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { buildUrl, createClient, HttpError, isHttpError } from './http.ts';

interface Call {
  url: string;
  init: RequestInit;
}

const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

/** Replaces fetch with a queue of canned responses and records every call. */
function stubFetch(...responses: (Response | Error)[]): Call[] {
  const calls: Call[] = [];
  globalThis.fetch = (async (url: string, init: RequestInit) => {
    calls.push({ url, init });
    const next = responses.shift();
    if (!next) throw new Error('unexpected request ' + url);
    if (next instanceof Error) throw next;
    return next;
  }) as typeof fetch;
  return calls;
}

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

test('query params skip undefined and null and append to an existing query', () => {
  assert.equal(buildUrl('/api', '/x', { a: 1, b: undefined, c: null, d: 'p q' }), '/api/x?a=1&d=p+q');
  assert.equal(buildUrl('/api', '/x?z=1', { a: 2 }), '/api/x?z=1&a=2');
  assert.equal(buildUrl('/api', '/x'), '/api/x');
});

test('JSON bodies are serialised; per-request headers are sent; data is parsed', async () => {
  const calls = stubFetch(json({ id: 7 }));
  const client = createClient({ baseURL: '/api', headers: () => ({ Authorization: 'Bearer t', 'X-Skip': undefined }) });
  const response = await client.post<{ id: number }>('/things', { name: 'n' }, { params: { dry: true } });
  assert.deepEqual(response.data, { id: 7 });
  assert.equal(calls[0].url, '/api/things?dry=true');
  assert.equal(calls[0].init.method, 'POST');
  assert.equal(calls[0].init.body, '{"name":"n"}');
  assert.deepEqual(calls[0].init.headers, { Authorization: 'Bearer t', 'Content-Type': 'application/json' });
});

test('FormData goes out untouched so the browser sets the multipart boundary', async () => {
  const calls = stubFetch(json({}));
  const form = new FormData();
  form.append('file', new Blob(['x']), 'a.xlsx');
  await createClient({ baseURL: '' }).post('/import', form);
  assert.equal(calls[0].init.body, form);
  assert.deepEqual(calls[0].init.headers, {});
});

test('an empty body reads as undefined; blobs and response headers are available', async () => {
  stubFetch(new Response(null, { status: 204 }), new Response('csv', { headers: { 'X-Total-Count': '42' } }));
  const client = createClient({ baseURL: '' });
  assert.equal((await client.delete('/x')).data, undefined);
  const download = await client.get<Blob>('/export', { responseType: 'blob' });
  assert.equal(await download.data.text(), 'csv');
  assert.equal(download.headers.get('x-total-count'), '42');
});

test('a non-2xx response throws an HttpError with the status and parsed body', async () => {
  stubFetch(json({ message: 'Facility 9 not found' }, 404));
  const error = await createClient({ baseURL: '' }).get('/facilities/9').catch((e: unknown) => e);
  assert.ok(isHttpError<{ message: string }>(error));
  assert.equal(error.status, 404);
  assert.equal(error.data?.message, 'Facility 9 not found');
});

test('a network failure throws an HttpError without a status', async () => {
  stubFetch(new TypeError('Failed to fetch'));
  const error = await createClient({ baseURL: '' }).get('/x').catch((e: unknown) => e);
  assert.ok(error instanceof HttpError);
  assert.equal(error.status, undefined);
});

test('a 401 is retried once, with fresh headers, when onUnauthorized says so', async () => {
  let token = 'old';
  const calls = stubFetch(json({}, 401), json({ ok: true }));
  const client = createClient({
    baseURL: '',
    headers: () => ({ Authorization: token }),
    onUnauthorized: async () => {
      token = 'new';
      return true;
    },
  });
  assert.deepEqual((await client.get('/me')).data, { ok: true });
  assert.deepEqual(calls.map((c) => (c.init.headers as Record<string, string>).Authorization), ['old', 'new']);
});

test('a second 401 after the retry, or a declined retry, throws', async () => {
  let asked = 0;
  stubFetch(json({}, 401), json({}, 401));
  const retrying = createClient({ baseURL: '', onUnauthorized: async () => { asked++; return true; } });
  assert.equal(((await retrying.get('/x').catch((e: unknown) => e)) as HttpError).status, 401);
  assert.equal(asked, 1);

  stubFetch(json({}, 401));
  const declining = createClient({ baseURL: '', onUnauthorized: async () => false });
  assert.equal(((await declining.get('/x').catch((e: unknown) => e)) as HttpError).status, 401);
});
