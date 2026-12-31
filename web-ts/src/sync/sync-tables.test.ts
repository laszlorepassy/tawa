// The cases of SyncTest.kt that the data layer can run: devices meet, each says what it has, and the records agree.
// Ported from desktop/src/test/.../SyncTest.kt (the case names are the Kotlin ones, translated where needed).
import { describe, expect, test } from 'vitest';
import { allPractices, findPractice } from '../data/queries';
import { createPractice, deletePractice, editPractice, setPracticeTimer, type NewPractice } from '../data/practices';
import { createDevice, meet, newClock, type TestDevice } from './testing/device';
import { FakeRelay } from './testing/fake-relay';
import { sameState } from './sync-tables';

const practice = (overrides: Partial<NewPractice> = {}): NewPractice => ({
  name: 'Shiné',
  colorArgb: 7,
  notes: null,
  timerMinutes: 5,
  practiceType: 'TIMED',
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
  ...overrides,
});

const names = async (d: TestDevice): Promise<string[]> =>
  (await allPractices(d.db.exec)).map((p: { name: string }) => p.name).sort();

const pairOf = async (): Promise<[TestDevice, TestDevice]> => {
  const relay = new FakeRelay();
  const clock = newClock();
  return [await createDevice('phone', relay, clock), await createDevice('pc', relay, clock)];
};

const groupOf = async (size: number): Promise<TestDevice[]> => {
  const relay = new FakeRelay();
  const clock = newClock();
  const devices: TestDevice[] = [];
  for (let i = 0; i < size; i++) devices.push(await createDevice(`device${i}`, relay, clock));
  return devices;
};

const group3 = async (): Promise<[TestDevice, TestDevice, TestDevice]> => {
  const d = await groupOf(3);
  return [d[0]!, d[1]!, d[2]!];
};

const group4 = async (): Promise<[TestDevice, TestDevice, TestDevice, TestDevice]> => {
  const d = await groupOf(4);
  return [d[0]!, d[1]!, d[2]!, d[3]!];
};

describe('SyncTest (data layer)', () => {
  test('both get what the other had, and doing it again changes nothing', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    await createPractice(phone.db, phone.env, practice({ name: 'Shiné' }));
    await meet([phone, pc]);
    expect(await names(pc)).toEqual(['Shiné']);
    const before = await phone.tables.read(phone.name);
    await meet([phone, pc]);
    expect(sameState(before, await phone.tables.read(phone.name))).toBe(true);
  });

  test('a practice deleted on one goes, whatever was done to it on the other', async () => {
    const [a, b, c] = await group3();
    a.pass();
    const id = await createPractice(a.db, a.env, practice({ name: 'Imádság' }));
    await meet([a, b, c]);
    b.pass();
    await setPracticeTimer(b.db, id, 9);
    c.pass();
    await deletePractice(c.db, c.env, id);
    await meet([a, b, c]);
    expect(await names(a)).toEqual([]);
    expect(await names(b)).toEqual([]);
  });

  test('what is deleted on one goes from the other', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, practice({ name: 'Ima' }));
    await meet([phone, pc]);
    pc.pass();
    await deletePractice(pc.db, pc.env, id);
    await meet([phone, pc]);
    expect(await names(phone)).toEqual([]);
  });

  test('the later change of the same thing wins, and changes of two things both stay', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, practice({ name: 'Eredeti' }));
    await meet([phone, pc]);
    phone.pass();
    await editPractice(phone.db, phone.env, { ...practice({ name: 'Első' }), id });
    pc.pass();
    await editPractice(pc.db, pc.env, { ...practice({ name: 'Második' }), id });
    await meet([phone, pc]);
    expect(await names(phone)).toEqual(await names(pc));
    expect(await names(phone)).toHaveLength(1);
  });

  test('corrected minutes go over', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, practice());
    await meet([phone, pc]);
    pc.pass();
    await setPracticeTimer(pc.db, id, 12);
    await meet([phone, pc]);
    expect((await findPractice(phone.db.exec, id))?.timerMinutes).toBe(12);
  });

  test('the mantra goal goes over, and so does taking it away', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, practice({ mantraGoal: 108 }));
    await meet([phone, pc]);
    pc.pass();
    await editPractice(pc.db, pc.env, { ...practice({ mantraGoal: null }), id });
    await meet([phone, pc]);
    expect((await findPractice(phone.db.exec, id))?.mantraGoal).toBeNull();
  });

  test('a practice deleted while a device was disconnected comes back with that device', async () => {
    const [a, b, again] = await group3();
    a.pass();
    const id = await createPractice(a.db, a.env, practice({ name: 'Hosszú' }));
    await meet([a, b, again]);
    again.pass();
    await deletePractice(a.db, a.env, id);
    await meet([a, b]);
    expect(await names(b)).toEqual([]);
    await meet([a, b, again]);
    expect(await names(again)).toEqual([]);
  });

  test('what one device heard from another reaches a third one', async () => {
    const [a, b, c] = await group3();
    a.pass();
    await createPractice(a.db, a.env, practice({ name: 'Tőle' }));
    await meet([a, b]);
    await meet([b, c]);
    expect(await names(c)).toEqual(['Tőle']);
  });

  test('it does not matter in which order three devices hear of each other', async () => {
    const [a, b, c] = await group3();
    a.pass();
    await createPractice(a.db, a.env, practice({ name: 'A' }));
    b.pass();
    await createPractice(b.db, b.env, practice({ name: 'B' }));
    await meet([c, b, a]);
    expect(await names(a)).toEqual(['A', 'B']);
    expect(await names(c)).toEqual(['A', 'B']);
  });

  test('a device that joins later or again brings only what is new', async () => {
    const [a, b, c, d] = await group4();
    a.pass();
    await createPractice(a.db, a.env, practice({ name: 'Első' }));
    await meet([a, b, c]);
    d.pass();
    await createPractice(d.db, d.env, practice({ name: 'Új' }));
    await meet([a, b, c, d]);
    expect(await names(a)).toEqual(['Első', 'Új']);
    expect(await names(b)).toEqual(['Első', 'Új']);
  });

  test('the same practice on four devices, and on each other, is one practice', async () => {
    const devices = await group4();
    for (const d of devices) {
      d.pass();
      await createPractice(d.db, d.env, practice({ name: 'Ugyanaz' }));
    }
    await meet(devices);
    expect(await names(devices[0])).toHaveLength(1);
  });
});
