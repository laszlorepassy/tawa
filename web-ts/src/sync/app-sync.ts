// The sync of the web app: the relay in the browser (a WebSocket), the settings and the database of the page, and the
// one Sync that keeps them in step (WebSync.kt, SyncModule.kt). Not used by the tests, which run the Sync on a relay in
// memory and a database in node.
import type { Db } from '../data/db';
import type { Env } from '../data/planner';
import { findPreset } from '../data/presets';
import { noteMalaRecords } from '../data/mala-log';
import { getBoolean, getString, setBoolean, setString } from '../data/settings';
import { onDataChanged } from '../data/change-hooks';
import { TIMING, cancelled } from './async';
import { PairingStore } from './pairing-store';
import { Relay, type RelayTransport } from './relay';
import { browserRtc } from './rtc-browser';
import { SyncLog, type LogStorage } from './sync-log';
import { Sync } from './sync';
import { SyncTables } from './sync-tables';

/** Where the relay runs: the `tawa.syncRelay` of gradle.properties. */
export const RELAY_URL = 'wss://tawa-sync.repassylaszlo.hu';

/** The settings are the storage of the pairing, the prayers and the log, as the Kotlin app keeps them. */
const settings = { getString, getBoolean, setString, setBoolean };
const LOG_KEY = 'sync_log';
const logStorage: LogStorage = {
  read: () => getString(LOG_KEY),
  write: (text) => setString(LOG_KEY, text),
};

/**
 * A WebSocket to [url], with binary frames as the relay sends them. Rejects if the socket cannot be opened. Once [signal]
 * is aborted the socket is closed at once, also one that opens after that.
 */
export const webSocketTransport: RelayTransport = (url, handlers, signal) =>
  new Promise((resolve, reject) => {
    if (signal?.aborted) return reject(cancelled());
    const socket = new WebSocket(url);
    socket.binaryType = 'arraybuffer';
    let isOpen = false;
    let isGivenUp = false;
    let isClosing = false;
    const onAbort = () => {
      isGivenUp = true;
      if (!isOpen) {
        isClosing = true;
        socket.close(1000, '');
      }
      reject(cancelled());
    };
    signal?.addEventListener('abort', onAbort, { once: true });
    socket.onopen = () => {
      if (isGivenUp) {
        if (!isClosing) socket.close(1000, '');
        return;
      }
      isOpen = true;
      signal?.removeEventListener('abort', onAbort);
      resolve({
        sendText: (text) => socket.send(text),
        sendBinary: (bytes) => socket.send(bytes),
        close: (code, reason) => socket.close(code, reason),
      });
    };
    socket.onmessage = (event: MessageEvent<unknown>) => {
      if (typeof event.data === 'string') handlers.text(event.data);
      else if (event.data instanceof ArrayBuffer) handlers.binary(new Uint8Array(event.data));
    };
    socket.onclose = (event: CloseEvent) => {
      signal?.removeEventListener('abort', onAbort);
      if (isOpen) handlers.closed(event.code, event.reason);
      else reject(new Error(`The relay closed the connection (${event.code})`));
    };
  });

export interface AppSyncOptions {
  db: Db;
  /** The page's writes: the same as `write` of app-db.svelte.ts, so that the page hears of what the sync changes. */
  write<T>(work: (db: Db) => Promise<T>): Promise<T>;
  /** The planner's environment: alarms and the clock. */
  env: Env;
  /** Overrides [RELAY_URL], for a copy of the relay. */
  relayUrl?: string;
}

let current: Sync | null = null;

/** Makes the sync of the page. Keep one: [syncNow] works with the one made last. */
export const createAppSync = (options: AppSyncOptions): Sync => {
  const sync = new Sync({
    relay: new Relay({ url: options.relayUrl ?? RELAY_URL }, webSocketTransport, TIMING),
    pairings: new PairingStore(settings),
    tables: new SyncTables({
      db: options.db,
      write: options.write,
      env: options.env,
      findPreset,
      prayers: settings,
      malaLog: { add: noteMalaRecords },
      now: () => Date.now(),
    }),
    log: new SyncLog(logStorage, () => Date.now()),
    timing: TIMING,
    onDataChanged,
    rtc: browserRtc(),
  });
  current = sync;
  return sync;
};

/**
 * One quick exchange with the relay and the devices that are there, now: what the page calls when it is about to be
 * hidden, so that a change made just before is not left behind. Does nothing without a code, or while a sync runs.
 */
export const syncNow = async (): Promise<void> => {
  await current?.once();
};
