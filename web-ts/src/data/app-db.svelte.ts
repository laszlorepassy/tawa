// The one database of the page and what the screens read of it. Every change goes through `write`, which makes the
// live queries run again. There is no other state to keep in step.
import { localClock } from '../domain/dates';
import type { LocalDate } from '../domain/model';
import type { Db } from './db';
import { openSchema } from './schema';
import { openWorkerDb, startDatabaseWorker } from './worker-db';
import { notifyDataChanged } from './change-hooks';
import { takeDataLock, waitForDataLock } from './db-lock';

export type DbState = 'opening' | 'ready' | 'taken' | 'failed';

const state = $state({ status: 'opening' as DbState, revision: 0, minute: Date.now() });
let opened: Db | null = null;

/** Whether a page is waiting for the lock of the other one: only one such wait at a time. */
let waiting = false;

/** Opens the data, while this page holds its lock. `true` once it is open, so that the lock is kept. */
const openData = async (): Promise<boolean> => {
  waiting = false;
  if (opened) return true;
  try {
    const db = await openWorkerDb(startDatabaseWorker());
    await openSchema(db);
    opened = db;
    state.status = 'ready';
    setInterval(() => (state.minute = Date.now()), 15_000);
    document.addEventListener('visibilitychange', () => (state.minute = Date.now()));
    return true;
  } catch (failure) {
    console.error(failure);
    state.status = 'failed';
    return false;
  }
};

/**
 * Opens the data. When another page holds it, the status is 'taken' and the data opens by itself once that page lets go
 * (never two pages on the database at once). Also the way to retry after 'taken' or 'failed' (see `retryOpen`).
 */
export const openAppDb = async (): Promise<void> => {
  if (state.status !== 'ready') state.status = 'opening';
  const outcome = await takeDataLock(navigator.locks, openData);
  if (outcome === 'busy') {
    state.status = 'taken';
    if (navigator.locks && !waiting) {
      waiting = true;
      void waitForDataLock(navigator.locks, openData);
    }
  }
};

/** The button of 'taken' and 'failed': tries to open the data again. */
export const retryOpen = (): Promise<void> => (state.status === 'ready' ? Promise.resolve() : openAppDb());

export const dbStatus = (): DbState => state.status;

/** The open database, for the sync, which reads it in its own transactions. `null` until the page has it. */
export const openedDb = (): Db | null => opened;
/** The time, renewed now and then, and the day it is: both reactive. */
export const now = (): number => state.minute;
export const today = (): LocalDate => localClock(state.minute).date;

/** How many rows the connection has changed so far: tells whether a `write` wrote anything. */
const changes = async (db: Db): Promise<number> => Number((await db.exec('SELECT total_changes() AS n'))[0]?.n ?? 0);

/** Runs a change and then, if rows were written, lets every live query run again. */
export const write = async <T>(work: (db: Db) => Promise<T>): Promise<T> => {
  if (!opened) throw new Error('The database is not open');
  const before = await changes(opened);
  try {
    return await work(opened);
  } finally {
    if ((await changes(opened)) !== before) {
      state.revision++;
      notifyDataChanged();
    }
  }
};

/**
 * A query that follows the data: it runs again after every `write`, and when reactive values it reads before its first
 * `await` change. Call it while a component is being set up. `value` is `undefined` until the first answer.
 */
export const live = <T>(query: (db: Db) => Promise<T>): { readonly value: T | undefined } => {
  let value = $state.raw<T | undefined>(undefined);
  let latest = 0;
  $effect(() => {
    state.revision;
    if (state.status !== 'ready' || !opened) return;
    const call = ++latest;
    query(opened).then((result) => {
      if (call === latest) value = result;
    }, console.error);
  });
  return {
    get value() {
      return value;
    },
  };
};
