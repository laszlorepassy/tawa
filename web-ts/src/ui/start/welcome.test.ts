import { afterEach, describe, expect, it, vi } from 'vitest';
import { setShowStart, showStartOn } from './welcome';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('the start screen', () => {
  it('is shown at every start until it is turned off, and can be turned on again', () => {
    const stored = new Map<string, string>();
    vi.stubGlobal('localStorage', {
      getItem: (key: string) => stored.get(key) ?? null,
      setItem: (key: string, value: string) => stored.set(key, value),
    });
    expect(showStartOn()).toBe(true);
    setShowStart(false);
    expect(showStartOn()).toBe(false);
    setShowStart(true);
    expect(showStartOn()).toBe(true);
  });
});
