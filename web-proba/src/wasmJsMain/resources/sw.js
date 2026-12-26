// Only shows notifications; it does not store the page for offline use.
addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(clients.matchAll({ type: 'window', includeUncontrolled: true })
    .then((pages) => (pages.length ? pages[0].focus() : clients.openWindow('./'))));
});
