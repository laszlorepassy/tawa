// The service worker of Tawa on the web. It keeps the app's files in the browser, so the app starts without a network.
// This file is a template: web/build.gradle.kts (task siteWithServiceWorker) puts the cache name, which is made of the
// hash of the build's files, and the list of those files in place of the two markers below.
//
// A new version is installed in the background and waits. It takes over only when the page asks for it ('activate'):
// at once if it was already waiting at a page load, else after the user taps the offer in index.html. The page then
// reloads once.

const CACHE = '__TAWA_CACHE__';
// The page is listed as its folder ('./'), not as 'index.html': the site redirects /index.html to /, and a redirected
// response is refused when it answers a page load.
const FILES = __TAWA_FILES__;
const PAGE = new URL('./', self.location.href).href;

self.addEventListener('install', event => {
  // No skipWaiting here: the new version waits for the user's answer to the offer.
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(FILES.map(f => new URL(f, self.location.href).href))));
});

self.addEventListener('message', event => {
  if (event.data === 'activate') self.skipWaiting();
});

// A push of the relay: a reminder of the closed app is due (see WebPush.kt). The push itself says nothing; what to show
// is in the plan the app left in the 'push-tawa' cache. Every push has to show a notification.
async function remind() {
  let plan = { body: '', reminders: [] };
  try {
    const stored = await (await caches.open('push-tawa')).match('plan');
    if (stored) plan = await stored.json();
  } catch (e) {}
  const now = Date.now();
  const due = plan.reminders.filter(r => r.at <= now + 60000 && r.at > now - 3600000);
  const latest = due.reduce((found, r) => (!found || r.at > found.at ? r : found), null);
  const names = due.filter(r => r.at === latest?.at).map(r => r.name);
  return self.registration.showNotification(names.join(', ') || 'Tawa', {
    body: plan.body,
    tag: 'tawa-push',
    icon: 'icons/icon-192.png',
  });
}

self.addEventListener('push', event => event.waitUntil(remind()));

// A tap on a notification brings the open page to the front.
self.addEventListener('notificationclick', event => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: 'window' }).then(open => (open[0] ? open[0].focus() : self.clients.openWindow(PAGE))),
  );
});

self.addEventListener('activate', event => {
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(key => key.startsWith('tawa-') && key !== CACHE).map(key => caches.delete(key))))
      .then(() => self.clients.claim()),
  );
});

// Only the files of this build are answered from the cache; anything else goes to the network as usual. A page
// address that is not in the cache gets the app's page, so that the app opens offline too.
self.addEventListener('fetch', event => {
  const request = event.request;
  if (request.method !== 'GET' || new URL(request.url).origin !== self.location.origin) return;
  event.respondWith(
    caches.open(CACHE).then(async cache => {
      const cached = await cache.match(request.mode === 'navigate' ? PAGE : request.url);
      return cached || fetch(request);
    }),
  );
});
