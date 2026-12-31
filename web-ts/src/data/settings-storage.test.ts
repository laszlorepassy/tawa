// When the browser has no room for a setting, the owner is told; the setting is not dropped without a word.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { onSettingsNotSaved, setString } from './settings';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('a setting the browser cannot keep', () => {
  it('tells the owner through the listener', () => {
    const stored = new Map<string, string>();
    vi.stubGlobal('localStorage', {
      getItem: (key: string) => stored.get(key) ?? null,
      setItem: () => {
        throw new DOMException('full', 'QuotaExceededError');
      },
      removeItem: () => {},
    });
    let told = 0;
    onSettingsNotSaved(() => told++);
    expect(() => setString('text_size', 'LARGE')).not.toThrow();
    expect(told).toBe(1);
  });

  it('a setting that is kept tells nobody', () => {
    const stored = new Map<string, string>();
    vi.stubGlobal('localStorage', {
      getItem: (key: string) => stored.get(key) ?? null,
      setItem: (key: string, value: string) => stored.set(key, value),
      removeItem: (key: string) => stored.delete(key),
    });
    let told = 0;
    onSettingsNotSaved(() => told++);
    setString('text_size', 'LARGE');
    expect(told).toBe(0);
  });
});
