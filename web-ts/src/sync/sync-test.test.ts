// The cases of desktop/src/test/.../SyncTest.kt, one test per Kotlin test, with the same names, the same steps and the same
// expected values. The devices are those of SyncDevices.kt (sync/testing/sync-devices.ts): each has its own database,
// and they tell each other what they have as the relay would (`meet`). Nothing is simplified.
import { describe, expect, test } from "vitest";
import { addExtra, answerInApp, clearAnswer, correctSittingMinutes, countMantra, setSittingNotes } from "../data/entries";
import { OCCURRENCE } from "../data/planner";
import { deletePractice, deleteReminderSlot, findEarlierMalas } from "../data/practices";
import { allOccurrences, allSyncItems, slotsOfPractice, updateSlot } from "../data/queries";
import { findPreset, PRESET_IDS } from "../data/presets";
import { addDays } from "../domain/dates";
import { fingerprint } from "./message";
import { merge as syncMerge } from "./merge";
import { sameState } from "./sync-tables";
import { type Device, TODAY, at, group, meet } from "./testing/sync-devices";

const MALA_KINDS: readonly string[] = ['DAY', 'ANSWER'];

/** The one practice of a device: the Kotlin `single()`. */
const only = async (d: Device) => {
  const all = await d.practices();
  if (all.length !== 1) throw new Error(`${all.length} practices, not one`);
  return all[0]!;
};

const pair = (block: (phone: Device, pc: Device) => Promise<void>) => group(2, ([a, b]) => block(a!, b!));
const trio = (block: (a: Device, b: Device, c: Device) => Promise<void>) => group(3, ([a, b, c]) => block(a!, b!, c!));
const quartet = (block: (devices: Device[]) => Promise<void>) => group(4, block);

/** A random generator with a seed (the Kotlin `Random(seed)` cannot be reproduced; the property tested is the same). */
const random = (seed: number) => {
  let s = seed >>> 0;
  return (): number => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = s;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
};
/** As Kotlin's `nextInt(from, until)`. */
const nextInt = (rand: () => number, from: number, until: number): number => from + Math.floor(rand() * (until - from));
const pick = <T>(rand: () => number, items: T[]): T => items[nextInt(rand, 0, items.length)]!;

describe('SyncTest', () => {
  test('both get what the other had, and doing it again changes nothing', () =>
    pair(async (phone, pc) => {
      await phone.add('Shiné', [at(8)]);
      await pc.add('Vajrasattva', [], 'COUNT');
      await meet(phone, pc);

      const before = await phone.dump();
      expect((await phone.practices()).map((p) => p.name).sort()).toEqual(['Shiné', 'Vajrasattva']);
      expect(await pc.dump()).toEqual(before);
      for (let i = 0; i < 3; i++) await meet(phone, pc);
      expect(await phone.dump()).toEqual(before);
      expect(await pc.dump()).toEqual(before);
    }));

  test('the prayers go over, and so does taking a wording back', () =>
    pair(async (phone, pc) => {
      await phone.add('Shiné');
      await meet(phone, pc);
      const key = await phone.setupKey();
      await phone.changeChoices(key, { opening: true });
      await phone.changeChoices(null, { dedication: true });
      await phone.setWording('OPENING', 'My words');
      await meet(phone, pc);

      const setup = pc.setupOf(await pc.setupKey());
      expect([setup.opening, setup.dedication]).toEqual([true, true]);
      expect(pc.wordingOf('OPENING')).toBe('My words');

      await pc.setWording('OPENING', null);
      await meet(phone, pc);
      expect(phone.wordingOf('OPENING')).toBeUndefined();
    }));

  test('a practice that two devices turn out to share keeps its prayers', () =>
    pair(async (phone, pc) => {
      await phone.add('Shiné');
      pc.pass();
      await pc.add('Shiné');
      await pc.changeChoices(await pc.setupKey(), { opening: true });
      await meet(phone, pc);

      expect(await phone.setupKey()).toBe(await pc.setupKey());
      for (const device of [phone, pc]) {
        expect(device.setupOf(await device.setupKey()).opening).toBe(true);
      }
    }));

  test('malas said on both add up', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT', 100);
      await meet(phone, pc);
      await phone.malas(2);
      await pc.malas(3);
      for (let i = 0; i < 3; i++) await meet(phone, pc);
      expect(await phone.total()).toBe(105);
      expect(await pc.total()).toBe(105);
    }));

  test('the mantra goal goes over, and so does taking it away', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT');
      await meet(phone, pc);
      await phone.setMantraGoal(111_111);
      await meet(phone, pc);
      expect([(await only(phone)).mantraGoal, (await only(pc)).mantraGoal]).toEqual([111_111, 111_111]);
      await pc.setMantraGoal(null);
      await meet(phone, pc);
      expect([(await only(phone)).mantraGoal, (await only(pc)).mantraGoal]).toEqual([null, null]);
    }));

  test('corrected minutes go over', () =>
    pair(async (phone, pc) => {
      await phone.add('Shiné', [at(8)]);
      await phone.answer(0);
      await meet(phone, pc);
      const practice = (await only(pc)).id;
      const entry = (await pc.entries(practice))[0]!;
      expect((await pc.entries(practice)).length).toBe(1);
      pc.pass();
      await correctSittingMinutes(pc.db, practice, entry.date, new Map([[entry.slotId, 25]]));
      await pc.read();
      await meet(phone, pc);
      expect(await phone.entries((await only(phone)).id)).toHaveLength(1);
      expect((await phone.entries((await only(phone)).id))[0]!.minutes).toBe(25);
    }));

  test('single mantras stay on their device until they fill a mala', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT');
      await meet(phone, pc);
      const known = await phone.read();
      await phone.mantras(60);
      await pc.mantras(70);
      // There is nothing to send.
      expect(sameState(known, await phone.read())).toBe(true);
      expect(sameState(known, await pc.read())).toBe(true);
      await meet(phone, pc);
      expect([await phone.loose(), await pc.loose()]).toEqual([60, 70]);
      expect([await phone.total(), await pc.total()]).toEqual([0, 0]);
      await phone.mantras(50);
      for (let i = 0; i < 3; i++) await meet(phone, pc);
      expect([await phone.loose(), await pc.loose()]).toEqual([2, 70]);
      expect([await phone.malasOf(TODAY), await pc.malasOf(TODAY)]).toEqual([1, 1]);
      // The mala is broken again.
      await phone.mantras(-3);
      await meet(phone, pc);
      expect([await phone.loose(), await pc.loose()]).toEqual([107, 70]);
      expect([await phone.total(), await pc.total()]).toEqual([0, 0]);
    }));

  test('a new total set on one is that of the other, which keeps its single mantras', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT');
      await phone.malas(5);
      await meet(phone, pc);
      await phone.mantras(10);
      await pc.mantras(20);
      await phone.setTotal(300);
      await meet(phone, pc);
      expect([await phone.total(), await pc.total()]).toEqual([300, 300]);
      expect([await phone.loose(), await pc.loose()]).toEqual([0, 20]);
    }));

  test('earlier malas go over when raised and when lowered, and the days stay', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT');
      await meet(phone, pc);
      await phone.setEarlier(50_000);
      await pc.malas(3);
      await meet(phone, pc);
      await meet(phone, pc);
      expect([await phone.total(), await pc.total()]).toEqual([50_003, 50_003]);
      await pc.setEarlier(120);
      await phone.setDay(1);
      await meet(phone, pc);
      await meet(phone, pc);
      for (const device of [phone, pc]) {
        expect(await findEarlierMalas(device.db, (await only(device)).id)).toBe(120);
        expect(await device.malasOf(TODAY)).toBe(1);
      }
      await phone.setEarlier(0);
      // A later edit that does not touch them, before the other hears of the change.
      await pc.setEarlier(null);
      await meet(phone, pc);
      await meet(phone, pc);
      expect([await phone.total(), await pc.total()]).toEqual([1, 1]);
    }));

  test('a practice deleted on one goes, whatever was done to it on the other', () =>
    trio(async (a, b, c) => {
      await a.add('Mantra', [at(8)], 'COUNT');
      await meet(a, b, c);
      await deletePractice(a.db, a.env, (await only(a)).id);
      await a.read();
      await b.rename('Later');
      await b.malas(2);
      await b.mantras(5);
      await meet(b, c);
      await meet(c, a);
      await meet(a, b, c);
      expect([(await a.practices()).length, (await b.practices()).length, (await c.practices()).length]).toEqual([0, 0, 0]);
    }));

  test('a mala broken for a mantra taken back on one is gone from the other', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT');
      await phone.malas(5);
      await phone.mantras(1);
      await meet(phone, pc);
      await phone.mantras(-1);
      await pc.mantras(-1);
      await meet(phone, pc);
      expect([await phone.total(), await pc.total()]).toEqual([4, 4]);
      expect([await phone.loose(), await pc.loose()]).toEqual([0, 107]);
    }));

  test('what is deleted on one goes from the other', () =>
    pair(async (phone, pc) => {
      await phone.add('Stays', [at(8), at(9)]);
      await phone.add('Goes', [at(8)]);
      await meet(phone, pc);
      const goes = (await pc.practices()).find((p) => p.name === 'Goes')!;
      await deletePractice(pc.db, pc.env, goes.id);
      const stays = (await phone.practices()).find((p) => p.name === 'Stays')!;
      const slot = (await slotsOfPractice(phone.db.exec, stays.id))[0]!;
      await deleteReminderSlot(phone.db, phone.env, stays.id, slot.id);
      await meet(phone, pc);
      expect(await phone.dump()).toEqual(await pc.dump());
      expect((await phone.practices()).map((p) => p.name)).toEqual(['Stays']);
      const slots = await slotsOfPractice(pc.db.exec, (await only(pc)).id);
      expect(slots.map((s) => s.minuteOfDay)).toEqual([at(9)]);
    }));

  test('the later change of the same thing wins, and changes of two things both stay', () =>
    pair(async (phone, pc) => {
      await phone.add('Name', [at(8), at(9)]);
      await meet(phone, pc);
      await phone.rename('Earlier');
      await pc.rename('Later');
      const practice = await only(phone);
      // The two reminders trade times.
      const slots = await slotsOfPractice(phone.db.exec, practice.id);
      const traded = slots.map((slot, i) => ({ ...slot, minuteOfDay: slots[slots.length - 1 - i]!.minuteOfDay }));
      const rows = await slotsOfPractice(phone.db.exec, practice.id);
      await phone.db.transaction((exec) => updateSlot(exec, { ...rows[0]!, minuteOfDay: 1 }));
      await phone.db.transaction((exec) => updateSlot(exec, { ...rows[1]!, minuteOfDay: traded[1]!.minuteOfDay, enabled: false }));
      await phone.db.transaction((exec) => updateSlot(exec, { ...rows[0]!, minuteOfDay: traded[0]!.minuteOfDay }));
      await meet(phone, pc);
      expect((await only(phone)).name).toBe('Later');
      expect(await phone.dump()).toEqual(await pc.dump());
      expect(
        (await slotsOfPractice(pc.db.exec, (await only(pc)).id)).map((s) => [s.minuteOfDay, s.enabled]),
      ).toEqual([
        [at(8), false],
        [at(9), true],
      ]);
    }));

  test('the same ready-made practice on both becomes one', () =>
    pair(async (phone, pc) => {
      for (const id of ['TAWA', 'AVALOKITESHVARA'] as const) await phone.addPreset(id);
      pc.pass();
      for (const id of ['TAWA', 'AVALOKITESHVARA'] as const) await pc.addPreset(id);
      const number = (await phone.practices()).length;
      await phone.malas(1);
      await phone.mantras(10);
      await pc.malas(2);
      await pc.mantras(20);
      await meet(phone, pc);
      expect(await phone.dump()).toEqual(await pc.dump());
      expect((await phone.practices()).length).toBe(number);
      expect(await phone.total()).toBe(3);
      expect([await phone.loose(), await pc.loose()]).toEqual([10, 20]);
    }));

  test('a backup of the phone in the PC is not counted twice', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [at(20)], 'COUNT', 50);
      await phone.malas(4);
      await phone.mantras(30);
      await pc.import(await phone.export());
      await pc.malas(1);
      await meet(phone, pc);
      expect(await phone.dump()).toEqual(await pc.dump());
      expect(await phone.total()).toBe(55);
      expect([await phone.loose(), await pc.loose()]).toEqual([30, 30]);
    }));

  test('an import while paired replaces the data of both', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT');
      await phone.malas(4);
      const backup = await phone.export();
      await meet(phone, pc);
      await phone.malas(7);
      await pc.add('Another');
      await meet(phone, pc);
      await pc.import(backup);
      for (let i = 0; i < 2; i++) await meet(phone, pc);
      expect(await phone.dump()).toEqual(await pc.dump());
      expect(await phone.total()).toBe(4);
      expect((await phone.practices()).map((p) => p.name)).toEqual(['Mantra']);
    }));

  test('a reminder answered on the phone goes from the screen of the PC, and comes back with the answer', () =>
    pair(async (phone, pc) => {
      await phone.add('Shiné', [at(10)]);
      await meet(phone, pc);
      await pc.tick();
      await pc.tick(at(10));
      expect(await pc.shown()).toEqual(['Shiné']);
      const practice = (await only(phone)).id;
      const slot = (await slotsOfPractice(phone.db.exec, practice))[0]!.id;
      await answerInApp(phone.db, phone.env, { practiceId: practice, date: TODAY, slotId: slot, status: 'COMPLETED' });
      await meet(phone, pc);
      expect(await pc.shown()).toEqual([]);
      const today = async () => (await allOccurrences(pc.db.exec)).filter((o) => o.scheduledDate === TODAY);
      expect((await today()).map((o) => o.state)).toEqual(['RESOLVED']);
      await clearAnswer(phone.db, phone.env, practice, TODAY, slot);
      await meet(phone, pc);
      expect((await today()).map((o) => o.state)).toEqual([OCCURRENCE.FIRED]);
    }));

  test('what one device heard from another reaches a third one', () =>
    trio(async (a, b, c) => {
      await a.add('Mantra', [at(20)], 'COUNT');
      await a.add('Goes');
      await meet(a, b, c);
      await a.malas(2);
      await a.mantras(60);
      await deletePractice(a.db, a.env, (await a.practices()).find((p) => p.name === 'Goes')!.id);
      await c.mantras(70);
      await meet(a, b);
      // a is off from here on.
      await meet(b, c);
      expect(await b.dump()).toEqual(await c.dump());
      expect(await c.total()).toBe(2);
      expect(await c.loose()).toBe(70);
      await meet(c, a);
      await meet(a, b, c);
      expect([await a.dump(), await c.dump()]).toEqual([await b.dump(), await b.dump()]);
      expect([await a.loose(), await b.loose(), await c.loose()]).toEqual([60, 0, 70]);
    }));

  test('single mantras of two practices that became one add up to a mala', () =>
    trio(async (a, b, c) => {
      await a.add('Alpha', [], 'COUNT');
      await b.add('Beta', [], 'COUNT');
      await c.receive(await a.read());
      await c.receive(await b.read());
      for (const practice of await c.practices()) {
        for (let i = 0; i < 60; i++) await countMantra(c.db, c.env, practice.id, TODAY);
      }
      await b.rename('Alpha');
      await meet(a, b);
      for (let i = 0; i < 2; i++) await meet(a, b, c);
      expect([(await a.practices()).length, (await b.practices()).length, (await c.practices()).length]).toEqual([1, 1, 1]);
      expect([await a.total(), await b.total(), await c.total()]).toEqual([1, 1, 1]);
      expect([await a.loose(), await b.loose(), await c.loose()]).toEqual([0, 0, 12]);
    }));

  test('it does not matter in which order three devices hear of each other', async () => {
    const totals: string[] = [];
    const orders: [number, number][] = [0, 1, 2].flatMap((x) => [0, 1, 2].map((y): [number, number] => [x, y])).filter(([x, y]) => x !== y);
    for (const [first, last] of orders) {
      await group(3, async (devices) => {
        await devices[0]!.add('Mantra', [at(20)], 'COUNT', 10);
        await meet(...devices);
        await devices[0]!.malas(2);
        await devices[1]!.answer(3);
        await devices[1]!.rename('Renamed');
        await devices[2]!.setDay(4);
        await devices[2]!.mantras(110);
        const states = [];
        for (const device of devices) states.push(await device.read());
        const middle = 3 - first - last;
        for (const device of devices) {
          for (const from of [first, middle, last]) await device.receive(states[from]!);
        }
        const reference = await devices[0]!.dump();
        for (const device of devices) {
          expect(await device.dump(), `${first}, ${last}`).toEqual(reference);
        }
        expect(await devices[0]!.total()).toBe(10 + 2 + 3 + 4 + 1);
        totals.push(JSON.stringify(reference));
      });
    }
    expect(new Set(totals).size).toBe(1);
  });

  test('a device that joins later or again brings only what is new', () =>
    group(4, async ([a, b, c, again]) => {
      await a!.add('Mantra', [at(20)], 'COUNT', 10);
      await meet(a!, b!, c!);
      await a!.mantras(110);
      await b!.mantras(60);
      await c!.malas(3);
      await c!.mantras(7);
      await meet(a!, b!, c!);
      // c was disconnected and joined again: the same tables, but a new name and no journal.
      await again!.import(await c!.export());
      await again!.malas(1);
      await again!.mantras(5);
      await b!.malas(1);
      await b!.mantras(2);
      await meet(again!, a!);
      await meet(b!, a!);
      await meet(a!, b!, again!);
      expect([await b!.dump(), await again!.dump()]).toEqual([await a!.dump(), await a!.dump()]);
      expect((await a!.practices()).length).toBe(1);
      expect(await a!.total()).toBe(10 + 1 + 3 + 1 + 1);
      expect([await a!.loose(), await b!.loose(), await again!.loose()]).toEqual([2, 60 + 2, 7 + 5]);
    }));

  test('a practice deleted while a device was disconnected comes back with that device', () =>
    trio(async (a, b, again) => {
      await a.add('Mantra', [], 'COUNT');
      await a.malas(2);
      await meet(a, b);
      await again.import(await b.export());
      await deletePractice(a.db, a.env, (await only(a)).id);
      await meet(a, b);
      expect((await b.practices()).length).toBe(0);
      await meet(again, a, b);
      expect([await a.total(), await b.total(), await again.total()]).toEqual([2, 2, 2]);
    }));

  test('the same ready-made practice on four devices becomes one', () =>
    quartet(async (devices) => {
      for (const device of devices) {
        device.pass();
        for (const id of ['TAWA', 'AVALOKITESHVARA'] as const) await device.addPreset(id);
        await device.malas(1);
        await device.mantras(30);
      }
      const number = (await devices[0]!.practices()).length;
      await meet(devices[0]!, devices[1]!);
      await meet(devices[2]!, devices[3]!);
      await meet(devices[1]!, devices[2]!);
      await meet(devices[3]!, devices[0]!);
      await meet(...devices);
      const reference = await devices[0]!.dump();
      for (const device of devices) {
        expect(await device.dump()).toEqual(reference);
        expect((await device.practices()).length).toBe(number);
        expect(await device.total()).toBe(4);
        expect(await device.loose()).toBe(30);
      }
    }));

  test('an answer whose reminder time was deleted elsewhere is kept once', () =>
    trio(async (a, b, c) => {
      await a.add('Mantra', [at(8)], 'COUNT');
      await meet(a, b, c);
      await a.answer(2);
      await meet(a, b, c);
      const practice = (await only(a)).id;
      a.pass();
      const slots = await slotsOfPractice(a.db.exec, practice);
      await deleteReminderSlot(a.db, a.env, practice, slots[0]!.id);
      await a.read();
      await b.answer(3);
      await meet(b, c);
      await meet(c, a);
      await meet(a, b, c);
      expect([await a.total(), await b.total(), await c.total()]).toEqual([3, 3, 3]);
      expect(await a.dump()).toEqual(await b.dump());
    }));

  test('mantras taken back from the same malas on three devices are missing once each', () =>
    trio(async (a, b, c) => {
      await a.add('Mantra', [], 'COUNT');
      await a.malas(3);
      await meet(a, b, c);
      await a.mantras(-1);
      await b.mantras(-110);
      await c.mantras(-2);
      await meet(a, b);
      await meet(b, c);
      await meet(a, b, c);
      const devices = [a, b, c];
      for (const device of devices) expect(await device.total()).toBe(await a.total());
      let loose = 0;
      for (const device of devices) loose += await device.loose();
      expect(3 * 108 - 113).toBe((await a.total()) * 108 + loose);
    }));

  test('whatever the devices do, they agree and no mantra is lost or doubled', { timeout: 300_000 }, async () => {
    for (let seed = 1; seed <= 25; seed++) {
      await group(2 + (seed % 4), async (devices) => {
        const rand = random(seed);
        await devices[0]!.add('Mantra', [at(20)], 'COUNT', 1_000);
        await meet(...devices);
        let mantras = 1_000 * 108;
        for (let step = 0; step < 80; step++) {
          const device = pick(rand, devices);
          const before = await device.mantraCount();
          switch (nextInt(rand, 0, 9)) {
            case 0:
              await device.malas(nextInt(rand, 1, 5), addDays(TODAY, -nextInt(rand, 0, 3)));
              break;
            case 5:
              await device.setDay(nextInt(rand, 0, 8), addDays(TODAY, -nextInt(rand, 0, 3)));
              break;
            case 1:
            case 2:
              await device.mantras(nextInt(rand, 1, 90));
              break;
            case 3:
              await device.mantras(-nextInt(rand, 1, 40));
              break;
            case 4:
              await device.rename(`Mantra ${step}`);
              break;
          }
          mantras += (await device.mantraCount()) - before;
          const others = devices.filter((d) => d !== device);
          switch (nextInt(rand, 0, 6)) {
            case 0:
            case 1:
              await pick(rand, others).receive(await device.read());
              break;
            case 2:
              await meet(device, pick(rand, others));
              break;
          }
        }
        await meet(...devices);
        const reference = await devices[0]!.dump();
        for (const device of devices) expect(await device.dump(), `seed ${seed}`).toEqual(reference);
        let loose = 0;
        for (const device of devices) loose += await device.loose();
        expect((await devices[0]!.total()) * 108 + loose, `seed ${seed}`).toBe(mantras);
      });
    }
  });

  test('malas of an earlier day add up on that day', () =>
    trio(async (a, b, c) => {
      const earlier = addDays(TODAY, -20);
      await a.add('Mantra', [], 'COUNT');
      await meet(a, b, c);
      await a.malas(2, earlier);
      await b.malas(3, earlier);
      await c.malas(1);
      await meet(a, b);
      await meet(b, c);
      await meet(a, b, c);
      for (const device of [a, b, c]) {
        expect(await device.malasOf(earlier)).toBe(5);
        expect(await device.malasOf(TODAY)).toBe(1);
        expect(await device.total()).toBe(6);
      }
    }));

  test('a day that was changed is the same everywhere, also below what the reminders were answered with', () =>
    trio(async (a, b, c) => {
      await a.add('Mantra', [at(8)], 'COUNT');
      await meet(a, b, c);
      await a.answer(4);
      await b.malas(3);
      await meet(a, b, c);
      expect(await c.malasOf(TODAY)).toBe(7);
      for (const malas of [9, 5, 2, 0, 6]) {
        await c.setDay(malas);
        await meet(c, a);
        // c is off, b hears of it from a.
        await meet(a, b);
        expect([await a.malasOf(TODAY), await b.malasOf(TODAY), await c.malasOf(TODAY)]).toEqual([malas, malas, malas]);
        expect(await a.dump()).toEqual(await b.dump());
        expect(await a.dump()).toEqual(await c.dump());
      }
    }));

  test('malas have no time finer than the day, neither in the tables nor in what is sent', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [at(8)], 'COUNT');
      await meet(phone, pc);
      await phone.answer(2);
      await phone.malas(1);
      await phone.mantras(110);
      await pc.malas(1, addDays(TODAY, -3));
      await meet(phone, pc);
      const midnight = /\d{4}-\d\d-\d\dT00:00:00Z/;
      for (const device of [phone, pc]) {
        const practice = (await only(device)).id;
        const rows = await device.entries(practice);
        expect(rows).toHaveLength(3);
        for (const row of rows) expect(row.answeredAt).toBe(`${row.date}T00:00:00Z`);
        expect(rows.map((r) => r.minuteOfDay)).toEqual([null, null, null]);
        const counted = [...(await device.read()).values()].filter((item) => MALA_KINDS.includes(item.key.kind));
        expect(new Set(counted.map((item) => item.key.kind))).toEqual(new Set(MALA_KINDS));
        for (const item of counted) {
          // The number of the change, or the start of the day with that number.
          expect(item.at % 86_400_000, `a time in ${JSON.stringify(item)}`).toBeLessThan(100_000);
          if (item.content?.type === 'entry') {
            expect(midnight.test(item.content.answeredAt), `a time in ${JSON.stringify(item)}`).toBe(true);
          }
        }
      }
    }));

  test('the note of a sitting reaches the others, changes and goes with the later edit', () =>
    trio(async (a, b, c) => {
      await a.add('Shiné', [at(8)]);
      await meet(a, b, c);
      const practice = (await only(a)).id;
      const slot = (await slotsOfPractice(a.db.exec, practice))[0]!.id;
      a.pass();
      await answerInApp(a.db, a.env, { practiceId: practice, date: TODAY, slotId: slot, status: 'COMPLETED', minutes: 5 });
      await addExtra(a.db, a.env, practice, TODAY, 10);
      await meet(a, b);
      const notes: (string | null)[] = ['Calm', 'Restless', null];
      for (const [index, note] of notes.entries()) {
        const writer = [a, b, a][index]!;
        const own = (await only(writer)).id;
        const rows = await writer.entries(own);
        writer.pass();
        for (const row of rows) {
          await setSittingNotes(writer.db, own, row.date, new Map([[row.slotId, note ?? '']]));
        }
        await writer.read();
        await meet(a, b);
        await meet(b, c);
        for (const device of [a, b, c]) {
          const found = (await device.entries((await only(device)).id)).map((e) => e.note);
          expect(found).toEqual([note, note]);
        }
      }
    }));

  test('malas and notes survive a backup', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [at(8)], 'COUNT');
      await phone.answer(2);
      await phone.malas(3);
      await phone.malas(4, addDays(TODAY, -40));
      const practice = (await only(phone)).id;
      await addExtra(phone.db, phone.env, practice, TODAY, 5);
      const unanswered = (await phone.entries(practice)).find((e) => e.value === null)!;
      await setSittingNotes(phone.db, practice, unanswered.date, new Map([[unanswered.slotId, 'Calm']]));
      await pc.import(await phone.export());
      expect(await phone.dump()).toEqual(await pc.dump());
      expect((await pc.entries((await only(pc)).id)).flatMap((e) => (e.note === null ? [] : [e.note]))).toEqual(['Calm']);
    }));

  test('merging does not depend on the side', () =>
    pair(async (phone, pc) => {
      for (const device of [phone, pc]) {
        device.pass();
        for (const id of PRESET_IDS) await device.addPreset(id);
        await device.malas(2);
        await device.mantras(3);
      }
      const one = await phone.read();
      const other = await pc.read();
      const merged = syncMerge(one, other, findPreset);
      expect(await fingerprint(merged)).toBe(await fingerprint(syncMerge(other, one, findPreset)));
      expect(sameState(merged, syncMerge(merged, one, findPreset))).toBe(true);
      expect(sameState(merged, syncMerge(other, merged, findPreset))).toBe(true);
      expect(sameState(merged, syncMerge(merged, merged, findPreset))).toBe(true);
    }));

  test('devices that shared their single mantras go on with the same malas', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT', 10);
      await meet(phone, pc);
      await phone.malas(4);
      await pc.malas(1);
      await meet(phone, pc);
      // Of the four malas of the phone two were filled by both, and 14 mantras are loose.
      for (const device of [phone, pc]) {
        await device.haveFormerCounts({ device0: 150, device1: 100, 'copied by device1': -20 }, 2);
      }
      const before = [await phone.dump(), await pc.dump()];
      expect(sameState(await phone.read(), await pc.read())).toBe(true);
      const kinds = new Set((await allSyncItems(phone.db.exec)).map((i) => i.kind));
      expect(kinds).toEqual(new Set(['PRACTICE', 'OFFSET', 'ORIGIN', 'DAY']));
      expect([...(await phone.read()).values()].filter((i) => i.key.kind === 'ORIGIN')).toHaveLength(2);
      for (let i = 0; i < 2; i++) await meet(phone, pc);
      expect([await phone.dump(), await pc.dump()]).toEqual(before);
      expect([await phone.total(), await pc.total()]).toEqual([15, 15]);
      expect([await phone.loose(), await pc.loose()]).toEqual([14, 14]);
      await pc.mantras(-15);
      await meet(phone, pc);
      expect([await phone.total(), await pc.total()]).toEqual([14, 14]);
    }));

  test('mantras taken back below nothing before stay taken off the total', () =>
    pair(async (phone, pc) => {
      await phone.add('Mantra', [], 'COUNT', 10);
      await meet(phone, pc);
      for (const device of [phone, pc]) await device.haveFormerCounts({ device0: -3, device1: -2 }, 0);
      const known = await phone.read();
      pc.pass();
      // Nobody changed the starting total now: that would win over a change made on another device.
      expect(sameState(known, await pc.read())).toBe(true);
      for (let i = 0; i < 2; i++) await meet(phone, pc);
      expect([await phone.total(), await pc.total()]).toEqual([9, 9]);
      expect([await phone.loose(), await pc.loose()]).toEqual([103, 103]);
    }));
});

