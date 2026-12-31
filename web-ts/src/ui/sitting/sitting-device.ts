// What a running sitting needs of the device: the screen kept on (WebSignals.kt WakeWhileSitting) and a timer that keeps
// running in a hidden tab (WorkerTimer.kt). The browser drops a wake lock when the page is hidden, so it is asked for
// again when the page is shown, for as long as the sitting is kept on.

let wanted = false;
let sentinel: WakeLockSentinel | null = null;
let listening = false;

const request = (): void => {
  if (!wanted || sentinel !== null || typeof navigator === 'undefined' || !navigator.wakeLock) return;
  if (document.visibilityState !== 'visible') return;
  navigator.wakeLock.request('screen').then(
    (lock) => {
      if (wanted && sentinel === null) {
        sentinel = lock;
        lock.addEventListener('release', () => {
          if (sentinel === lock) sentinel = null;
        });
      } else {
        lock.release().catch(() => {});
      }
    },
    () => {},
  );
};

/** Keeps the screen on while [on]; without a wake lock on the device, nothing happens. */
export const keepScreenOnForSitting = (on: boolean): void => {
  wanted = on;
  if (!on) {
    const lock = sentinel;
    sentinel = null;
    lock?.release().catch(() => {});
    return;
  }
  if (!listening && typeof document !== 'undefined') {
    listening = true;
    document.addEventListener('visibilitychange', request);
  }
  request();
};

type Waiting = { resolve: () => void; fallback: ReturnType<typeof setTimeout> };

let worker: Worker | null | undefined;
let nextId = 0;
const waiting = new Map<number, Waiting>();

const finish = (id: number): void => {
  const entry = waiting.get(id);
  if (!entry) return;
  waiting.delete(id);
  clearTimeout(entry.fallback);
  entry.resolve();
};

const getWorker = (): Worker | null => {
  if (worker !== undefined) return worker;
  try {
    const source = 'onmessage = (e) => setTimeout(() => postMessage(e.data.id), e.data.ms);';
    const url = URL.createObjectURL(new Blob([source], { type: 'text/javascript' }));
    const made = new Worker(url);
    made.onmessage = (event: MessageEvent<number>) => finish(event.data);
    // A worker the page may not run: the waits fall back to the page's own timers.
    made.onerror = () => {
      worker = null;
    };
    worker = made;
  } catch {
    worker = null;
  }
  return worker;
};

/**
 * Waits [millis], in a worker where one can run: a worker's timer is not slowed in a hidden tab as the page's own is,
 * so the end of a sitting is not late there. The caller looks at the clock after each wait, so a late wait only delays
 * the look, never the answer.
 */
export const sleepInBackground = (millis: number): Promise<void> =>
  new Promise((resolve) => {
    const id = ++nextId;
    // Where the worker never answers, the page's own timer ends the wait all the same.
    const fallback = setTimeout(() => finish(id), millis + 1000);
    waiting.set(id, { resolve, fallback });
    const made = getWorker();
    if (!made) {
      setTimeout(() => finish(id), millis);
      return;
    }
    made.postMessage({ id, ms: millis });
  });
