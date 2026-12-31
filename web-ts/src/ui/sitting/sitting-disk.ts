// Where a running sitting is kept in the browser, under the keys of BrowserSitting.kt: a reload or a restart of the
// browser goes on with it. The last sign of the page is kept beside it, so that a sitting whose page went away is
// recorded to its last sign and not to its full length. The storage is a parameter, so that the rules can be tested.
import { sittingAfterGap } from './timing';
import { parseSitting } from './sitting-settings';
import type { Sitting } from './sitting-types';

export const RUNNING_KEY = 'tawa.sitting-running';
export const INTERRUPTED_KEY = 'tawa.sitting-interrupted';
export const LAST_SIGN_KEY = 'tawa.sitting-last-sign';

export type SittingStorage = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;

/** Stores or removes one text; `false` when the browser has no room, and the sitting then lasts as the page does. */
const put = (storage: SittingStorage, key: string, value: string | null): boolean => {
  try {
    if (value === null) storage.removeItem(key);
    else storage.setItem(key, value);
    return true;
  } catch {
    return false;
  }
};

const get = (storage: SittingStorage, key: string): string | null => {
  try {
    return storage.getItem(key);
  } catch {
    return null;
  }
};

export const loadRunning = (storage: SittingStorage): Sitting | null => {
  const json = get(storage, RUNNING_KEY);
  return json === null ? null : parseSitting(json);
};

export const loadInterrupted = (storage: SittingStorage): Sitting | null => {
  const json = get(storage, INTERRUPTED_KEY);
  return json === null ? null : parseSitting(json);
};

/**
 * Keeps the running sitting, with a sign of the page at [now]; `null` removes it and its sign. A sitting that starts is
 * signed at once, so that a sign of an earlier sitting is never taken for the last one of this one.
 */
export const saveRunning = (storage: SittingStorage, sitting: Sitting | null, now: number): boolean => {
  if (sitting === null) {
    const removed = put(storage, RUNNING_KEY, null);
    put(storage, LAST_SIGN_KEY, null);
    return removed;
  }
  const saved = put(storage, RUNNING_KEY, JSON.stringify(sitting));
  put(storage, LAST_SIGN_KEY, String(now));
  return saved;
};

/** Keeps the sign of the page while a sitting runs: called every few seconds, and when the page is hidden. */
export const signAlive = (storage: SittingStorage, now: number): void => {
  if (get(storage, RUNNING_KEY) !== null) put(storage, LAST_SIGN_KEY, String(now));
};

/** A sitting stopped early, kept until it is recorded; `null` removes it. */
export const saveInterrupted = (storage: SittingStorage, sitting: Sitting | null): boolean =>
  put(storage, INTERRUPTED_KEY, sitting === null ? null : JSON.stringify(sitting));

/**
 * Called when the app starts: a sitting that was running when its page went away is moved to the interrupted ones,
 * with the minutes sat up to its last sign. A reload or a quick reopen goes on with it (see `sittingAfterGap`).
 */
export const recoverAbandonedSitting = (storage: SittingStorage, now: number): void => {
  const running = loadRunning(storage);
  const lastSign = get(storage, LAST_SIGN_KEY);
  if (running === null || lastSign === null || Number.isNaN(Number(lastSign))) return;
  const outcome = sittingAfterGap(running, Number(lastSign), now);
  if (outcome.kind !== 'endedAtLastSign') return;
  put(storage, RUNNING_KEY, null);
  put(storage, LAST_SIGN_KEY, null);
  if (outcome.kept !== null) saveInterrupted(storage, outcome.kept);
};

/**
 * Whether [a] and [b] are the same sitting, as Kotlin's `==` on a Sitting: the same start, end, practice and length. A
 * sitting that started meanwhile is never the same one.
 */
export const isSameSitting = (a: Sitting, b: Sitting): boolean =>
  a.startAt === b.startAt && a.endAt === b.endAt && a.practiceId === b.practiceId && a.minutes === b.minutes && a.interrupted === b.interrupted;

/**
 * Removes the running sitting only while it is still [sitting]: recording one that has ended must not delete a sitting
 * started while it was being recorded (SittingStore.settle compares the same way). Returns whether it was removed.
 */
export const clearRunningIf = (storage: SittingStorage, sitting: Sitting, now: number): boolean => {
  const current = loadRunning(storage);
  if (current === null || !isSameSitting(current, sitting)) return false;
  return saveRunning(storage, null, now);
};

/** Removes the stopped sitting only while it is still [sitting] (see [clearRunningIf]). */
export const clearInterruptedIf = (storage: SittingStorage, sitting: Sitting): void => {
  const current = loadInterrupted(storage);
  if (current !== null && isSameSitting(current, sitting)) saveInterrupted(storage, null);
};
