// Memòria cau de l'app (funciona sense connexió) i dels mosaics del mapa ja vistos
const APP = 'patinet-app-v2';
const TILES = 'patinet-tiles';
const MAX_TILES = 3000;
const SHELL = [
  './', './index.html', './manifest.json', './icon-192.png', './icon-512.png',
  'https://unpkg.com/leaflet@1.9.4/dist/leaflet.css',
  'https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'
];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(APP).then(c => Promise.all(SHELL.map(u => c.add(u).catch(() => {})))).then(() => self.skipWaiting()));
});

self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(keys =>
    Promise.all(keys.filter(k => k !== APP && k !== TILES).map(k => caches.delete(k)))
  ).then(() => self.clients.claim()));
});

const isTile = url => /tile\.openstreetmap\.org|arcgisonline\.com|opentopomap\.org/.test(url);

async function trimTiles() {
  const c = await caches.open(TILES);
  const keys = await c.keys();
  for (let i = 0; i < keys.length - MAX_TILES; i++) await c.delete(keys[i]);
}

self.addEventListener('fetch', e => {
  const req = e.request;
  if (req.method !== 'GET') return;
  if (isTile(req.url)) {
    e.respondWith(caches.open(TILES).then(async c => {
      const hit = await c.match(req);
      if (hit) return hit;
      try {
        const resp = await fetch(req);
        if (resp.ok || resp.type === 'opaque') { c.put(req, resp.clone()); if (Math.random() < 0.02) trimTiles(); }
        return resp;
      } catch (err) { return hit || Response.error(); }
    }));
    return;
  }
  // App: primer la xarxa (per rebre actualitzacions), si no hi ha connexió, la memòria cau
  e.respondWith(fetch(req).then(resp => {
    if (resp.ok) { const copy = resp.clone(); caches.open(APP).then(c => c.put(req, copy)); }
    return resp;
  }).catch(() => caches.match(req).then(r => r || caches.match('./index.html'))));
});
