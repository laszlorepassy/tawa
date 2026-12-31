// The one database of the page and what the screens read of it. Every change goes through `write`, which makes the
// live queries run again. There is no other state to keep in step.
import { localClock } from '../domain/dates';
import type { LocalDate } from '../domain/model';
import type { Db } from './db';
import { openSchema } from './schema';
import { openWorkerDb, startDatabaseWorker } from './worker-db';
import { notifyDataChanged } from './change-hooks';

export type DbState = 'opening' | 'ready' | 'taken' | 'failed';

const state = $state({ status: 'opening' as DbState, revision: 0, minute: Date.now() });
let opened: Db | null = null;

/** One page at a time may hold the file; the same lock name as the Kotlin app's, so that the two keep apart too. */
const takeLock = (): Promise<boolean> =>
  navigator.locks
    ? new Promise((resolve) => {
        navigator.locks.request('tawa-data', { ifAvailable: true }, (lock) => {
          resolve(lock !== null);
          return lock ? new Promise(() => {}) : undefined;
        });
      })
    : Promise.resolve(true);

export const openAppDb = async (): Promise<void> => {
  try {
    if (!(await takeLock())) {
      state.status = 'taken';
      return;
    }
    const db = await openWorkerDb(startDatabaseWorker());
    await openSchema(db);
    opened = db;
    state.status = 'ready';
    setInterval(() => (state.minute = Date.now()), 15_000);
    document.addEventListener('visibilitychange', () => (state.minute = Date.now()));
  } catch (failure) {
    console.error(failure);
    state.status = 'failed';
  }
};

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
