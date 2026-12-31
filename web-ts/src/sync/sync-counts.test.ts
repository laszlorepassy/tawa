// The mantra and malas cases of SyncTest.kt, on the data layer and the real writers (counter, entries, practices).
// Ported from desktop/src/test/.../SyncTest.kt; the names are the Kotlin ones.
import { describe, expect, test } from 'vitest';
import { allPractices } from '../data/queries';
import { addMantraMalas, countMantra, setDayMalas, stepBackMantra } from '../data/entries';
import { createPractice, deletePractice, deleteReminderSlot, editPractice, findEarlierMalas, type NewPractice } from '../data/practices';
import { slotsOfPractice } from '../data/queries';
import { createPreset } from '../data/presets';
import type { TestDevice } from './testing/device';
import { createDevice, meet, newClock } from './testing/device';
import { FakeRelay } from './testing/fake-relay';
import { codeOf, newSecret } from './cipher';
import { newDeviceName } from './pairing-store';
import { sameState } from './sync-tables';

const TODAY = '2026-12-01';

const count = (name: string): NewPractice => ({
  name,
  colorArgb: 7,
  notes: null,
  timerMinutes: 5,
  practiceType: 'COUNT',
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
});

type Row = { id: number; name: string; malaOffset: number; looseMantras: number; mantraGoal: number | null; practiceType: string };

const rows = async (d: TestDevice): Promise<Row[]> => (await allPractices(d.db.exec)) as Row[];

const valuesOf = async (d: TestDevice, sql: string, params: (number | string)[]): Promise<(number | null)[]> =>
  (await d.db.exec(sql, params)).map((r: Record<string, unknown>) => (r.value as number | null) ?? null);

/** The malas of the practice: the offset from before the app, and the ones in the days. */
const totalOf = async (d: TestDevice): Promise<number> => {
  let total = 0;
  for (const p of await rows(d)) {
    total += p.malaOffset + (await valuesOf(d, 'SELECT value FROM entries WHERE practiceId = ?', [p.id])).reduce<number>((s, v) => s + (v ?? 0), 0);
  }
  return total;
};

const looseOf = async (d: TestDevice): Promise<number> => (await rows(d)).reduce((s, p) => s + p.looseMantras, 0);

const malasOn = async (d: TestDevice, date: string): Promise<number> => {
  let sum = 0;
  for (const p of await rows(d)) {
    sum += (await valuesOf(d, 'SELECT value FROM entries WHERE practiceId = ? AND date = ?', [p.id, date])).reduce<number>((s, v) => s + (v ?? 0), 0);
  }
  return sum;
};

const mantraOf = async (d: TestDevice): Promise<number> => (await rows(d)).find((p) => p.practiceType === 'COUNT')!.id;

/** The mantras of the counter, as the app counts them: one at a time, or taken back. */
const mantras = async (d: TestDevice, number: number): Promise<void> => {
  const id = await mantraOf(d);
  for (let i = 0; i < Math.abs(number); i++) {
    d.pass();
    if (number > 0) await countMantra(d.db, d.env, id, TODAY);
    else await stepBackMantra(d.db, d.env, id, TODAY);
  }
  d.changed();
};

const malas = async (d: TestDevice, number: number): Promise<void> => {
  d.pass();
  await addMantraMalas(d.db, d.env, await mantraOf(d), TODAY, number);
  d.changed();
};

const setDay = async (d: TestDevice, total: number): Promise<void> => {
  d.pass();
  await setDayMalas(d.db, d.env, await mantraOf(d), TODAY, total);
  d.changed();
};

const setTotal = async (d: TestDevice, malaTotal: number): Promise<void> => {
  d.pass();
  const id = await mantraOf(d);
  const current = await totalOf(d);
  const row = (await rows(d)).find((p) => p.id === id)!;
  await d.db.exec('UPDATE practices SET looseMantras = 0, malaOffset = ? WHERE id = ?', [row.malaOffset + malaTotal - current, id]);
  d.changed();
};

const setEarlier = async (d: TestDevice, earlier: number | null): Promise<void> => {
  d.pass();
  const id = await mantraOf(d);
  const row = (await rows(d)).find((p) => p.id === id)!;
  await editPractice(
    d.db,
    d.env,
    { id, name: row.name, colorArgb: 7, notes: null, practiceType: 'COUNT', dailyGoal: 1, mantraGoal: row.mantraGoal, weeklyGoal: null },
    [],
    earlier,
  );
  d.changed();
};

const slotsOf = async (d: TestDevice, practiceId: number) => slotsOfPractice(d.db.exec, practiceId);

const pairOf = async (): Promise<[TestDevice, TestDevice]> => {
  const relay = new FakeRelay();
  const clock = newClock();
  const code = codeOf(newSecret());
  const out: TestDevice[] = [];
  for (const name of [newDeviceName(), newDeviceName()]) {
    const d = await createDevice(name, relay, clock);
    d.pairings.save({ code, device: d.name, isConfirmed: true });
    out.push(d);
  }
  return [out[0]!, out[1]!];
};

describe('SyncTest (mantras and malas)', () => {
  test('malas said on both add up', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, count('Mantra'));
    await phone.db.exec('UPDATE practices SET malaOffset = 100 WHERE id = ?', [id]);
    await meet([phone, pc]);
    await malas(phone, 2);
    await malas(pc, 3);
    for (let i = 0; i < 3; i++) await meet([phone, pc]);
    expect(await totalOf(phone)).toBe(105);
    expect(await totalOf(pc)).toBe(105);
  });

  test('the mantra goal goes over, and so does taking it away', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, count('Mantra'));
    await meet([phone, pc]);
    phone.pass();
    await editPractice(phone.db, phone.env, { id, name: 'Mantra', colorArgb: 7, notes: null, practiceType: 'COUNT', dailyGoal: 1, mantraGoal: 111_111, weeklyGoal: null }, []);
    await meet([phone, pc]);
    expect((await rows(phone))[0]!.mantraGoal).toBe(111_111);
    expect((await rows(pc))[0]!.mantraGoal).toBe(111_111);
    pc.pass();
    await editPractice(pc.db, pc.env, { id, name: 'Mantra', colorArgb: 7, notes: null, practiceType: 'COUNT', dailyGoal: 1, mantraGoal: null, weeklyGoal: null }, []);
    await meet([phone, pc]);
    expect((await rows(phone))[0]!.mantraGoal).toBeNull();
    expect((await rows(pc))[0]!.mantraGoal).toBeNull();
  });

  test('single mantras stay on their device until they fill a mala', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    await createPractice(phone.db, phone.env, count('Mantra'));
    await meet([phone, pc]);
    const known = await phone.tables.read(phone.name);
    await mantras(phone, 60);
    await mantras(pc, 70);
    // There is nothing to send.
    expect(sameState(known, await phone.tables.read(phone.name))).toBe(true);
    await meet([phone, pc]);
    expect([await looseOf(phone), await looseOf(pc)]).toEqual([60, 70]);
    expect([await totalOf(phone), await totalOf(pc)]).toEqual([0, 0]);
    await mantras(phone, 50);
    for (let i = 0; i < 3; i++) await meet([phone, pc]);
    expect([await looseOf(phone), await looseOf(pc)]).toEqual([2, 70]);
    expect([await malasOn(phone, TODAY), await malasOn(pc, TODAY)]).toEqual([1, 1]);
    // The mala is broken again.
    await mantras(phone, -3);
    await meet([phone, pc]);
    expect([await looseOf(phone), await looseOf(pc)]).toEqual([107, 70]);
    expect([await totalOf(phone), await totalOf(pc)]).toEqual([0, 0]);
  });

  test('a new total set on one is that of the other, which keeps its single mantras', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    await createPractice(phone.db, phone.env, count('Mantra'));
    await malas(phone, 5);
    await meet([phone, pc]);
    await mantras(phone, 10);
    await mantras(pc, 20);
    await setTotal(phone, 300);
    await meet([phone, pc]);
    expect([await totalOf(phone), await totalOf(pc)]).toEqual([300, 300]);
    expect([await looseOf(phone), await looseOf(pc)]).toEqual([0, 20]);
  });

  test('earlier malas go over when raised and when lowered, and the days stay', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const id = await createPractice(phone.db, phone.env, count('Mantra'));
    await meet([phone, pc]);
    await setEarlier(phone, 50_000);
    await malas(pc, 3);
    await meet([phone, pc]);
    await meet([phone, pc]);
    expect([await totalOf(phone), await totalOf(pc)]).toEqual([50_003, 50_003]);
    await setEarlier(pc, 120);
    await setDay(phone, 1);
    await meet([phone, pc]);
    await meet([phone, pc]);
    for (const d of [phone, pc]) {
      expect(await findEarlierMalas(d.db, id)).toBe(120);
      expect(await malasOn(d, TODAY)).toBe(1);
    }
    await setEarlier(phone, 0);
    // A later edit that does not touch them, before the other hears of the change.
    await setEarlier(pc, null);
    await meet([phone, pc]);
    await meet([phone, pc]);
    expect([await totalOf(phone), await totalOf(pc)]).toEqual([1, 1]);
  });

  test('a practice deleted on one goes, whatever was done to it on the other', async () => {
    const relay = new FakeRelay();
    const clock = newClock();
    const code = codeOf(newSecret());
    const [a, b, c] = await Promise.all([newDeviceName(), newDeviceName(), newDeviceName()].map((n) => createDevice(n, relay, clock))).then((d) => d as [TestDevice, TestDevice, TestDevice]);
    for (const d of [a, b, c]) d.pairings.save({ code, device: d.name, isConfirmed: true });
    a.pass();
    await createPractice(a.db, a.env, count('Mantra'));
    await meet([a, b, c]);
    const id = (await rows(a))[0]!.id;
    await deletePractice(a.db, a.env, id);
    await b.db.exec('UPDATE practices SET name = ? WHERE id = ?', ['Later', id]);
    b.changed();
    await malas(b, 2);
    await mantras(b, 5);
    await meet([b, c]);
    await meet([c, a]);
    await meet([a, b, c]);
    expect([(await rows(a)).length, (await rows(b)).length, (await rows(c)).length]).toEqual([0, 0, 0]);
  });

  test('what is deleted on one goes from the other', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    const stays = await createPractice(phone.db, phone.env, { ...count('Stays'), practiceType: 'TIMED' }, [
      { id: 0, minuteOfDay: 480, enabled: true },
      { id: 0, minuteOfDay: 540, enabled: true },
    ]);
    phone.pass();
    const goes = await createPractice(phone.db, phone.env, { ...count('Goes'), practiceType: 'TIMED' }, [{ id: 0, minuteOfDay: 480, enabled: true }]);
    await meet([phone, pc]);
    pc.pass();
    await deletePractice(pc.db, pc.env, goes);
    phone.pass();
    const slots = await slotsOf(phone, stays);
    await deleteReminderSlot(phone.db, phone.env, stays, slots.find((s) => s.minuteOfDay === 480)!.id);
    await meet([phone, pc]);
    expect((await rows(phone)).map((r) => r.name)).toEqual(['Stays']);
    expect((await rows(pc)).map((r) => r.name)).toEqual(['Stays']);
    expect((await slotsOf(pc, (await rows(pc))[0]!.id)).map((s) => s.minuteOfDay)).toEqual([540]);
  });

  test('the same ready-made practice on both becomes one', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    await createPreset(phone.db, phone.env, 'TAWA', 'hu');
    await createPreset(phone.db, phone.env, 'AVALOKITESHVARA', 'hu');
    pc.pass();
    await createPreset(pc.db, pc.env, 'TAWA', 'hu');
    await createPreset(pc.db, pc.env, 'AVALOKITESHVARA', 'hu');
    const number = (await rows(phone)).length;
    await malas(phone, 1);
    await mantras(phone, 10);
    await malas(pc, 2);
    await mantras(pc, 20);
    await meet([phone, pc]);
    expect((await rows(phone)).length).toBe(number);
    expect((await rows(pc)).length).toBe(number);
    expect(await totalOf(phone)).toBe(3);
    expect([await looseOf(phone), await looseOf(pc)]).toEqual([10, 20]);
  });

  test('a mala broken for a mantra taken back on one is gone from the other', async () => {
    const [phone, pc] = await pairOf();
    phone.pass();
    await createPractice(phone.db, phone.env, count('Mantra'));
    await malas(phone, 5);
    await mantras(phone, 1);
    await meet([phone, pc]);
    await mantras(phone, -1);
    await mantras(pc, -1);
    await meet([phone, pc]);
    expect([await totalOf(phone), await totalOf(pc)]).toEqual([4, 4]);
    expect([await looseOf(phone), await looseOf(pc)]).toEqual([0, 107]);
  });
});
