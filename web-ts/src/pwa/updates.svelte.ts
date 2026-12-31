// The service worker of the page: it is registered on the production build only, and a new version found while the page is open
// waits until the user takes it from the offer; one already waiting at a page load is taken at once. Taking it sends 'activate' (the released worker's message), and the page reloads once when the
// new worker takes control. A first install, with no page controlled before, does not reload.
import { isLookDue, LOOK_PERIOD_MS } from './notice-rules';

/** The waiting new version, while the offer is to be shown. */
export const updates = $state<{ waiting: ServiceWorker | null }>({ waiting: null });

/** Looks for a new version now. One that is found is offered, as any other. */
export const lookForUpdate = async (): Promise<'LATEST' | 'NEWER' | 'FAILED'> => {
  try {
    const registration = await navigator.serviceWorker.getRegistration();
    if (!registration) return 'FAILED';
    await registration.update();
    const found = registration.installing;
    if (found) {
      await new Promise<void>((resolve) => {
        const check = () => found.state !== 'installing' && resolve();
        found.addEventListener('statechange', check);
        check();
      });
    }
    if (!registration.waiting) return 'LATEST';
    updates.waiting = registration.waiting;
    return 'NEWER';
  } catch {
    return 'FAILED';
  }
};

/** Lets the waiting version take over; the page reloads when it does. */
export const takeUpdate = (): void => {
  updates.waiting?.postMessage('activate');
};

const offer = (worker: ServiceWorker): void => {
  updates.waiting = worker;
};

/** A version that was already waiting when the page opened is taken at once, as the released app does. If that was done less
 * than a minute ago it is only offered, so that a worker which does not take over cannot reload the page again and again. */
const takeOverAtOnce = (worker: ServiceWorker): void => {
  const last = Number(sessionStorage.getItem('tawa.takeOverAt') ?? 0);
  if (Date.now() - last < 60 * 1000) {
    offer(worker);
    return;
  }
  sessionStorage.setItem('tawa.takeOverAt', String(Date.now()));
  worker.postMessage('activate');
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
        if (registration.waiting && hadController) takeOverAtOnce(registration.waiting);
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
