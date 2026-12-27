import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { transformWithEsbuild } from 'vite';

const source = await readFile(new URL('../src/api/client.ts', import.meta.url), 'utf8');
const { code } = await transformWithEsbuild(source, 'client.ts', {
  define: { 'import.meta.env.PROD': 'true' },
});
const { apiFetch, wakeBackend, resumeBackend } = await import(
  'data:text/javascript;base64,' + Buffer.from(code).toString('base64')
);

test('cold start shares probes, leaves reads available and never repeats writes', async t => {
  Object.defineProperty(navigator, 'onLine', { value: true, configurable: true });
  t.after(() => { delete navigator.onLine; });
  let checks = 0, logins = 0, chats = 0;
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    if (url === '/api/health') {
      assert.equal(options.cache, 'no-store');
      assert.equal(options.credentials, 'omit');
      if (++checks === 1) return new Response('starting', { status: 502 });
      return Response.json({ status: 'ok' });
    }
    if (url === '/api/auth/login') logins++;
    if (url === '/api/matches/demo/chat') {
      chats++;
      return new Response('gateway timeout', { status: 504 });
    }
    return Response.json({ ok: true });
  });
  const pending = wakeBackend();
  assert.equal(wakeBackend(), pending);
  const login = apiFetch('/auth/login', { method: 'POST' });
  await apiFetch('/matches/demo/snapshot');
  assert.equal(logins, 0);
  await login;
  assert.equal(logins, 1);
  assert.equal(checks, 2);
  await assert.rejects(apiFetch('/matches/demo/chat', { method: 'POST' }), { status: 504 });
  await wakeBackend();
  assert.equal(checks, 3);
  assert.equal(chats, 1);
  resumeBackend();
  await wakeBackend();
  assert.equal(checks, 4);
});
