// The one-page lock of the database: only one page (tab) holds the data at a time, under the same lock name as the
// Kotlin app's. A page that finds it taken can wait for it, and opens the data once the other page lets go. Plain
// TypeScript, so that a test can run it with a lock manager of its own.

/** The name of the lock, shared with the Kotlin app so that the two keep apart too. */
export const DATA_LOCK = 'tawa-data';

/** The part of the Web Locks API this needs (`navigator.locks`). */
export interface LockSource {
  request(name: string, options: { ifAvailable?: boolean }, callback: (lock: unknown) => unknown): Promise<unknown>;
}

/**
 * Runs [run] while this page holds the lock; the lock is kept for as long as [run] reports the data open. `'free'` when the lock was got at once
 * (the run has started); `'busy'` when another page holds it, and nothing has run. Without a lock source (no Web Locks)
 * the page is alone, so [run] runs at once.
 */
export const takeDataLock = (locks: LockSource | undefined, run: () => Promise<boolean>): Promise<'free' | 'busy'> => {
  if (!locks) return run().then(() => 'free' as const);
  return new Promise((resolve, reject) => {
    locks
      .request(DATA_LOCK, { ifAvailable: true }, (lock) => {
        if (!lock) {
          resolve('busy');
          return undefined;
        }
        resolve('free');
        return holdWhile(run);
      })
      .catch(reject);
  });
};

/**
 * Waits for the lock, and runs [run] once it is got; the lock is kept while the run lasts. Resolves when the lock was
 * given and [run] has started, or rejects if the lock cannot be asked for.
 */
export const waitForDataLock = (locks: LockSource, run: () => Promise<boolean>): Promise<void> =>
  locks.request(DATA_LOCK, {}, (lock) => (lock ? holdWhile(run) : undefined)).then(() => undefined);

/**
 * Runs [run], which says whether the data is open. If it is, the lock is kept for good (the lock callback does not end
 * until the page goes away); if not, the lock is let go at once.
 */
const holdWhile = (run: () => Promise<boolean>): Promise<void> =>
  run().then((open) => (open ? new Promise<void>(() => {}) : undefined));
