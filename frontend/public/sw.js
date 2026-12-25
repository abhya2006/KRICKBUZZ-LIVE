const SHELL_CACHE = 'krickbuzz-shell-v4';
const SCORE_CACHE = 'krickbuzz-scorecard-v1';

self.addEventListener('install', (event) => {
  event.waitUntil((async () => {
    const cache = await caches.open(SHELL_CACHE);
    const response = await fetch('/');
    if (!response.ok) throw new Error('Could not cache the app shell');
    const html = await response.clone().text();
    await cache.put('/', response);
    await cache.put('/index.html', new Response(html, { headers: response.headers }));
    const assets = [...html.matchAll(/(?:src|href)="(\/assets\/[^\"]+)"/g)].map((match) => match[1]);
    await cache.addAll(['/manifest.webmanifest', '/icons/krickbuzz.svg', ...assets]);
    await self.skipWaiting();
  })());
});

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(keys.filter((key) => key.startsWith('krickbuzz-')
      && key !== SHELL_CACHE && key !== SCORE_CACHE).map((key) => caches.delete(key)));
    await self.clients.claim();
  })());
});

function isPublicScoreRequest(url) {
  if (url.origin !== self.location.origin) return false;
  return /^\/api\/matches\/demo(?:\/snapshot|\/scorecard|\/balls|\/commentary)?$/.test(url.pathname);
}

self.addEventListener('fetch', (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== 'GET') return;

  if (isPublicScoreRequest(url)) {
    event.respondWith((async () => {
      const cache = await caches.open(SCORE_CACHE);
      if (url.pathname === '/api/matches/demo/snapshot') {
        const saved = await cache.match(request);
        const refresh = fetch(request).then(async (response) => {
          if (response.ok) await cache.put(request, response.clone());
          return response;
        }).catch(() => null);
        // Reuse the last database snapshot immediately; the WebSocket replays
        // every newer sequence while this background request refreshes the cache.
        if (saved) {
          event.waitUntil(refresh.then(() => undefined));
          return saved;
        }
        const fresh = await refresh;
        if (fresh) return fresh;
        return new Response(JSON.stringify({ error: 'Offline and no scorecard has been saved on this device yet.' }), {
          status: 503, headers: { 'Content-Type': 'application/json', 'X-Krickbuzz-Offline': 'miss' },
        });
      }
      try {
        const response = await fetch(request);
        if (response.ok) await cache.put(request, response.clone());
        return response;
      } catch {
        const saved = await cache.match(request);
        if (saved) return saved;
        return new Response(JSON.stringify({ error: 'Offline and no scorecard has been saved on this device yet.' }), {
          status: 503, headers: { 'Content-Type': 'application/json', 'X-Krickbuzz-Offline': 'miss' },
        });
      }
    })());
    return;
  }

  if (request.mode === 'navigate') {
    event.respondWith((async () => {
      try {
        return await fetch(request);
      } catch {
        const shell = await caches.open(SHELL_CACHE);
        return (await shell.match('/index.html')) || Response.error();
      }
    })());
    return;
  }

  if (url.origin === self.location.origin && url.pathname.startsWith('/assets/')) {
    event.respondWith((async () => {
      const cached = await caches.match(request);
      if (cached) return cached;
      const response = await fetch(request);
      if (response.ok) {
        const shell = await caches.open(SHELL_CACHE);
        await shell.put(request, response.clone());
      }
      return response;
    })());
  }
});
