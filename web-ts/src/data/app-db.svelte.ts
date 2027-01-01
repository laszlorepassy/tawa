// The one database of the page and what the screens read of it. Every change goes through `write`, which makes the
// live queries run again. There is no other state to keep in step.
import { localClock } from '../domain/dates';
import type { LocalDate } from '../domain/model';
import type { Db } from './db';
import { openSchema } from './schema';
import { openWorkerDb, startDatabaseWorker } from './worker-db';
import { notifyDataChanged } from './change-hooks';
import { takeDataLock, waitForDataLock } from './db-lock';
import { askToTakeOver, clearMoved, HANDOVER_CHANNEL, listenForTakeOver, wasMoved } from './handover';
import { holdOpenTab } from '../pwa/updates.svelte';

/** 'moved': a newer page has the data, and this one rests. 'taken': another page holds it and does not answer. */
export type DbState = 'opening' | 'ready' | 'taken' | 'moved' | 'failed';

const state = $state({ status: 'opening' as DbState, revision: 0, minute: Date.now() });
let opened: Db | null = null;

/** Whether a page is waiting for the lock of the other one: only one such wait at a time. */
let waiting = false;

/** How long the other page has to hand the data over, before it is said that it holds it. */
const HANDOVER_MS = 3000;
const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel(HANDOVER_CHANNEL);
if (channel) listenForTakeOver(channel, () => opened !== null, sessionStorage, () => location.reload());
/** Whether the data was asked from another page: its files may take a moment to be let go. */
let asked = false;

const openDatabase = async (): Promise<Db> => {
  for (let tries = asked ? 10 : 1; ; tries--) {
    const worker = startDatabaseWorker();
    try {
      const db = await openWorkerDb(worker);
      await openSchema(db);
      return db;
    } catch (failure) {
      worker.terminate();
      if (tries <= 1) throw failure;
      await new Promise((resolve) => setTimeout(resolve, 300));
    }
  }
};

/** Opens the data, while this page holds its lock. `true` once it is open, so that the lock is kept. */
const openData = async (): Promise<boolean> => {
  waiting = false;
  if (opened) return true;
  try {
    const db = await openDatabase();
    if (wasMoved(sessionStorage)) {
      // The page that had the data is gone: this one is in use again.
      clearMoved(sessionStorage);
      holdOpenTab();
    }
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
  if (outcome !== 'busy') return;
  // A page that has handed the data over neither asks for it nor waits: the next newer page must be first in line.
  if (wasMoved(sessionStorage)) {
    state.status = 'moved';
    return;
  }
  if (navigator.locks && !waiting) {
    waiting = true;
    void waitForDataLock(navigator.locks, openData);
  }
  if (!channel) {
    state.status = 'taken';
    return;
  }
  asked = true;
  askToTakeOver(channel);
  setTimeout(() => {
    if (state.status === 'opening') state.status = 'taken';
  }, HANDOVER_MS);
};

/** The button of 'taken' and 'failed': tries to open the data again. */
export const retryOpen = (): Promise<void> => (state.status === 'ready' ? Promise.resolve() : openAppDb());

/** The button of 'moved': a fresh start of this page, which takes the data over. */
export const useHere = (): void => {
  clearMoved(sessionStorage);
  location.reload();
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
