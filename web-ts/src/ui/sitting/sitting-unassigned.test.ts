// The sittings whose practice was deleted are kept under tawa.sitting-unassigned, as the list the released app wrote.
import { describe, expect, it } from 'vitest';
import type { SittingStorage } from './sitting-disk';
import { UNASSIGNED_KEY, loadUnassigned, saveUnassigned } from './sitting-unassigned';
import { DEFAULT_SETUP, type Sitting } from './sitting-types';

class MemoryStorage implements SittingStorage {
  values = new Map<string, string>();
  getItem(key: string): string | null {
    return this.values.get(key) ?? null;
  }
  setItem(key: string, value: string): void {
    this.values.set(key, value);
  }
  removeItem(key: string): void {
    this.values.delete(key);
  }
}

const sitting = (overrides: Partial<Sitting> = {}): Sitting => ({
  endAt: 1_000_000,
  startAt: 400_000,
  boot: 0,
  minutes: 10,
  date: '2026-12-01',
  startMinute: 480,
  name: null,
  slot: null,
  interrupted: false,
  marks: [],
  practiceId: 3,
  setup: DEFAULT_SETUP,
  isFree: false,
  pausedAt: null,
  pausedLeft: null,
  ...overrides,
});

describe('the waiting sittings', () => {
  it('are kept oldest first, and read back as they were', () => {
    const storage = new MemoryStorage();
    const waiting = [sitting({ practiceId: 3 }), sitting({ practiceId: 4, interrupted: true, minutes: 6 })];
    expect(saveUnassigned(storage, waiting)).toBe(true);
    expect(loadUnassigned(storage)).toEqual(waiting);
  });

  it('are a JSON list under tawa.sitting-unassigned', () => {
    const storage = new MemoryStorage();
    saveUnassigned(storage, [sitting({ practiceId: 9 })]);
    const stored: unknown = JSON.parse(storage.values.get(UNASSIGNED_KEY) ?? 'null');
    expect(Array.isArray(stored)).toBe(true);
    expect((stored as { practiceId: number }[])[0]?.practiceId).toBe(9);
  });

  it('none removes the key', () => {
    const storage = new MemoryStorage();
    saveUnassigned(storage, [sitting()]);
    saveUnassigned(storage, []);
    expect(storage.values.has(UNASSIGNED_KEY)).toBe(false);
    expect(loadUnassigned(storage)).toEqual([]);
  });

  it('the list the released app left is read, its missing parts taking their defaults', () => {
    const storage = new MemoryStorage();
    storage.values.set(
      UNASSIGNED_KEY,
      JSON.stringify([
        { endAt: 1_000_000, boot: 0, minutes: 12, date: '2026-11-30', startMinute: 600, practiceId: 5, extra: true },
        'not a sitting',
        { minutes: 'x' },
      ]),
    );
    const [only] = loadUnassigned(storage);
    expect(loadUnassigned(storage)).toHaveLength(1);
    expect(only).toMatchObject({ practiceId: 5, minutes: 12, date: '2026-11-30', interrupted: false, isFree: false });
  });

  it('what cannot be read is no waiting sitting', () => {
    const storage = new MemoryStorage();
    storage.values.set(UNASSIGNED_KEY, '{not json');
    expect(loadUnassigned(storage)).toEqual([]);
    storage.values.set(UNASSIGNED_KEY, '{"a":1}');
    expect(loadUnassigned(storage)).toEqual([]);
  });
});
