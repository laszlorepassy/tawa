// The loudness of the bowls and gongs: kept as a text of the percent, clamped to 0 to 100, default 100, and backed up.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { getString, setString } from '../../data/settings';
import { readSettings } from '../../data/export';
import { DEFAULT_VOLUME, VOLUME_KEY, clampVolume, readVolume, rememberVolume } from './sitting-settings';

// A browser's localStorage, for the test: the settings are kept there as the Kotlin web app keeps them.
const store = new Map<string, string>();
const fakeStorage = {
  getItem: (key: string) => store.get(key) ?? null,
  setItem: (key: string, value: string) => void store.set(key, value),
  removeItem: (key: string) => void store.delete(key),
};

beforeEach(() => {
  store.clear();
  (globalThis as { localStorage?: unknown }).localStorage = fakeStorage;
});

afterEach(() => {
  delete (globalThis as { localStorage?: unknown }).localStorage;
});

describe('the loudness is 100 percent until it is chosen', () => {
  it('is the default when nothing was kept, and the default is today\'s loudness', () => {
    expect(DEFAULT_VOLUME).toBe(100);
    expect(readVolume()).toBe(100);
  });

  it('is read back as it was kept', () => {
    rememberVolume(60);
    expect(readVolume()).toBe(60);
  });
});

describe('clamping', () => {
  it('keeps a whole percent between 0 and 100', () => {
    expect(clampVolume(42.6)).toBe(43);
    expect(clampVolume(-5)).toBe(0);
    expect(clampVolume(140)).toBe(100);
    expect(clampVolume(0)).toBe(0);
    expect(clampVolume(100)).toBe(100);
  });

  it('takes a value that is not a number as the default', () => {
    expect(clampVolume(Number.NaN)).toBe(DEFAULT_VOLUME);
    expect(clampVolume(Number.POSITIVE_INFINITY)).toBe(DEFAULT_VOLUME);
  });

  it('saves what is chosen clamped, as a text of the percent', () => {
    rememberVolume(140);
    expect(getString(VOLUME_KEY)).toBe('100');
    rememberVolume(-20);
    expect(getString(VOLUME_KEY)).toBe('0');
    rememberVolume(42.6);
    expect(getString(VOLUME_KEY)).toBe('43');
    rememberVolume(Number.NaN);
    expect(getString(VOLUME_KEY)).toBe('100');
  });

  it('reads a kept value out of range, or one that is no number, as it is allowed', () => {
    setString(VOLUME_KEY, '300');
    expect(readVolume()).toBe(100);
    setString(VOLUME_KEY, '-3');
    expect(readVolume()).toBe(0);
    setString(VOLUME_KEY, 'loud');
    expect(readVolume()).toBe(DEFAULT_VOLUME);
    setString(VOLUME_KEY, '');
    expect(readVolume()).toBe(DEFAULT_VOLUME);
    setString(VOLUME_KEY, ' 40 ');
    expect(readVolume()).toBe(40);
  });

  it('keeps the other settings as they are', () => {
    setString('sitting_interval_gong', 'HALFWAY');
    rememberVolume(70);
    expect(getString('sitting_interval_gong')).toBe('HALFWAY');
    expect(readVolume()).toBe(70);
  });
});

describe('the backup', () => {
  it('carries the loudness with the other sitting sounds', () => {
    rememberVolume(55);
    expect(readSettings({ sitting_volume: getString(VOLUME_KEY) }).sitting_volume).toBe('55');
    expect(readSettings({}).sitting_volume).toBeNull();
  });
});
