// The cases of desktop/src/test/.../UntimedSyncTest.kt, one test per Kotlin test, with the same names, steps and expected
// values. The devices are those of SyncDevices.kt (sync/testing/sync-devices.ts).
import { describe, expect, test } from 'vitest';
import { addExtra, answerInApp } from '../data/entries';
import { deletePractice } from '../data/practices';
import { TODAY, at, group, meet } from './testing/sync-devices';

describe('UntimedSyncTest', () => {
  test('an untimed practice and what was done of it reach the other', () =>
    group(2, async ([phone, pc]) => {
      await phone!.add('Yoga', [at(8)], 'UNTIMED');
      const practice = (await phone!.practices())[0]!.id;
      const slot = (await phone!.slots(practice))[0]!.id;
      await answerInApp(phone!.db, phone!.env, { practiceId: practice, date: TODAY, slotId: slot, status: 'COMPLETED' });
      await meet(phone!, pc!);
      expect((await pc!.practices())[0]!.practiceType).toBe('UNTIMED');
      const entries = await pc!.entries((await pc!.practices())[0]!.id);
      expect(entries).toHaveLength(1);
      expect(entries[0]!.status).toBe('COMPLETED');
      expect(await phone!.dump()).toEqual(await pc!.dump());
    }));

  test('the default practice that each device adds is one, and stays renamed', () =>
    group(2, async ([phone, pc]) => {
      for (const device of [phone!, pc!]) await device.addDefault();
      await meet(phone!, pc!);
      expect([(await phone!.practices()).length, (await pc!.practices()).length]).toEqual([1, 1]);
      await phone!.rename('Taichi');
      await meet(phone!, pc!);
      const names = [...(await phone!.practices()), ...(await pc!.practices())].map((p) => p.name);
      expect(names).toEqual(['Taichi', 'Taichi']);
      expect(await phone!.dump()).toEqual(await pc!.dump());
    }));

  test('the default practice is added once, and not to those who have it or deleted it', () =>
    group(3, async ([a, b, c]) => {
      await a!.addDefault();
      await meet(a!, b!);
      // b got it from a before it could add its own.
      await b!.addDefault();
      expect((await b!.practices()).length).toBe(1);
      await deletePractice(a!.db, a!.env, (await a!.practices())[0]!.id);
      await a!.addDefault();
      await meet(a!, b!);
      expect([(await a!.practices()).length, (await b!.practices()).length]).toEqual([0, 0]);
      // c adds its own while it is not connected yet.
      await c!.addDefault();
      expect((await c!.practices()).length).toBe(1);
      await c!.forget();
      await meet(a!, b!, c!);
      expect([(await a!.practices()).length, (await b!.practices()).length, (await c!.practices()).length]).toEqual([0, 0, 0]);
    }));

  test('the default practice deleted before the devices are connected stays away', () =>
    group(2, async ([phone, pc]) => {
      for (const device of [phone!, pc!]) await device.addDefault();
      await deletePractice(phone!.db, phone!.env, (await phone!.practices())[0]!.id);
      for (const device of [phone!, pc!]) await device.forget();
      await meet(phone!, pc!);
      expect([(await phone!.practices()).length, (await pc!.practices()).length]).toEqual([0, 0]);
    }));

  test('the default practice in use is not lost to a deletion from before', () =>
    group(2, async ([phone, pc]) => {
      for (const device of [phone!, pc!]) await device.addDefault();
      await deletePractice(phone!.db, phone!.env, (await phone!.practices())[0]!.id);
      pc!.pass();
      await addExtra(pc!.db, pc!.env, (await pc!.practices())[0]!.id, TODAY, null);
      for (const device of [phone!, pc!]) await device.forget();
      await meet(phone!, pc!);
      for (const device of [phone!, pc!]) {
        expect((await device.entries((await device.practices())[0]!.id)).length).toBe(1);
      }
      expect(await phone!.dump()).toEqual(await pc!.dump());
    }));
});
