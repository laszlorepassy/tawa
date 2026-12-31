// The cases of UntimedSyncTest.kt that the data layer can run. Ported from desktop/src/test/.../UntimedSyncTest.kt.
// Not ported: the case about an extra time (`addExtra`), whose writer is not in the TypeScript app yet.
import { describe, expect, test } from 'vitest';
import { allPractices } from '../data/queries';
import { createDefaultPractice } from '../data/presets';
import { createPractice, deletePractice, editPractice, type NewPractice } from '../data/practices';
import { createDevice, meet, newClock, type TestDevice } from './testing/device';
import { FakeRelay } from './testing/fake-relay';
import { codeOf, newSecret } from './cipher';
import { newDeviceName } from './pairing-store';

const practiceNamed = (name: string, practiceType: NewPractice['practiceType'] = 'TIMED'): NewPractice => ({
  name,
  colorArgb: 7,
  notes: null,
  timerMinutes: 5,
  practiceType,
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
});

const list = async (d: TestDevice) => allPractices(d.db.exec);

const group = async (size: number): Promise<TestDevice[]> => {
  const relay = new FakeRelay();
  const clock = newClock();
  const code = codeOf(newSecret());
  const devices: TestDevice[] = [];
  for (let i = 0; i < size; i++) {
    const d = await createDevice(newDeviceName(), relay, clock);
    d.pairings.save({ code, device: d.name, isConfirmed: true });
    devices.push(d);
  }
  return devices;
};

describe('UntimedSyncTest (data layer)', () => {
  test('an untimed practice reaches the other', async () => {
    const [phone, pc] = await group(2);
    phone!.pass();
    await createPractice(phone!.db, phone!.env, practiceNamed('Yoga', 'UNTIMED'));
    await meet([phone!, pc!]);
    const rows = await list(pc!);
    expect(rows).toHaveLength(1);
    expect(rows[0]?.practiceType).toBe('UNTIMED');
  });

  test('the default practice that each device adds is one, and stays renamed', async () => {
    const [phone, pc] = await group(2);
    for (const d of [phone!, pc!]) {
      d.pass();
      await createDefaultPractice(d.db, d.env, 'hu');
    }
    await meet([phone!, pc!]);
    expect((await list(phone!)).length).toBe(1);
    expect((await list(pc!)).length).toBe(1);
    phone!.pass();
    const [first] = await list(phone!);
    await editPractice(phone!.db, phone!.env, { ...practiceNamed('Taichi'), id: first!.id });
    await meet([phone!, pc!]);
    expect((await list(pc!)).map((p: { name: string }) => p.name)).toEqual(['Taichi']);
  });

  test('the default practice is added once, and not to those who have it or deleted it', async () => {
    const [a, b, c] = await (async () => {
      const d = await group(3);
      return [d[0]!, d[1]!, d[2]!] as const;
    })();
    a.pass();
    await createDefaultPractice(a.db, a.env, 'hu');
    await meet([a, b]);
    b.pass();
    await createDefaultPractice(b.db, b.env, 'hu');
    expect((await list(b)).length).toBe(1);
    a.pass();
    const [mine] = await list(a);
    await deletePractice(a.db, a.env, mine!.id);
    await createDefaultPractice(a.db, a.env, 'hu');
    await meet([a, b]);
    expect([(await list(a)).length, (await list(b)).length]).toEqual([0, 0]);
    c.pass();
    await createDefaultPractice(c.db, c.env, 'hu');
    expect((await list(c)).length).toBe(1);
    await c.tables.forget();
    await meet([a, b, c]);
    expect([(await list(a)).length, (await list(b)).length, (await list(c)).length]).toEqual([0, 0, 0]);
  });

  test('the default practice deleted before the devices are connected stays away', async () => {
    const [phone, pc] = await group(2);
    for (const d of [phone!, pc!]) {
      d.pass();
      await createDefaultPractice(d.db, d.env, 'hu');
    }
    phone!.pass();
    const [mine] = await list(phone!);
    await deletePractice(phone!.db, phone!.env, mine!.id);
    for (const d of [phone!, pc!]) await d.tables.forget();
    await meet([phone!, pc!]);
    expect([(await list(phone!)).length, (await list(pc!)).length]).toEqual([0, 0]);
  });
});
