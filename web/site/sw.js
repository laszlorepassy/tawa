// The service worker of Tawa on the web. It keeps the app's files in the browser, so the app starts without a network.
// This file is a template: web/build.gradle.kts (task siteWithServiceWorker) puts the cache name, which is made of the
// hash of the build's files, and the list of those files in place of the two markers below.
//
// A new version is installed in the background and waits. It takes over only when the page asks for it ('activate',
// sent after the user taps the offer in index.html); the page then reloads once.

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
