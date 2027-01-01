// The gain the bowls and gongs play with: the loudness chosen, as a gain on the way to the speakers.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { rememberVolume } from './sitting-settings';

// A browser's localStorage, for the test.
const store = new Map<string, string>();
const fakeStorage = {
  getItem: (key: string) => store.get(key) ?? null,
  setItem: (key: string, value: string) => void store.set(key, value),
  removeItem: (key: string) => void store.delete(key),
};

class FakeGain {
  gain = { value: 1 };
  connect = vi.fn();
}

class FakeSource {
  buffer: unknown = null;
  onended: (() => void) | null = null;
  connect = vi.fn();
  start = vi.fn();
  stop = vi.fn();
}

const contexts: FakeContext[] = [];

class FakeContext {
  state = 'running';
  destination = { name: 'speakers' };
  sources: FakeSource[] = [];
  gains: FakeGain[] = [];
  decodeAudioData = vi.fn(async () => ({ duration: 1 }));
  resume = vi.fn(async () => {});
  constructor() {
    contexts.push(this);
  }
  createBufferSource() {
    const source = new FakeSource();
    this.sources.push(source);
    return source;
  }
  createGain() {
    const gain = new FakeGain();
    this.gains.push(gain);
    return gain;
  }
}

const context = (): FakeContext => {
  const last = contexts.at(-1);
  if (!last) throw new Error('no audio context was made');
  return last;
};

/** The sound module, fresh: its audio context and its recordings are kept per module. */
const loadSound = async () => {
  vi.resetModules();
  return import('./sitting-sound');
};

/** Plays a sound and waits until its source has started, and returns the gain it played through. */
const playedGain = async (play: (sound: typeof import('./sitting-sound')) => void): Promise<number> => {
  const sound = await loadSound();
  play(sound);
  await vi.waitFor(() => expect(context().sources.some((source) => source.start.mock.calls.length > 0)).toBe(true));
  const source = context().sources[0];
  const gain = context().gains[0];
  if (!source || !gain) throw new Error('the sound did not go through a gain');
  expect(source.connect).toHaveBeenCalledWith(gain);
  expect(gain.connect).toHaveBeenCalledWith(context().destination);
  return gain.gain.value;
};

beforeEach(() => {
  store.clear();
  contexts.length = 0;
  (globalThis as { localStorage?: unknown }).localStorage = fakeStorage;
  (globalThis as { window?: unknown }).window = { AudioContext: FakeContext };
  (globalThis as { fetch?: unknown }).fetch = vi.fn(async () => ({ arrayBuffer: async () => new ArrayBuffer(4) }));
});

afterEach(() => {
  delete (globalThis as { localStorage?: unknown }).localStorage;
  delete (globalThis as { window?: unknown }).window;
  delete (globalThis as { fetch?: unknown }).fetch;
});

describe('the gain of a loudness', () => {
  it('is the percent as a fraction, and 100 percent is the recording as it is', async () => {
    const { gainOf } = await loadSound();
    expect(gainOf(100)).toBe(1);
    expect(gainOf(50)).toBe(0.5);
    expect(gainOf(0)).toBe(0);
    expect(gainOf(250)).toBe(1);
    expect(gainOf(-10)).toBe(0);
    expect(gainOf(Number.NaN)).toBe(1);
  });
});

describe('the gain a sound plays with', () => {
  it('is 1 when no loudness was chosen, as today', async () => {
    expect(await playedGain((sound) => sound.playSound('GONG'))).toBe(1);
  });

  it('is the chosen loudness', async () => {
    rememberVolume(60);
    expect(await playedGain((sound) => sound.playSound('LARGE_BOWL'))).toBe(0.6);
  });

  it('is 0 at zero, and a kept value out of range is clamped', async () => {
    rememberVolume(0);
    expect(await playedGain((sound) => sound.playSound('TINGSHA'))).toBe(0);
    store.set('tawa.settings', JSON.stringify({ sitting_volume: ['s', '400'] }));
    expect(await playedGain((sound) => sound.playSound('TINGSHA'))).toBe(1);
  });

  it('applies to the signal of a sitting too', async () => {
    rememberVolume(25);
    expect(await playedGain((sound) => sound.signal({ sound: 'TEMPLE_BELL', isHeardOnPc: true }))).toBe(0.25);
  });

  it('is not played where a sound is not asked for', async () => {
    rememberVolume(25);
    const sound = await loadSound();
    sound.signal({ sound: 'NONE', isHeardOnPc: true });
    expect(contexts).toHaveLength(0);
  });
});
