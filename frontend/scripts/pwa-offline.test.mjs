import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { runInNewContext } from 'node:vm';

const source = await readFile(new URL('../public/sw.js', import.meta.url), 'utf8');

function workerHarness() {
  const handlers = new Map();
  const stores = new Map();
  let failNetwork = false;
  let networkDelay = 0;
  const keyOf = (request) => typeof request === 'string' ? request : request.url;
  const cacheApi = {
    async open(name) {
      if (!stores.has(name)) stores.set(name, new Map());
      const entries = stores.get(name);
      return {
        async put(request, response) { entries.set(keyOf(request), response.clone()); },
        async match(request) { return entries.get(keyOf(request))?.clone(); },
        async addAll(resources) {
          for (const resource of resources) entries.set(new URL(resource, 'https://krickbuzz.test').href,
            new Response('asset:' + resource));
        },
      };
    },
    async keys() { return [...stores.keys()]; },
    async delete(name) { return stores.delete(name); },
    async match(request) {
      const key = keyOf(request);
      for (const entries of stores.values()) if (entries.has(key)) return entries.get(key).clone();
    },
  };
  const context = {
    URL,
    Request,
    Response,
    caches: cacheApi,
    fetch: async (request) => {
      if (networkDelay) await new Promise(resolve => setTimeout(resolve, networkDelay));
      if (failNetwork) throw new Error('offline');
      const url = typeof request === 'string' ? request : request.url;
      if (url === '/') return new Response('<script type="module" src="/assets/app.js"></script><link href="/assets/app.css" rel="stylesheet">', { status: 200 });
      return new Response('live:' + url, { status: 200 });
    },
    self: {
      location: { origin: 'https://krickbuzz.test' },
      clients: { async claim() {} },
      async skipWaiting() {},
      addEventListener(type, callback) { handlers.set(type, callback); },
    },
  };
  runInNewContext(source, context);
  return {
    async dispatch(type, event) { await handlers.get(type)(event); await event.pending; },
    async dispatchFetch(event) { await handlers.get('fetch')(event); return event.pending; },
    setOffline(value) { failNetwork = value; },
    setNetworkDelay(value) { networkDelay = value; },
  };
}

function eventWithWaitUntil(extra = {}) {
  let pending;
  const background = [];
  return { ...extra, background, get pending() { return pending; }, waitUntil(promise) { background.push(promise); if (!pending) pending = promise; }, respondWith(promise) { pending = promise; } };
}

test('offline match route loads the cached application shell and assets', async () => {
  const worker = workerHarness();
  await worker.dispatch('install', eventWithWaitUntil());
  worker.setOffline(true);
  const request = { url: 'https://krickbuzz.test/matches/demo', method: 'GET', mode: 'navigate' };
  const event = eventWithWaitUntil({ request });
  await worker.dispatch('fetch', event);
  assert.match(await event.pending.then(response => response.text()), /assets\/app\.js/);
});

test('offline scoreboard request replays the last cached score snapshot', async () => {
  const worker = workerHarness();
  await worker.dispatch('install', eventWithWaitUntil());
  const request = new Request('https://krickbuzz.test/api/matches/demo/snapshot');
  const onlineEvent = eventWithWaitUntil({ request });
  await worker.dispatch('fetch', onlineEvent);
  assert.equal(await onlineEvent.pending.then(response => response.status), 200);

  worker.setOffline(true);
  const offlineEvent = eventWithWaitUntil({ request });
  await worker.dispatch('fetch', offlineEvent);
  assert.match(await offlineEvent.pending.then(response => response.text()), /live:https:\/\/krickbuzz\.test\/api\/matches\/demo\/snapshot/);
});

test('offline API miss reports that no saved score exists', async () => {
  const worker = workerHarness();
  worker.setOffline(true);
  const event = eventWithWaitUntil({ request: new Request('https://krickbuzz.test/api/matches/demo/scorecard') });
  await worker.dispatch('fetch', event);
  const response = await event.pending;
  assert.equal(response.status, 503);
  assert.equal(response.headers.get('x-krickbuzz-offline'), 'miss');
});

test('saved demo snapshot is returned before a slow backend refresh', async () => {
  const worker = workerHarness();
  const request = new Request('https://krickbuzz.test/api/matches/demo/snapshot');
  const initial = eventWithWaitUntil({ request });
  await worker.dispatch('fetch', initial);
  worker.setNetworkDelay(500);

  const started = performance.now();
  const refresh = eventWithWaitUntil({ request });
  const response = await worker.dispatchFetch(refresh);
  const elapsed = performance.now() - started;

  assert.match(await response.text(), /live:https:\/\/krickbuzz\.test\/api\/matches\/demo\/snapshot/);
  assert.ok(elapsed < 100, `Cached score took ${Math.round(elapsed)} ms to show`);
  await Promise.all(refresh.background);
});
