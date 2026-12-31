import { describe, expect, test } from 'vitest';
import { addDays } from '../domain/dates';
import { resolveOccurrenceInstant } from '../domain/reminders';
import { createPractice, deletePractice, deleteReminderSlot, setArchived, type NewPractice } from './practices';
import { reconcile, replanAll, sweepMidnight, OCCURRENCE, type Alarms, type Env } from './planner';
import { allOccurrences, deleteOccurrence, insertEntry, upsertOccurrence, type OccurrenceRow } from './queries';
import { openNodeDb } from './node-db';
import { openSchema } from './schema';
import type { Db } from './db';

const TODAY = '2026-12-01';
const at = (minute: number, date = TODAY): number => resolveOccurrenceInstant(date, minute);
const HOUR = 3_600_000;

/** Records what the planner arms and cancels; `now` moves with the test. */
const clock = (start: number) => {
  let now = start;
  const armed = new Map<number, number>();
  const cancelled: number[] = [];
  const alarms: Alarms = {
    schedule: async (id, atEpochMs) => {
      armed.set(id, atEpochMs);
      return true;
    },
    cancel: async (id) => {
      cancelled.push(id);
      armed.delete(id);
    },
  };
  const env: Env = { alarms, now: () => now };
  return {
    env,
    armed,
    cancelled,
    set: (next: number) => {
      now = next;
    },
  };
};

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

const occurrencesOf = (db: Db): Promise<OccurrenceRow[]> => allOccurrences(db.exec);

const SLOT = { id: 0, minuteOfDay: 480, enabled: true };

describe('the planning of reminders', () => {
  test('a practice is planned for today and the next three days, each with its alarm', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    await createPractice(db, c.env, practice(), [SLOT]);

    const occurrences = await occurrencesOf(db);
    expect(occurrences.map((o) => o.scheduledDate).sort()).toEqual(
      [0, 1, 2, 3].map((i) => addDays(TODAY, i)),
    );
    expect(occurrences.every((o) => o.state === OCCURRENCE.ARMED)).toBe(true);
    expect(occurrences.every((o) => o.exact)).toBe(true);
    expect(occurrences.find((o) => o.scheduledDate === TODAY)?.scheduledAtEpochMs).toBe(at(480));
    expect(occurrences.find((o) => o.scheduledDate === TODAY)?.resolveDeadlineMs).toBe(at(480) + 24 * HOUR);
    expect([...c.armed.values()].sort()).toEqual([0, 1, 2, 3].map((i) => at(480, addDays(TODAY, i))).sort());
  });

  test('a time already past when it is set waits for an answer, without ringing', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(540));
    await createPractice(db, c.env, practice(), [SLOT]);

    const today = (await occurrencesOf(db)).find((o) => o.scheduledDate === TODAY);
    expect(today?.state).toBe(OCCURRENCE.FIRED);
    expect((await occurrencesOf(db)).filter((o) => o.state === OCCURRENCE.ARMED)).toHaveLength(3);
    expect(c.armed.has(today?.id ?? -1)).toBe(false);
  });

  test('a practice with no enabled reminder time plans nothing', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    await createPractice(db, c.env, practice(), [{ ...SLOT, enabled: false }]);

    expect(await occurrencesOf(db)).toEqual([]);
  });

  test('archiving cancels every alarm and removes the occurrences; un-archiving plans them again', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    const id = await createPractice(db, c.env, practice(), [SLOT]);
    const armedIds = (await occurrencesOf(db)).map((o) => o.id);

    await setArchived(db, c.env, id, true);
    expect(await occurrencesOf(db)).toEqual([]);
    expect(armedIds.every((i) => c.cancelled.includes(i))).toBe(true);

    await setArchived(db, c.env, id, false);
    expect(await occurrencesOf(db)).toHaveLength(4);
  });

  test('a time answered today is not planned for today, and the other days still are', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    const id = await createPractice(db, c.env, practice(), [SLOT]);
    const today = (await occurrencesOf(db)).find((o) => o.scheduledDate === TODAY);
    await deleteOccurrence(db.exec, today?.id ?? -1);
    const slotId = (await db.exec('SELECT id FROM reminder_slots'))[0]?.id as number;
    await insertEntry(db.exec, {
      practiceId: id,
      date: TODAY,
      slotId,
      status: 'COMPLETED',
      value: null,
      answeredAt: '2026-12-01T07:30:00Z',
      source: 'IN_APP',
      minutes: null,
      minuteOfDay: null,
      note: null,
    });

    await replanAll(db, c.env);

    const dates = (await occurrencesOf(db)).map((o) => o.scheduledDate);
    expect(dates).not.toContain(TODAY);
    expect(dates).toHaveLength(3);
  });

  test('a deleted reminder time loses its armed occurrences and alarms', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    const id = await createPractice(db, c.env, practice(), [SLOT, { id: 0, minuteOfDay: 1080, enabled: true }]);
    const slots = await db.exec('SELECT id, minuteOfDay FROM reminder_slots ORDER BY minuteOfDay');
    const second = slots.find((s) => s.minuteOfDay === 1080)?.id as number;
    const before = (await occurrencesOf(db)).filter((o) => o.slotId === second).map((o) => o.id);
    expect(before).toHaveLength(4);

    await deleteReminderSlot(db, c.env, id, second);

    expect((await occurrencesOf(db)).some((o) => o.slotId === second)).toBe(false);
    expect(before.every((i) => c.cancelled.includes(i))).toBe(true);
  });

  test('a reminder that rang rings again only when its time was moved to later in the day', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(300));
    await createPractice(db, c.env, practice(), [SLOT]);
    const today = (await occurrencesOf(db)).find((o) => o.scheduledDate === TODAY) as OccurrenceRow;
    // It rang at 07:00, when the reminder was set for it.
    await upsertOccurrence(db.exec, { ...today, state: OCCURRENCE.FIRED, scheduledAtEpochMs: at(420) });

    c.set(at(450));
    await replanAll(db, c.env);
    expect((await occurrencesOf(db)).find((o) => o.id === today.id)?.state).toBe(OCCURRENCE.ARMED);

    await upsertOccurrence(db.exec, { ...today, state: OCCURRENCE.FIRED, scheduledAtEpochMs: at(420) });
    c.set(at(540));
    await replanAll(db, c.env);
    expect((await occurrencesOf(db)).find((o) => o.id === today.id)?.state).toBe(OCCURRENCE.FIRED);
  });

  test('deleting a practice cancels all of its alarms', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    const id = await createPractice(db, c.env, practice(), [SLOT]);
    const ids = (await occurrencesOf(db)).map((o) => o.id);

    await deletePractice(db, c.env, id);

    expect(await occurrencesOf(db)).toEqual([]);
    expect(ids.every((i) => c.cancelled.includes(i))).toBe(true);
  });
});

describe('the closing of occurrences', () => {
  test('a late armed reminder is armed for now, and one past its deadline is abandoned', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    await createPractice(db, c.env, practice(), [SLOT]);

    c.set(at(481));
    await reconcile(db, c.env);
    const today = (await occurrencesOf(db)).find((o) => o.scheduledDate === TODAY);
    expect(c.armed.get(today?.id ?? -1)).toBe(at(481));
    const tomorrow = (await occurrencesOf(db)).find((o) => o.scheduledDate === addDays(TODAY, 1));
    expect(c.armed.get(tomorrow?.id ?? -1)).toBe(at(480, addDays(TODAY, 1)));

    c.set(at(480) + 25 * HOUR);
    await reconcile(db, c.env);
    expect((await occurrencesOf(db)).find((o) => o.scheduledDate === TODAY)?.state).toBe(OCCURRENCE.ABANDONED);
    expect(c.cancelled).toContain(today?.id);
  });

  test('the midnight sweep resolves the days before today and drops closed ones older than 30 days', async () => {
    const db = openNodeDb();
    await openSchema(db);
    const c = clock(at(420));
    await createPractice(db, c.env, practice(), [SLOT]);
    const old = addDays(TODAY, -40);
    await upsertOccurrence(db.exec, {
      id: 0,
      practiceId: 1,
      slotId: 1,
      scheduledDate: old,
      scheduledAtEpochMs: at(480, old),
      state: OCCURRENCE.RESOLVED,
      exact: false,
      notifiedAtEpochMs: null,
      resolveDeadlineMs: 0,
    });

    await sweepMidnight(db, addDays(TODAY, 1));

    const left = await occurrencesOf(db);
    expect(left.some((o) => o.scheduledDate === old)).toBe(false);
    expect(left.find((o) => o.scheduledDate === TODAY)?.state).toBe(OCCURRENCE.RESOLVED);
    expect(left.find((o) => o.scheduledDate === addDays(TODAY, 1))?.state).toBe(OCCURRENCE.ARMED);
  });
});
