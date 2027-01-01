// The direct connections of the sync, on the in-memory relay and the in-memory WebRTC (never a real server or network):
// a change goes to the devices on the network without the relay keeping it; the relay is written once, later; a device
// that was away gets it from the relay; a failing or blocked WebRTC falls back to the relay; an app without it still
// syncs through the relay; a state too big for one frame arrives whole; a channel of another code is not taken.
import { describe, expect, test } from 'vitest';
import { allPractices } from '../data/queries';
import { createPractice, type NewPractice } from '../data/practices';
import { type Bytes, codeOf, newSecret, parseCode, roomOf, seal } from './cipher';
import { type RtcMessage, openMessage, sealMessage } from './message';
import { FRAME_BYTES, Reassembler, framesOf, newMessageId } from './rtc';
import { TEST_TIMING, type TestDevice, createDevice, newClock } from './testing/device';
import { FakeRelay } from './testing/fake-relay';
import { FakeRtcNetwork } from './testing/fake-rtc';
import type { Timing } from './async';

/** Names of 32 hex digits: the order of the names decides who offers. */
const A = 'a'.repeat(32);
const B = 'b'.repeat(32);
const C = 'c'.repeat(32);

/** The timing of the direct tests: the server is written later, and a channel that does not open is given up soon. */
const TIMING: Timing = { ...TEST_TIMING, checkEvery: 5_000, directLimit: 300, openLimit: 300, retryDirect: 60_000, iceLimit: 20, relayLater: 400 };

const practice = (name: string, notes: string | null = null): NewPractice => ({
  name,
  colorArgb: 7,
  notes,
  timerMinutes: 5,
  practiceType: 'TIMED',
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
});

const names = async (d: TestDevice): Promise<string[]> =>
  (await allPractices(d.db.exec)).map((p: { name: string }) => p.name).sort();

const waitFor = async (test: () => Promise<boolean> | boolean, limitMs = 6000): Promise<void> => {
  const until = Date.now() + limitMs;
  while (!(await test())) {
    if (Date.now() > until) throw new Error('The condition did not come true in time');
    await new Promise((resolve) => setTimeout(resolve, 10));
  }
};

const pause = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

const has = (d: TestDevice, kind: string): boolean => d.log.entries().some((e) => e.kind === kind);

/** Makes devices of one code: each one is given the network's connections, unless [withoutRtc] names it. */
const pairedDevices = async (
  devices: { name: string; rtc?: boolean }[],
  relay: FakeRelay,
  net: FakeRtcNetwork,
  timing: Timing = TIMING,
): Promise<TestDevice[]> => {
  const clock = newClock();
  const code = codeOf(newSecret());
  const made: TestDevice[] = [];
  for (const { name, rtc = true } of devices) {
    const d = await createDevice(name, relay, clock, timing, rtc ? net.factory : null);
    d.pairings.save({ code, device: name, isConfirmed: true });
    made.push(d);
  }
  return made;
};

/** Keeps [device] synced in the background, until the returned function is called. */
const keepRunning = (device: TestDevice): (() => Promise<void>) => {
  const controller = new AbortController();
  const done = device.sync.run(controller.signal);
  return async () => {
    controller.abort();
    await done;
  };
};

const longText = (): string => btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(3000))));

/** Random bytes, as many as wanted (getRandomValues takes 64 KiB at a time). */
const randomBytes = (size: number): Bytes => {
  const out: Bytes = new Uint8Array(size);
  for (let at = 0; at < size; at += 65536) crypto.getRandomValues(out.subarray(at, Math.min(size, at + 65536)));
  return out;
};

describe('frames of a direct channel', () => {
  test('a message of many frames comes back whole, and frames of two messages do not mix', () => {
    const big = randomBytes(FRAME_BYTES * 5 + 123);
    const small = randomBytes(10);
    const bigFrames = framesOf(big, newMessageId());
    const smallFrames = framesOf(small, newMessageId());
    expect(bigFrames.length).toBe(6);
    expect(bigFrames.every((f) => f.length <= FRAME_BYTES)).toBe(true);
    const reassembler = new Reassembler();
    const received: Uint8Array[] = [];
    for (const frame of [bigFrames[0]!, smallFrames[0]!, ...bigFrames.slice(1)]) {
      const whole = reassembler.push(frame);
      if (whole) received.push(whole);
    }
    expect(received.map((r) => Array.from(r))).toEqual([Array.from(small), Array.from(big)]);
  });

  test('a frame that does not fit is refused', () => {
    const reassembler = new Reassembler();
    const [first] = framesOf(new Uint8Array(FRAME_BYTES * 2), 7);
    const [other] = framesOf(new Uint8Array(1), 7);
    expect(reassembler.push(first!)).toBeNull();
    expect(() => reassembler.push(other!)).toThrow();
    expect(() => reassembler.push(new Uint8Array(4))).toThrow();
  });
});

describe('the direct messages', () => {
  test('a signal is sealed with the code and read only with it', async () => {
    const secret = newSecret();
    const message: RtcMessage = { type: 'rtc', from: A, kind: 'offer', to: B, sdp: 'offer:x' };
    const sealed = await sealMessage(secret, message);
    expect(await openMessage(secret, sealed)).toEqual(message);
    await expect(openMessage(newSecret(), sealed)).rejects.toThrow();
  });

  test('a ready signal needs no description; an offer needs one', async () => {
    const secret = newSecret();
    const ready = await openMessage(secret, await sealMessage(secret, { type: 'rtc', from: A, kind: 'ready' }));
    expect(ready).toEqual({ type: 'rtc', from: A, kind: 'ready', to: undefined, sdp: undefined });
    // Without a description an offer is not a message: it is dropped as unreadable.
    const broken = new TextEncoder().encode(JSON.stringify({ type: 'rtc', from: A, kind: 'offer' }));
    await expect(openMessage(secret, await seal(secret, broken))).rejects.toThrow();
  });
});

describe('the sync over the local network', () => {
  test('a change goes straight to the other device, and the server is written once, later', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await waitFor(() => has(a!, 'DIRECT_OPEN') && has(b!, 'DIRECT_OPEN'));
      await pause(100);
      const before = relay.keeps;
      for (const title of ['Első', 'Második', 'Harmadik']) {
        a!.pass();
        await createPractice(a!.db, a!.env, practice(title));
        a!.changed();
        await waitFor(async () => (await names(b!)).includes(title));
      }
      // Each change went over the channel: the server kept none of them.
      // The last hello, which confirms the last change, comes a moment after B has it.
      await waitFor(() => has(a!, 'DIRECT'));
      expect(relay.keeps).toBe(before);
      // Then, once the changes have been quiet a while, the server gets the state: one write for all three.
      await pause(TIMING.relayLater + 250);
      expect(relay.keeps).toBe(before + 1);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('a device that was away gets the changes from the server', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a, b, c] = await pairedDevices([{ name: A }, { name: B }, { name: C }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await waitFor(() => has(a!, 'DIRECT_OPEN') && has(b!, 'DIRECT_OPEN'));
      a!.pass();
      await createPractice(a!.db, a!.env, practice('Távol voltam'));
      a!.changed();
      await waitFor(async () => (await names(b!)).includes('Távol voltam'));
      // The third one was not connected: the server has it once the changes have been quiet.
      await pause(TIMING.relayLater + 250);
      await c!.sync.once();
      expect(await names(c!)).toEqual(['Távol voltam']);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('a channel that does not open in time: the change goes by the server at once', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork({ neverOpens: true });
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await pause(TIMING.directLimit + 100);
      const before = relay.keeps;
      a!.pass();
      await createPractice(a!.db, a!.env, practice('Szerveren át'));
      a!.changed();
      await waitFor(async () => (await names(b!)).includes('Szerveren át'));
      expect(relay.keeps).toBeGreaterThan(before);
      expect(has(a!, 'DIRECT_FAILED')).toBe(true);
      expect(has(a!, 'DIRECT')).toBe(false);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('a failed channel tells its test packets from before the browser forgot them', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork({ neverOpens: true, forgetsAfter: TIMING.openLimit - 60 });
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await waitFor(() => has(a!, 'DIRECT_FAILED'));
      const told = a!.log.entries().find((e) => e.kind === 'DIRECT_FAILED');
      expect(JSON.stringify(told)).toContain('sent 9,');
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('WebRTC blocked on the network: the sync works as before, through the server', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    net.blocked = true;
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await pause(50);
      const before = relay.keeps;
      a!.pass();
      await createPractice(a!.db, a!.env, practice('Blokkolva'));
      a!.changed();
      await waitFor(async () => (await names(b!)).includes('Blokkolva'));
      expect(relay.keeps).toBeGreaterThan(before);
      expect(has(a!, 'DIRECT_FAILED')).toBe(true);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('an app without the direct connections still syncs through the server', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    // B is an app that does not know the direct signals: it has no WebRTC, and the signals reach it as unused.
    const [a, b] = await pairedDevices([{ name: A }, { name: B, rtc: false }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await pause(100);
      const before = relay.keeps;
      a!.pass();
      await createPractice(a!.db, a!.env, practice('Régi alkalmazás'));
      a!.changed();
      await waitFor(async () => (await names(b!)).includes('Régi alkalmazás'));
      expect(relay.keeps).toBeGreaterThan(before);
      expect(net.opened).toBe(0);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('a state bigger than one frame goes over whole', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await waitFor(() => has(a!, 'DIRECT_OPEN') && has(b!, 'DIRECT_OPEN'));
      await pause(100);
      const before = relay.keeps;
      const titles = Array.from({ length: 8 }, (_, i) => `Nagy ${i}`);
      for (const title of titles) {
        a!.pass();
        await createPractice(a!.db, a!.env, practice(title, longText()));
      }
      a!.changed();
      await waitFor(async () => {
        const received = await names(b!);
        return titles.every((title) => received.includes(title));
      });
      expect(relay.keeps).toBe(before);
      expect(has(a!, 'DIRECT_FAILED')).toBe(false);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('a device that unpairs leaves the channels, and gets nothing more directly', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stopA = keepRunning(a!);
    const stopB = keepRunning(b!);
    try {
      await waitFor(() => has(a!, 'DIRECT_OPEN') && has(b!, 'DIRECT_OPEN'));
      b!.sync.unpair();
      await stopB();
      a!.pass();
      await createPractice(a!.db, a!.env, practice('Nem ide'));
      a!.changed();
      await pause(TIMING.quietTime + 200);
      expect(await names(b!)).not.toContain('Nem ide');
    } finally {
      await stopA();
    }
  });

  test('a signal of another code is never taken for a channel of this one', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a] = await pairedDevices([{ name: A }], relay, net);
    const stop = keepRunning(a!);
    try {
      const secret = parseCode(a!.pairings.get()?.code ?? '')!;
      const intruder = await relay.transport(
        `wss://fake.relay/room/${await roomOf(secret)}/${'f'.repeat(32)}`,
        { text: () => {}, binary: () => {}, closed: () => {} },
      );
      const foreign = await sealMessage(newSecret(), { type: 'rtc', from: 'f'.repeat(32), kind: 'offer', to: A, sdp: 'offer:f' });
      intruder.sendBinary(foreign);
      await waitFor(() => has(a!, 'UNREADABLE'));
      expect(has(a!, 'DIRECT_OPEN')).toBe(false);
      intruder.close(1000, '');
    } finally {
      await stop();
    }
  });

  test('when the page is hidden, the server gets what went directly, at once', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stopA = keepRunning(a!);
    const stopB = keepRunning(b!);
    try {
      await waitFor(() => has(a!, 'DIRECT_OPEN') && has(b!, 'DIRECT_OPEN'));
      await pause(100);
      const before = relay.keeps;
      a!.pass();
      await createPractice(a!.db, a!.env, practice('Elrejtve'));
      a!.changed();
      await waitFor(async () => (await names(b!)).includes('Elrejtve'));
      await waitFor(() => has(a!, 'DIRECT'));
      expect(relay.keeps).toBe(before);
      expect(a!.pairings.isRelayBehind()).toBe(true);
      // The page is hidden: the run ends, and what is behind is written before it is done.
      await stopA();
      expect(relay.keeps).toBe(before + 1);
      expect(a!.pairings.isRelayBehind()).toBe(false);
    } finally {
      await stopB();
    }
  });

  test('a server copy left behind by a page that was closed is written at its next start', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a] = await pairedDevices([{ name: A, rtc: false }], relay, net);
    a!.pass();
    await createPractice(a!.db, a!.env, practice('Maradt'));
    // As a page that was killed after a direct change leaves it: the flag says the server is behind.
    a!.pairings.setRelayBehind(true);
    const before = relay.keeps;
    expect(await a!.sync.once()).toBe('DONE');
    expect(relay.keeps).toBe(before + 1);
    expect(a!.pairings.isRelayBehind()).toBe(false);
  });

  test('sync now works while the devices are connected directly', async () => {
    const relay = new FakeRelay();
    const net = new FakeRtcNetwork();
    const [a, b] = await pairedDevices([{ name: A }, { name: B }], relay, net);
    const stops = [keepRunning(a!), keepRunning(b!)];
    try {
      await waitFor(() => has(a!, 'DIRECT_OPEN') && has(b!, 'DIRECT_OPEN'));
      expect(await a!.sync.once()).toBe('DONE');
    } finally {
      for (const stop of stops) await stop();
    }
  });
});
