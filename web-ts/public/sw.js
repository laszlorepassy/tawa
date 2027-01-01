// The service worker of Tawa on the web. It keeps the app's files in the browser, so the app starts without a network.
// This file is a template: vite.config.ts (the plugin in src/pwa/precache.ts) puts in place of the two markers below the
// cache name, a hash of the build's files, and the list of the built files (their hashed names included).
//
// It is the worker of the released app, with the same protocol, so that an installed app takes over cleanly: the same
// scope and cache prefix ('tawa-'), the same message that lets a waiting version take over ('activate'), the same
// 'push-tawa' cache with the plan of the reminders (src/pwa/push-rules.ts writes it).
//
// A new version is installed in the background and waits. It takes over only when the page asks for it (see
// src/pwa/updates.svelte.ts); the page then reloads once.

const CACHE = '__TAWA_CACHE__';
// The page is listed as its folder ('./'), not as 'index.html': a redirected response is refused when it answers a page load.
const FILES = __TAWA_FILES__;
const PAGE = new URL('./', self.location.href).href;

self.addEventListener('install', (event) => {
  // No skipWaiting here: the new version waits until the page may be reloaded.
  event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(FILES.map((f) => new URL(f, self.location.href).href))));
});

self.addEventListener('message', (event) => {
  if (event.data === 'activate') self.skipWaiting();
});

// A push of the relay: a reminder of the closed app is due (see src/pwa/push.ts). The push says nothing itself; what to
// show is in the plan the app left in the 'push-tawa' cache. Every push has to show a notification.
async function remind() {
  let plan = { body: '', reminders: [] };
  try {
    const stored = await (await caches.open('push-tawa')).match('plan');
    if (stored) plan = await stored.json();
  } catch (e) {}
  const now = Date.now();
  const reminders = Array.isArray(plan.reminders) ? plan.reminders : [];
  const due = reminders.filter((r) => r.at <= now + 60000 && r.at > now - 3600000);
  const latest = due.reduce((found, r) => (!found || r.at > found.at ? r : found), null);
  const names = due.filter((r) => r.at === latest?.at).map((r) => r.name);
  return self.registration.showNotification(names.join(', ') || 'Tawa', {
    body: plan.body || '',
    tag: 'tawa-push',
    icon: 'icons/icon-192.png',
  });
}

self.addEventListener('push', (event) => event.waitUntil(remind()));

// A tap on a notification brings the open page to the front, or opens it.
self.addEventListener('notificationclick', (event) => {
  const tag = event.notification.tag;
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: 'window' }).then((open) => {
      if (!open[0]) return self.clients.openWindow(PAGE);
      // The open page brings up the question of the reminder.
      open[0].postMessage({ type: 'notification-tap', tag });
      return open[0].focus();
    }),
  );
});

// The caches of the released app and of earlier builds go; the push plan is kept, it belongs to the subscription.
self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((key) => key.startsWith('tawa-') && key !== CACHE).map((key) => caches.delete(key))))
      .then(() => self.clients.claim()),
  );
});

// Only the files of this build are answered from the cache; anything else goes to the network as usual. A page address
// that is not in the cache gets the app's page, so that the app opens offline too.
self.addEventListener('fetch', (event) => {
  const request = event.request;
  if (request.method !== 'GET' || new URL(request.url).origin !== self.location.origin) return;
  event.respondWith(
    caches.open(CACHE).then(async (cache) => {
      const cached = await cache.match(request.mode === 'navigate' ? PAGE : request.url);
      return cached || fetch(request);
    }),
  );
});
