// The service worker of the page: it is registered on the production build only, and a new version waits until the user
// takes it from the offer. Taking it sends 'activate' (the released worker's message), and the page reloads once when the
// new worker takes control. A first install, with no page controlled before, does not reload.
import { isLookDue, LOOK_PERIOD_MS } from './notice-rules';

/** The waiting new version, while the offer is to be shown. */
export const updates = $state<{ waiting: ServiceWorker | null }>({ waiting: null });

/** Lets the waiting version take over; the page reloads when it does. */
export const takeUpdate = (): void => {
  updates.waiting?.postMessage('activate');
};

const offer = (worker: ServiceWorker): void => {
  updates.waiting = worker;
};

/** The browser looks for a new version only when the page is opened, and an app may stay open for days: so it is asked for
 * every two hours, and when the page comes to the front after that long. */
const lookNowAndThen = (registration: ServiceWorkerRegistration): void => {
  let lastLook = Date.now();
  const look = (): void => {
    if (!isLookDue(lastLook, Date.now(), LOOK_PERIOD_MS)) return;
    lastLook = Date.now();
    // Without a network it tries again when it is next due.
    registration.update().catch(() => {});
  };
  setInterval(look, 60 * 1000);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') look();
  });
};

export const registerServiceWorker = (): void => {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return;
  const container = navigator.serviceWorker;
  const hadController = container.controller !== null;
  let reloading = false;
  container.addEventListener('controllerchange', () => {
    if (hadController && !reloading) {
      reloading = true;
      location.reload();
    }
  });

  const register = (): void => {
    container
      .register('sw.js')
      .then((registration) => {
        if (registration.waiting && hadController) offer(registration.waiting);
        lookNowAndThen(registration);
        const watch = (worker: ServiceWorker): void =>
          worker.addEventListener('statechange', () => {
            if (worker.state === 'installed' && container.controller) offer(worker);
          });
        // The page's files are large and the load event waits for them: a new version may already be installing.
        if (registration.installing) watch(registration.installing);
        registration.addEventListener('updatefound', () => {
          if (registration.installing) watch(registration.installing);
        });
      })
      .catch(() => {
        // Without the worker the app still works, only it cannot start offline.
      });
  };
  if (document.readyState === 'complete') register();
  else window.addEventListener('load', register);
};
