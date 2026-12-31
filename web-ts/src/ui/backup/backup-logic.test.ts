import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { copiesToRemove, copiesToRemoveForRoom, keepCopy, latestCopy, COPY_PREFIX } from './safety-copies';

// A local storage with a room limit (in characters), as a browser has: a write past it throws.
const roomy = (limit: number): Storage => {
  // Items are own properties, as in a browser, so that Object.keys lists them.
  const store: Record<string, unknown> = {};
  const size = (key: string) => (typeof store[key] === 'string' ? key.length + (store[key] as string).length : 0);
  const used = () => Object.keys(store).reduce((sum, key) => sum + size(key), 0);
  return Object.assign(store, {
    getItem: (key: string) => (typeof store[key] === 'string' ? (store[key] as string) : null),
    setItem: (key: string, value: string) => {
      if (used() - size(key) + key.length + value.length > limit) throw new Error('QuotaExceededError');
      store[key] = value;
    },
    removeItem: (key: string) => {
      delete store[key];
    },
  }) as unknown as Storage;
};

const name = (day: number) => `tawa-backup-202612${String(day).padStart(2, '0')}-120000.json`;

describe('which copies go', () => {
  it('keeps the newest three', () => {
    expect(copiesToRemove([name(3), name(1), name(5), name(2), name(4)])).toEqual([name(1), name(2)]);
  });

  it('keeps the newest one when there is no room', () => {
    expect(copiesToRemoveForRoom([name(2), name(1), name(3)])).toEqual([name(1), name(2)]);
  });
});

describe('keeping a copy', () => {
  beforeEach(() => vi.stubGlobal('localStorage', roomy(10_000)));
  afterEach(() => vi.unstubAllGlobals());

  it('keeps three copies, the newest', () => {
    for (let day = 1; day <= 4; day++) expect(keepCopy(name(day), `copy ${day}`)).toBe(true);
    expect(Object.keys(localStorage).filter((k) => k.startsWith(COPY_PREFIX)).sort()).toEqual(
      [name(2), name(3), name(4)].map((n) => COPY_PREFIX + n).sort(),
    );
    expect(latestCopy()).toEqual({ name: name(4), savedAt: '2026-12-04T12:00:00' });
  });

  it('makes room by deleting the oldest copies, and keeps the new one', () => {
    vi.stubGlobal('localStorage', roomy(400));
    const big = 'x'.repeat(120);
    expect(keepCopy(name(1), big)).toBe(true);
    expect(keepCopy(name(2), big)).toBe(true);
    expect(keepCopy(name(3), big)).toBe(true);
    expect(localStorage.getItem(COPY_PREFIX + name(3))).toBe(big);
  });

  it('reports failure when even the newest copy cannot be kept', () => {
    vi.stubGlobal('localStorage', roomy(50));
    expect(keepCopy(name(1), 'x'.repeat(200))).toBe(false);
  });
});
