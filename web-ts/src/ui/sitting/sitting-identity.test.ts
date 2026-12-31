// Recording a sitting must not delete a sitting started while it was being recorded (SittingStore.settle compares the
// sittings, as Kotlin's `==` does).
import { describe, expect, it } from 'vitest';
import { clearInterruptedIf, clearRunningIf, loadInterrupted, loadRunning, saveInterrupted, saveRunning, type SittingStorage } from './sitting-disk';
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
}

const sitting = (overrides: Partial<Sitting> = {}): Sitting => ({
  endAt: 1_000_000,
  startAt: 400_000,
  boot: 0,
  minutes: 10,
  date: '2026-12-01',
  startMinute: 480,
  name: 'Shiné',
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

describe('recording a sitting that ended', () => {
  it('removes the running sitting when it is still the one that ended', () => {
    const storage = new MemoryStorage();
    const ended = sitting();
    saveRunning(storage, ended, 1);
    expect(clearRunningIf(storage, ended, 2)).toBe(true);
    expect(loadRunning(storage)).toBeNull();
  });

  it('keeps a sitting started meanwhile', () => {
    const storage = new MemoryStorage();
    const ended = sitting();
    const next = sitting({ startAt: 2_000_000, endAt: 2_600_000, minutes: 10 });
    saveRunning(storage, ended, 1);
    saveRunning(storage, next, 2);
    expect(clearRunningIf(storage, ended, 3)).toBe(false);
    expect(loadRunning(storage)).toEqual(next);
  });

  it('keeps a stopped sitting that was replaced meanwhile, and removes the one still there', () => {
    const storage = new MemoryStorage();
    const stopped = sitting({ interrupted: true, minutes: 4 });
    saveInterrupted(storage, sitting({ interrupted: true, minutes: 7, startAt: 9_000_000 }));
    clearInterruptedIf(storage, stopped);
    expect(loadInterrupted(storage)?.minutes).toBe(7);
    saveInterrupted(storage, stopped);
    clearInterruptedIf(storage, stopped);
    expect(loadInterrupted(storage)).toBeNull();
  });
});
