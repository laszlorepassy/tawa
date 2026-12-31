// The stored formats of a sitting (what the Kotlin web app wrote under the same keys), the setups read from the settings,
// and the recovery of a sitting whose page went away.
import { beforeEach, describe, expect, it } from 'vitest';
import {
  LAST_SIGN_KEY,
  RUNNING_KEY,
  loadInterrupted,
  loadRunning,
  recoverAbandonedSitting,
  saveRunning,
  signAlive,
  type SittingStorage,
} from './sitting-disk';
import { parseChoices, parseOwnSetups, parseSitting, setupFor } from './sitting-settings';
import { DEFAULT_SETUP, type Sitting } from './sitting-types';

class MemoryStorage implements SittingStorage {
  private values = new Map<string, string>();
  getItem(key: string): string | null {
    return this.values.get(key) ?? null;
  }
  setItem(key: string, value: string): void {
    this.values.set(key, value);
  }
  removeItem(key: string): void {
    this.values.delete(key);
  }
  has(key: string): boolean {
    return this.values.has(key);
  }
}

const MINUTE = 60_000;
const START = 1_000_000_000;

const sitting = (overrides: Partial<Sitting> = {}): Sitting => ({
  endAt: START + 25 * MINUTE,
  startAt: START,
  boot: 0,
  minutes: 25,
  date: '2026-12-27',
  startMinute: 600,
  name: 'Morning',
  slot: null,
  interrupted: false,
  marks: [START + 12 * MINUTE],
  practiceId: 3,
  setup: DEFAULT_SETUP,
  isFree: false,
  pausedAt: null,
  pausedLeft: null,
  ...overrides,
});

describe('a running sitting in the browser storage', () => {
  let store: MemoryStorage;
  beforeEach(() => {
    store = new MemoryStorage();
  });

  it('is kept with a sign of the page, and read back as it was', () => {
    const running = sitting();
    saveRunning(store, running, START);
    expect(store.getItem(LAST_SIGN_KEY)).toBe(String(START));
    expect(loadRunning(store)).toEqual(running);
  });

  it('is removed with its sign when it ends', () => {
    saveRunning(store, sitting(), START);
    saveRunning(store, null, START + MINUTE);
    expect(store.has(RUNNING_KEY)).toBe(false);
    expect(store.has(LAST_SIGN_KEY)).toBe(false);
  });

  it('gets a new sign while it is alive, and none without a sitting', () => {
    saveRunning(store, sitting(), START);
    signAlive(store, START + 5 * MINUTE);
    expect(store.getItem(LAST_SIGN_KEY)).toBe(String(START + 5 * MINUTE));
    const empty = new MemoryStorage();
    signAlive(empty, START);
    expect(empty.has(LAST_SIGN_KEY)).toBe(false);
  });

  it('a reload within the grace goes on as it was', () => {
    saveRunning(store, sitting(), START + 10 * MINUTE);
    recoverAbandonedSitting(store, START + 11 * MINUTE);
    expect(loadRunning(store)).not.toBeNull();
    expect(loadInterrupted(store)).toBeNull();
  });

  it('a page gone for longer is recorded to its last sign, as stopped', () => {
    saveRunning(store, sitting(), START);
    signAlive(store, START + 10 * MINUTE + 30_000);
    recoverAbandonedSitting(store, START + 20 * MINUTE);
    expect(loadRunning(store)).toBeNull();
    expect(store.has(LAST_SIGN_KEY)).toBe(false);
    expect(loadInterrupted(store)).toEqual(sitting({ minutes: 10, interrupted: true }));
  });

  it('one whose end passed while the page was gone is kept with its full length, to be asked about', () => {
    saveRunning(store, sitting(), START);
    recoverAbandonedSitting(store, START + 24 * 60 * MINUTE);
    expect(loadInterrupted(store)).toEqual(sitting({ minutes: 1, interrupted: true, fullMinutes: sitting().minutes }));
  });

  it('a sitting without a sign is left alone', () => {
    store.setItem(RUNNING_KEY, JSON.stringify(sitting()));
    recoverAbandonedSitting(store, START + 60 * MINUTE);
    expect(loadRunning(store)).not.toBeNull();
  });
});

describe('the stored sitting format', () => {
  it('reads a sitting the Kotlin app wrote, with the fields it left out', () => {
    const parsed = parseSitting(
      JSON.stringify({ endAt: START + 25 * MINUTE, boot: 0, minutes: 25, date: '2026-12-27', startMinute: 600, name: null }),
    );
    expect(parsed).toMatchObject({ endAt: START + 25 * MINUTE, minutes: 25, interrupted: false, marks: [], isFree: false });
    expect(parsed?.setup).toEqual(DEFAULT_SETUP);
    expect(parsed?.startAt).toBe(START);
  });

  it('is none for what cannot be read as a sitting', () => {
    expect(parseSitting('not json')).toBeNull();
    expect(parseSitting('{"minutes": 5}')).toBeNull();
    expect(parseSitting('[]')).toBeNull();
  });

  it('keeps a paused sitting as paused', () => {
    const paused = sitting({ pausedAt: START + MINUTE, pausedLeft: 24 * MINUTE });
    expect(parseSitting(JSON.stringify(paused))).toEqual(paused);
  });
});

describe('the setups of the settings', () => {
  it('reads the choices the settings hold, leaving out what is not of their kind', () => {
    expect(
      parseChoices({ minutes: 10, signal: 'VIBRATION', startSound: 'GONG', intervalGong: 'EVERY_10', opening: true, dedication: 'yes' }),
    ).toEqual({ minutes: 10, startSound: 'GONG', intervalGong: 'EVERY_10', opening: true });
    expect(parseChoices('nothing')).toEqual({});
    expect(parseChoices({ startSound: 'LOUD', intervalSound: 'NONE' })).toEqual({});
    expect(parseChoices({ endSound: 'NONE', intervalSound: 'GONG' })).toEqual({ endSound: 'NONE', intervalSound: 'GONG' });
  });

  it('reads the setups by key, and none of a text that is not JSON', () => {
    expect(parseOwnSetups('{"free":{"minutes":15}}')).toEqual({ free: { minutes: 15 } });
    expect(parseOwnSetups('{broken')).toEqual({});
    expect(parseOwnSetups(null)).toEqual({});
  });

  it('a practice takes its own choices over the general setup, and the free timer its own', () => {
    const general = { ...DEFAULT_SETUP, opening: true };
    const own = { 'created-at': { dedication: true, opening: false } };
    expect(setupFor('created-at', general, own)).toEqual({ ...general, dedication: true, opening: false });
    expect(setupFor(null, general, own)).toEqual(general);
    expect(setupFor('other', general, own)).toEqual(general);
  });
});
