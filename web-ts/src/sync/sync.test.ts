// The cases of SyncRelayTest.kt and the relay parts of SyncTest.kt, on the in-memory relay (never a real server).
// Ported: pairing by code, live sync, one exchange, flushing when closed, the log, versions, and secrecy of messages.
import { describe, expect, test } from 'vitest';
import { allPractices, entriesOfPractice, findPractice } from '../data/queries';
import { createPractice, editPractice, findEarlierMalas, setPracticeTimer, type NewPractice } from '../data/practices';
import { setDayMalas } from '../data/entries';
import { localClock } from '../domain/dates';
import { MAX_TIMER_MINUTES } from '../domain/model';
import type { PracticeRow } from '../data/rows';
import { newSecret, parseCode, roomOf } from './cipher';
import { OLDEST_READABLE_VERSION } from './conversation';
import { openMessage, sealMessage, SYNC_VERSION } from './message';
import { type TestDevice, createDevice, newClock } from './testing/device';
import { FakeRelay } from './testing/fake-relay';
import { KEEP } from './relay';
import { newDeviceName } from './pairing-store';
import { codeOf } from './cipher';

const practice = (name: string): NewPractice => ({
  name,
  colorArgb: 7,
  notes: null,
  timerMinutes: 5,
  practiceType: 'TIMED',
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
});

/** The fields the editor keeps of a practice. */
const editOf = (p: PracticeRow | null) => {
  if (!p) throw new Error('The practice is gone');
  return { name: p.name, colorArgb: p.colorArgb, notes: p.notes, practiceType: p.practiceType, dailyGoal: p.dailyGoal, mantraGoal: p.mantraGoal, weeklyGoal: p.weeklyGoal };
};

const names = async (d: TestDevice): Promise<string[]> =>
  (await allPractices(d.db.exec)).map((p: { name: string }) => p.name).sort();

/** Waits until [test] holds, or fails. */
const waitFor = async (test: () => Promise<boolean> | boolean, limitMs = 6000): Promise<void> => {
  const until = Date.now() + limitMs;
  while (!(await test())) {
    if (Date.now() > until) throw new Error('The condition did not come true in time');
    await new Promise((resolve) => setTimeout(resolve, 10));
  }
};

/** Two devices that share a code. */
const duo = async (): Promise<[TestDevice, TestDevice]> => {
  const { devices } = await sharing(2);
  return [devices[0]!, devices[1]!];
};

/** Two devices of one code, for the tests that do not need the join. */
const sharedPair = async (relay = new FakeRelay()): Promise<TestDevice[]> => (await sharing(2, relay)).devices;

/** Keeps [device] synced in the background, until [stop] is called. */
const keepRunning = (device: TestDevice): (() => Promise<void>) => {
  const controller = new AbortController();
  const done = device.sync.run(controller.signal);
  return async () => {
    controller.abort();
    await done;
  };
};

/** Two devices that already share a code, without the join. */
const sharing = async (count: number, relay = new FakeRelay()): Promise<{ relay: FakeRelay; devices: TestDevice[] }> => {
  const clock = newClock();
  const code = codeOf(newSecret());
  const devices: TestDevice[] = [];
  for (let i = 0; i < count; i++) {
    const d = await createDevice(newDeviceName(), relay, clock);
    d.pairings.save({ code, device: d.name, isConfirmed: true });
    devices.push(d);
  }
  return { relay, devices };
};

describe('SyncRelayTest (fake relay)', () => {
  test('the phone scans the code, and then every change goes over', async () => {
    const relay = new FakeRelay();
    const clock = newClock();
    const pc = await createDevice('pc', relay, clock);
    const phone = await createDevice('phone', relay, clock);
    pc.pass();
    await createPractice(pc.db, pc.env, practice('Kezdet'));
    await pc.sync.offer();
    const code = pc.pairings.get()?.code ?? '';
    expect(parseCode(code)).not.toBeNull();
    const stops = [keepRunning(pc)];
    phone.pass();
    expect(await phone.sync.accept(code)).toBe('JOINED');
    stops.push(keepRunning(phone));
    try {
      await waitFor(async () => (await names(phone)).includes('Kezdet'));
      phone.pass();
      await createPractice(phone.db, phone.env, practice('Később'));
      phone.changed();
      await waitFor(async () => (await names(pc)).includes('Később'));
      expect(await names(pc)).toEqual(['Kezdet', 'Később']);
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('any number of devices join, whichever shows the code', async () => {
    const relay = new FakeRelay();
    const clock = newClock();
    const first = await createDevice('first', relay, clock);
    const others = [await createDevice('second', relay, clock), await createDevice('third', relay, clock)];
    await first.sync.offer();
    const code = first.pairings.get()?.code ?? '';
    const stops = [keepRunning(first)];
    try {
      for (const other of others) {
        other.pass();
        expect(await other.sync.accept(code)).toBe('JOINED');
        stops.push(keepRunning(other));
      }
      first.pass();
      await createPractice(first.db, first.env, practice('Mindenkinek'));
      first.changed();
      for (const other of others) await waitFor(async () => (await names(other)).includes('Mindenkinek'));
    } finally {
      for (const stop of stops) await stop();
    }
  });

  test('one of the devices can leave, and the others go on', async () => {
    const relay = new FakeRelay();
    const clock = newClock();
    const first = await createDevice('first', relay, clock);
    const second = await createDevice('second', relay, clock);
    const third = await createDevice('third', relay, clock);
    await first.sync.offer();
    const code = first.pairings.get()?.code ?? '';
    const stops = [keepRunning(first)];
    try {
      for (const other of [second, third]) {
        other.pass();
        expect(await other.sync.accept(code)).toBe('JOINED');
        stops.push(keepRunning(other));
      }
      // The second leaves: it is closed and no longer shares the code.
      await stops[1]!();
      second.sync.unpair();
      first.pass();
      await createPractice(first.db, first.env, practice('Maradt'));
      first.changed();
      await waitFor(async () => (await names(third)).includes('Maradt'));
      expect(await names(second)).toEqual([]);
    } finally {
      for (const stop of [stops[0]!, ...stops.slice(2)]) await stop();
    }
  });

  test('a database that cannot be read does not stop the sync', async () => {
    const { devices: [pc, phone] } = { devices: await sharedPair() };
    pc!.pass();
    await createPractice(pc!.db, pc!.env, practice('Első'));
    // The page's database fails for a moment: the sync records it and goes on.
    const real = pc!.tables.read.bind(pc!.tables);
    let failing = true;
    pc!.tables.read = (device: string) => (failing ? Promise.reject(new Error('The database is busy')) : real(device));
    await pc!.sync.once();
    expect(pc!.log.entries().some((e) => e.kind === 'FAILED' && e.detail.includes('busy'))).toBe(true);
    failing = false;
    await pc!.sync.once();
    await phone!.sync.once();
    expect(await names(phone!)).toEqual(['Első']);
  });

  test('a failed exchange is tried again soon', async () => {
    const relay = new FakeRelay();
    const { devices: [pc, phone] } = { devices: await sharedPair(relay) };
    pc!.pass();
    await createPractice(pc!.db, pc!.env, practice('Később próbálva'));
    relay.down = true;
    const stop = keepRunning(phone!);
    try {
      await waitFor(() => phone!.log.entries().some((e) => e.kind === 'NO_SERVER'));
      relay.down = false;
      await pc!.sync.once();
      await waitFor(async () => (await names(phone!)).includes('Később próbálva'));
    } finally {
      await stop();
    }
  });

  test('an answer given while the app is closed is sent in one go', async () => {
    const [pc, phone] = await duo();
    pc.pass();
    await createPractice(pc.db, pc.env, practice('Zárva'));
    await pc.sync.once();
    expect(pc.log.entries().some((e) => e.kind === 'IN_SYNC' || e.kind === 'SERVER_REACHED')).toBe(true);
    await phone.sync.once();
    expect(await names(phone)).toEqual(['Zárva']);
  });

  test('what one device leaves at the relay reaches the other later', async () => {
    const [pc, phone] = await duo();
    pc.pass();
    await createPractice(pc.db, pc.env, practice('Később is'));
    await pc.sync.once();
    phone.pass();
    await phone.sync.once();
    expect(await names(phone)).toEqual(['Később is']);
  });

  test('what waits to be sent goes when the app is closed', async () => {
    const [pc, phone] = await duo();
    const stop = keepRunning(pc);
    await new Promise((resolve) => setTimeout(resolve, 20));
    pc.pass();
    await createPractice(pc.db, pc.env, practice('Bezárás előtt'));
    pc.changed();
    await stop();
    await phone.sync.once();
    expect(await names(phone)).toEqual(['Bezárás előtt']);
  });

  test('the log says what happened, and that the relay could not be reached', async () => {
    const { relay, devices } = await sharing(1);
    const pc = devices[0]!;
    relay.down = true;
    await pc.sync.once();
    expect(pc.log.entries().some((e) => e.kind === 'NO_SERVER')).toBe(true);
    relay.down = false;
  });

  test('a room with ten devices refuses the eleventh, and the log says so', async () => {
    const { relay, devices } = await sharing(1);
    const code = devices[0]!.pairings.get()?.code ?? '';
    const room = await roomOf(parseCode(code)!);
    // Ten devices are in the room already: each one is an open socket that stays.
    for (let i = 0; i < 10; i++) {
      await relay.transport(`wss://fake.relay/room/${room}/${newDeviceName()}`, { text: () => {}, binary: () => {}, closed: () => {} });
    }
    const eleventh = await createDevice(newDeviceName(), relay);
    eleventh.pairings.save({ code, device: eleventh.name, isConfirmed: true });
    await eleventh.sync.once();
    expect(relay.refusals).toBeGreaterThan(0);
    expect(eleventh.log.entries().some((e) => e.kind === 'NO_SERVER' || e.kind === 'LOST')).toBe(true);
  });

  test('only the other devices can read a message', async () => {
    const secret = newSecret();
    const other = newSecret();
    const sealed = await sealMessage(secret, { type: 'hello', version: SYNC_VERSION, fingerprint: 'x' });
    await expect(openMessage(other, sealed)).rejects.toThrow();
    expect((await openMessage(secret, sealed)).type).toBe('hello');
  });

  test('what a newer app left at the relay is not written over', async () => {
    const relay = new FakeRelay();
    const pc = (await sharing(1, relay)).devices[0]!;
    const secret = parseCode(pc.pairings.get()?.code ?? '');
    expect(secret).not.toBeNull();
    pc.pass();
    await createPractice(pc.db, pc.env, practice('Maradjon'));
    // A newer app keeps its state at the relay, and goes away.
    const newer = await relay.transport(
      `wss://fake.relay/room/${await import('./cipher').then((m) => m.roomOf(secret!))}/${newDeviceName()}`,
      { text: () => {}, binary: () => {}, closed: () => {} },
    );
    newer.sendText(KEEP);
    newer.sendBinary(await sealMessage(secret!, { type: 'state', version: SYNC_VERSION + 1, items: [] }));
    await new Promise((resolve) => setTimeout(resolve, 20));
    newer.close(1000, '');
    await pc.sync.once();
    expect(pc.sync.status).toBe('OTHER_VERSION');
    expect(await names(pc)).toEqual(['Maradjon']);
  });

  test('what an older app left at the relay is taken over, and the version it has is readable', async () => {
    expect(OLDEST_READABLE_VERSION).toBe(2);
    const relay = new FakeRelay();
    const pc = (await sharing(1, relay)).devices[0]!;
    const secret = parseCode(pc.pairings.get()?.code ?? '');
    const older = await relay.transport(
      `wss://fake.relay/room/${await import('./cipher').then((m) => m.roomOf(secret!))}/${newDeviceName()}`,
      { text: () => {}, binary: () => {}, closed: () => {} },
    );
    older.sendText(KEEP);
    older.sendBinary(await sealMessage(secret!, { type: 'state', version: OLDEST_READABLE_VERSION, items: [] }));
    await new Promise((resolve) => setTimeout(resolve, 20));
    older.close(1000, '');
    await pc.sync.once();
    expect(pc.sync.status).not.toBe('OTHER_VERSION');
  });

  test('two devices with separate codes do not share anything', async () => {
    const relay = new FakeRelay();
    const a = await createDevice('a', relay);
    const b = await createDevice('b', relay);
    a.pairings.save({ code: codeOf(newSecret()), device: a.name, isConfirmed: true });
    b.pairings.save({ code: codeOf(newSecret()), device: b.name, isConfirmed: true });
    a.pass();
    await createPractice(a.db, a.env, practice('Nem közös'));
    await a.sync.once();
    await b.sync.once();
    expect(await names(b)).toEqual([]);
  });
  test('the longest sittings and the malas from before the app go over, up and down', async () => {
    const relay = new FakeRelay();
    const clock = newClock();
    const pc = await createDevice('pc', relay, clock);
    const phone = await createDevice('phone', relay, clock);
    phone.pass();
    const id = await createPractice(phone.db, phone.env, { ...practice('Mantra'), practiceType: 'COUNT' }, [
      { id: 0, minuteOfDay: 480, enabled: true },
    ]);
    await pc.sync.offer();
    const code = pc.pairings.get()?.code ?? '';
    const stops = [keepRunning(pc)];
    try {
      phone.pass();
      expect(await phone.sync.accept(code)).toBe('JOINED');
      stops.push(keepRunning(phone));
      await waitFor(async () => JSON.stringify(await names(pc)) === JSON.stringify(['Mantra']));
      const copy = (await allPractices(pc.db.exec))[0]!.id;
      const today = localClock(clock.now).date;

      await editPractice(phone.db, phone.env, { ...editOf(await findPractice(phone.db.exec, id)), id }, [{ id: 0, minuteOfDay: 480, enabled: true }], 50_000);
      await setPracticeTimer(phone.db, id, MAX_TIMER_MINUTES);
      phone.changed();
      // The two changes may come over one after the other.
      await waitFor(
        async () =>
          (await findEarlierMalas(pc.db, copy)) === 50_000 && (await findPractice(pc.db.exec, copy))?.timerMinutes === MAX_TIMER_MINUTES,
      );

      await editPractice(pc.db, pc.env, { ...editOf(await findPractice(pc.db.exec, copy)), id: copy }, [], 7);
      pc.changed();
      await waitFor(async () => (await findEarlierMalas(phone.db, id)) === 7);
      for (const malas of [9, 4, 0]) {
        await setDayMalas(pc.db, pc.env, copy, today, malas);
        pc.changed();
        await waitFor(async () => (await entriesOfPractice(phone.db.exec, id)).reduce((sum, e) => sum + (e.value ?? 0), 0) === malas);
      }
      expect(await findEarlierMalas(phone.db, id)).toBe(7);
    } finally {
      for (const stop of stops) await stop();
    }
  });
});
