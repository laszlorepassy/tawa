import { describe, expect, test } from 'vitest';
import { localClock } from '../domain/dates';
import { resolveOccurrenceInstant } from '../domain/reminders';
import type { Db } from './db';
import { createPractice, deletePractice, deleteReminderSlot, editPractice, findEarlierMalas, setArchived, setPracticeTimer, arrangePractices, type NewPractice } from './practices';
import { isoInstant, type Alarms, type Env } from './planner';
import { allPractices, entriesOfDay, findPractice, insertEntry, slotsOfPractice } from './queries';
import { openNodeDb } from './node-db';
import { openSchema } from './schema';
import { NO_SLOT } from './rows';

const TODAY = '2026-12-01';
const NOW = resolveOccurrenceInstant(TODAY, 7 * 60);
const noAlarms: Alarms = {
  schedule: async () => true,
  cancel: async () => {},
};
const env: Env = { alarms: noAlarms, now: () => NOW };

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

const fresh = async (): Promise<Db> => {
  const db = openNodeDb();
  await openSchema(db);
  return db;
};

describe('creating and editing practices', () => {
  test('a new practice is stored with its reminder times, and its creation time is the clock', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ timerMinutes: 20 }), [
      { id: 0, minuteOfDay: 720, enabled: true },
      { id: 0, minuteOfDay: 480, enabled: false },
    ]);

    const row = await findPractice(db.exec, id);
    expect(row?.createdAt).toBe(isoInstant(NOW));
    expect(row?.timerMinutes).toBe(20);
    expect(row?.archived).toBe(false);
    // Listed by time, as the unique index on (practice, time) gives them.
    expect((await slotsOfPractice(db.exec, id)).map((s) => [s.minuteOfDay, s.enabled])).toEqual([
      [480, false],
      [720, true],
    ]);
  });

  test('a practice created with earlier malas keeps them as its offset', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT' }), [], 250);

    expect(await findEarlierMalas(db, id)).toBe(250);
  });

  test('editing keeps what the editor does not know: archive, creation, timer, order, malas', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT', timerMinutes: 9 }), [], 40);
    await arrangePractices(db, [id]);
    const before = await findPractice(db.exec, id);

    await editPractice(db, env, { id, name: 'Mantra', colorArgb: 3, notes: 'x', practiceType: 'COUNT', dailyGoal: 2, mantraGoal: 108, weeklyGoal: null });

    const after = await findPractice(db.exec, id);
    expect(after?.name).toBe('Mantra');
    expect(after?.dailyGoal).toBe(2);
    expect(after?.createdAt).toBe(before?.createdAt);
    expect(after?.timerMinutes).toBe(9);
    expect(after?.mantraOrder).toBe(0);
    expect(after?.malaOffset).toBe(40);

    await editPractice(db, env, { id, name: 'Mantra', colorArgb: 3, notes: 'x', practiceType: 'COUNT', dailyGoal: 2, mantraGoal: 108, weeklyGoal: null }, [], 5);
    expect((await findPractice(db.exec, id))?.malaOffset).toBe(5);
  });

  test('reminder times can trade places in one save', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice(), [
      { id: 0, minuteOfDay: 480, enabled: true },
      { id: 0, minuteOfDay: 720, enabled: true },
    ]);
    const [first, second] = await slotsOfPractice(db.exec, id);

    await editPractice(
      db,
      env,
      { id, name: 'Shiné', colorArgb: 7, notes: null, practiceType: 'TIMED', dailyGoal: 1, mantraGoal: null, weeklyGoal: null },
      [
        { id: first?.id ?? 0, minuteOfDay: 720, enabled: true },
        { id: second?.id ?? 0, minuteOfDay: 480, enabled: true },
      ],
    );

    const slots = await slotsOfPractice(db.exec, id);
    expect(slots.map((s) => [s.id, s.minuteOfDay]).sort((a, b) => (a[0] ?? 0) - (b[0] ?? 0))).toEqual([
      [first?.id, 720],
      [second?.id, 480],
    ]);
  });
});

describe('archiving, timers and deleting', () => {
  test('archiving stamps the day, un-archiving clears it, and an unknown practice is an error', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice());

    await setArchived(db, env, id, true);
    expect((await findPractice(db.exec, id))?.archivedAt).toBe(localClock(NOW).date);
    await setArchived(db, env, id, false);
    expect((await findPractice(db.exec, id))?.archivedAt).toBeNull();
    await expect(setArchived(db, env, 999, true)).rejects.toThrow('Practice 999 not found');
  });

  test('the length of the sittings is kept within 1 and 180 minutes', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice());

    await setPracticeTimer(db, id, 0);
    expect((await findPractice(db.exec, id))?.timerMinutes).toBe(1);
    await setPracticeTimer(db, id, 500);
    expect((await findPractice(db.exec, id))?.timerMinutes).toBe(180);
  });

  test('a negative mala offset from former versions counts as none', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT' }), [], -30);

    expect(await findEarlierMalas(db, id)).toBe(0);
  });

  test('a sitting of a removed time stays as an extra one at its time; a counted one goes to the malas', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice(), [{ id: 0, minuteOfDay: 480, enabled: true }]);
    const slotId = (await slotsOfPractice(db.exec, id))[0]?.id ?? NO_SLOT;
    await insertEntry(db.exec, {
      practiceId: id, date: TODAY, slotId, status: 'COMPLETED', value: null,
      answeredAt: '2026-12-01T08:00:00Z', source: 'IN_APP', minutes: 12, minuteOfDay: null, note: 'calm',
    });
    // A "No" of the same time on another day goes with the time.
    await insertEntry(db.exec, {
      practiceId: id, date: '2026-11-30', slotId, status: 'MISSED', value: null,
      answeredAt: '2026-11-30T08:00:00Z', source: 'IN_APP', minutes: null, minuteOfDay: null, note: null,
    });

    await deleteReminderSlot(db, env, id, slotId);

    const day = await entriesOfDay(db.exec, id, TODAY);
    expect(day).toHaveLength(1);
    expect(day[0]).toMatchObject({ status: 'COMPLETED', minutes: 12, minuteOfDay: 480, note: 'calm' });
    expect(day[0]?.slotId).toBeLessThan(0);
    expect(await entriesOfDay(db.exec, id, '2026-11-30')).toEqual([]);
    expect(await slotsOfPractice(db.exec, id)).toEqual([]);
  });

  test('deleting a practice removes it and its entries', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice(), [{ id: 0, minuteOfDay: 480, enabled: true }]);
    await insertEntry(db.exec, {
      practiceId: id, date: TODAY, slotId: NO_SLOT, status: 'COMPLETED', value: null,
      answeredAt: '2026-12-01T08:00:00Z', source: 'IN_APP', minutes: null, minuteOfDay: null, note: null,
    });

    await deletePractice(db, env, id);

    expect(await allPractices(db.exec)).toEqual([]);
    expect(await entriesOfDay(db.exec, id, TODAY)).toEqual([]);
  });
});
