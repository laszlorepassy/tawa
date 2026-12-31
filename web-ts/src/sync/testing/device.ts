// A device for the tests: its own database (in node), its own settings and log, and its own Sync on the fake relay.
import { openNodeDb } from '../../data/node-db';
import { openSchema } from '../../data/schema';
import type { Db } from '../../data/db';
import type { Env } from '../../data/planner';
import { findPreset } from '../../data/presets';
import { TIMING, type Timing } from '../async';
import { PairingStore, type PairingStorage } from '../pairing-store';
import { Relay } from '../relay';
import { Sync } from '../sync';
import { sameState } from '../sync-tables';
import { SyncLog, type LogStorage } from '../sync-log';
import { SyncTables } from '../sync-tables';
import type { FakeRelay } from './fake-relay';
import type { RtcFactory } from '../rtc';

/** The Timing the tests run with: the same steps, scaled down so that a test takes a second or two. */
export const TEST_TIMING: Timing = {
  ...TIMING,
  changePause: 2,
  quietTime: 15,
  sendGap: 2,
  checkEvery: 150,
  retryAfter: [10, 20, 40],
  flushLimit: 400,
  onceLimit: 400,
  peerWait: 150,
  answerWait: 200,
  inviteLimit: 400,
  closeWait: 20,
  keepAlive: 10_000,
};

/** A store of text and truth values, which the settings are in the app. */
export class MemoryStore implements PairingStorage, LogStorage {
  private readonly values = new Map<string, string | boolean>();
  getString(key: string): string | null {
    const value = this.values.get(key);
    return typeof value === 'string' ? value : null;
  }
  getBoolean(key: string): boolean | null {
    const value = this.values.get(key);
    return typeof value === 'boolean' ? value : null;
  }
  setString(key: string, value: string | null): void {
    if (value === null) this.values.delete(key);
    else this.values.set(key, value);
  }
  setBoolean(key: string, value: boolean | null): void {
    if (value === null) this.values.delete(key);
    else this.values.set(key, value);
  }
  read(): string | null {
    return this.getString('sync_log');
  }
  write(text: string | null): void {
    this.setString('sync_log', text);
  }
}

export interface TestDevice {
  name: string;
  db: Db;
  env: Env;
  tables: SyncTables;
  sync: Sync;
  pairings: PairingStore;
  log: SyncLog;
  store: MemoryStore;
  /** Tells the sync that the data changed, as the page does after a write. */
  changed(): void;
  /** Moves the clock on by a moment, so that changes made one after another are told apart. */
  pass(): void;
}

/** One clock for all devices, as in the app tests: no two things happen at the same moment. */
export interface Clock {
  now: number;
}

export const newClock = (): Clock => ({ now: Date.UTC(2026, 11, 1, 7, 0, 0) });

/** Makes a device with its own database, which is empty and has the schema. */
export const createDevice = async (
  name: string,
  relay: FakeRelay,
  clock: Clock = newClock(),
  timing: Timing = TEST_TIMING,
  rtc: RtcFactory | null = null,
): Promise<TestDevice> => {
  const db = openNodeDb();
  await openSchema(db);
  const env: Env = { alarms: { schedule: async () => true, cancel: async () => {} }, now: () => clock.now };
  const store = new MemoryStore();
  const pairings = new PairingStore(store);
  const log = new SyncLog(store, () => clock.now);
  const listeners = new Set<() => void>();
  const tables = new SyncTables({
    db,
    write: (work) => work(db),
    env,
    findPreset,
    prayers: store,
    malaLog: { add: () => {} },
    now: () => clock.now,
  });
  const sync = new Sync({
    relay: new Relay({ url: 'wss://fake.relay' }, relay.transport, timing),
    pairings,
    tables,
    log,
    timing,
    onDataChanged: (listener) => {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    rtc,
  });
  return {
    name,
    db,
    env,
    tables,
    sync,
    pairings,
    log,
    store,
    changed: () => listeners.forEach((listener) => listener()),
    pass: () => {
      clock.now += 7_000;
    },
  };
};

/** As over the relay: all say what they have, and answer until they know the same. */
export const meet = async (devices: TestDevice[]): Promise<void> => {
  for (let turn = 0; ; turn++) {
    const said = await Promise.all(devices.map((d) => d.tables.read(d.name)));
    const first = said[0]!;
    if (said.every((s) => sameState(s, first))) return;
    if (turn >= 6) throw new Error("They do not come to an agreement");
    for (const state of said) {
      for (const d of devices) await d.tables.receive(state, d.name);
    }
  }
};
