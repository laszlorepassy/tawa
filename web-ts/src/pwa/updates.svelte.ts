// The service worker of the page: it is registered on the production build only. A new version found while the page is open
// takes over by itself once the app is in the background with nothing going on (update-rules.ts), and one already waiting
// at a page load is taken at once; nothing is said of it. Taking it sends 'activate' (the released worker's message), and
// the page reloads once when the new worker takes control. A first install, with no page controlled before, does not reload.
import { isLookDue, LOOK_PERIOD_MS } from './notice-rules';
import { isOnlyOpenTab, onControllerChange } from './update-rules';
import { wasMoved } from '../data/handover';

/** The new version that waits to take over. */
const updates: { waiting: ServiceWorker | null } = { waiting: null };

/** Left for the page that is loaded by a quiet update, which goes on where this one was. */
const QUIET_KEY = 'tawa.quietUpdate';
let quiet = false;
let isQuiet: () => boolean = () => false;
/** This tab has asked for the takeover itself: its reload, when the new worker takes control, is not one it waits for. */
let asked = false;
/** Another tab took the takeover; this one reloads when it may, not before. */
let waitingReload = false;
let reloading = false;

/** Every open tab of the app holds this lock (shared) for as long as it is open. */
const OPEN_TAB_LOCK = 'tawa-open-tab';

export const holdOpenTab = (): void => {
  void navigator.locks?.request(OPEN_TAB_LOCK, { mode: 'shared' }, () => new Promise<void>(() => {})).catch(() => {});
};

/** Whether no other tab of the app is open. Without the Web Locks API there is no telling, and the page acts as alone. */
const isAloneInApp = async (): Promise<boolean> => {
  // A tab that has handed the data over never brings a new version in: it would reload the page that is in use.
  if (wasMoved(sessionStorage)) return false;
  if (!navigator.locks) return true;
  try {
    const snapshot = await navigator.locks.query();
    return isOnlyOpenTab((snapshot.held ?? []).filter((lock) => lock.name === OPEN_TAB_LOCK).length);
  } catch {
    return true;
  }
};

/** Whether this load is a quiet update's; true once. */
export const takeQuietReload = (): boolean => {
  const found = sessionStorage.getItem(QUIET_KEY) !== null;
  sessionStorage.removeItem(QUIET_KEY);
  return found;
};

/** Looks for a new version now. One that is found waits, as any other. */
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
  if (!updates.waiting) return;
  asked = true;
  updates.waiting.postMessage('activate');
};

/** Takes the waiting version quietly, when the page may be reloaded now and no other tab of the app is open: a second tab
 * taking it would reload this one in the middle of its work. */
const takeQuietly = async (): Promise<void> => {
  const worker = updates.waiting;
  if (!worker || !isQuiet()) return;
  if (!(await isAloneInApp()) || updates.waiting !== worker) return;
  updates.waiting = null;
  quiet = true;
  asked = true;
  worker.postMessage('activate');
};

const keep = (worker: ServiceWorker): void => {
  updates.waiting = worker;
  void takeQuietly();
};

/** A version that was already waiting when the page opened is taken at once, as the released app does, when this is the only
 * tab of the app. If that was done less than a minute ago it only waits, so that a worker which does not take over cannot
 * reload the page again and again. */
const takeOverAtOnce = async (worker: ServiceWorker): Promise<void> => {
  const last = Number(sessionStorage.getItem('tawa.takeOverAt') ?? 0);
  if (Date.now() - last < 60 * 1000 || !(await isAloneInApp())) {
    keep(worker);
    return;
  }
  sessionStorage.setItem('tawa.takeOverAt', String(Date.now()));
  asked = true;
  worker.postMessage('activate');
};

/** Reloads the page now, after a takeover. A quiet one leaves its mark for the page that is loaded. */
const reloadNow = (): void => {
  reloading = true;
  if (quiet) sessionStorage.setItem(QUIET_KEY, '1');
  location.reload();
};

/** A takeover this page did not ask for waits here until the page may be reloaded quietly; then it is a quiet reload. */
const reloadWhenSafe = (): void => {
  if (!waitingReload || reloading || !isQuiet()) return;
  quiet = true;
  reloadNow();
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

/** [mayUpdate] says whether the page may be reloaded now without anyone noticing. */
export const registerServiceWorker = (mayUpdate: () => boolean): void => {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return;
  const container = navigator.serviceWorker;
  const hadController = container.controller !== null;
  isQuiet = mayUpdate;
  if (!wasMoved(sessionStorage)) holdOpenTab();
  document.addEventListener('visibilitychange', () => {
    void takeQuietly();
    reloadWhenSafe();
  });
  // A waiting version that could not be taken while another tab was open is looked at again now and then.
  setInterval(() => {
    void takeQuietly();
    reloadWhenSafe();
  }, 30 * 1000);
  container.addEventListener('controllerchange', () => {
    if (!hadController || reloading) return;
    if (onControllerChange(asked, isQuiet()) === 'reload') {
      if (!asked) quiet = true;
      reloadNow();
    } else {
      waitingReload = true;
    }
  });

  const register = (): void => {
    container
      .register('sw.js')
      .then((registration) => {
        if (registration.waiting && hadController) void takeOverAtOnce(registration.waiting);
        lookNowAndThen(registration);
        const watch = (worker: ServiceWorker): void =>
          worker.addEventListener('statechange', () => {
            if (worker.state === 'installed' && container.controller) keep(worker);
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
