import { describe, expect, it } from 'vitest';
import { openNodeDb } from '../data/node-db';
import { createPractice, type NewPractice } from '../data/practices';
import { OCCURRENCE, type Alarms, type Env } from '../data/planner';
import { allOccurrences, insertEntry, type OccurrenceRow } from '../data/queries';
import { NO_SLOT } from '../data/rows';
import { openSchema } from '../data/schema';
import type { Db } from '../data/db';
import { resolveOccurrenceInstant } from '../domain/reminders';
import { createSittingWait, fireDue, MAX_DELAY_MS, type SittingWait } from './fire-due';

const MINUTE = 60_000;
const DATE = '2026-12-01';
const at = (minute: number): number => resolveOccurrenceInstant(DATE, minute);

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

const noAlarms: Alarms = { schedule: async () => true, cancel: async () => {} };

/** A database with one practice, planned at [planned] for reminder times [minutes] of today. */
const setup = async (minutes: number[], planned: number, overrides: Partial<NewPractice> = {}) => {
  const db: Db = openNodeDb();
  await openSchema(db);
  let now = planned;
  const env: Env = { alarms: noAlarms, now: () => now };
  const practiceId = await createPractice(
    db,
    env,
    practice(overrides),
    minutes.map((minuteOfDay) => ({ id: 0, minuteOfDay, enabled: true })),
  );
  return { db, practiceId, setNow: (next: number) => (now = next) };
};

const occurrenceAt = async (db: Db, instant: number): Promise<OccurrenceRow> => {
  const found = (await allOccurrences(db.exec)).find((o) => o.scheduledAtEpochMs === instant);
  if (!found) throw new Error(`No occurrence at ${instant}`);
  return found;
};

/** A sitting that the test starts and ends. */
const sittingNow = (initial = false) => {
  let running = initial;
  const wait: SittingWait = createSittingWait(() => running);
  return { wait, start: () => (running = true), end: () => (running = false) };
};

describe('firing the due reminders', () => {
  it('posts a reminder that comes due on time, and marks it FIRED with its notice time', async () => {
    const { db } = await setup([8 * 60], at(7 * 60));
    const fired = await fireDue(db, at(8 * 60), false, sittingNow().wait);
    expect(fired.map((f) => [f.posted, f.name])).toEqual([[true, 'Shiné']]);
    const row = await occurrenceAt(db, at(8 * 60));
    expect(row.state).toBe(OCCURRENCE.FIRED);
    expect(row.notifiedAtEpochMs).toBe(at(8 * 60));
  });

  it('waits while a sitting runs: it is not marked FIRED, and rings after the sitting ends', async () => {
    const { db } = await setup([8 * 60], at(7 * 60));
    const sitting = sittingNow(true);
    // Due during the sitting: held back, still ARMED.
    expect(await fireDue(db, at(8 * 60), false, sitting.wait)).toEqual([]);
    expect((await occurrenceAt(db, at(8 * 60))).state).toBe(OCCURRENCE.ARMED);
    expect(sitting.wait.held((await occurrenceAt(db, at(8 * 60))).id)).toBe(true);

    // The sitting ends 40 minutes later: the held reminder rings, though it is late.
    sitting.end();
    const fired = await fireDue(db, at(8 * 60) + 40 * MINUTE, false, sitting.wait);
    expect(fired.map((f) => f.posted)).toEqual([true]);
    expect((await occurrenceAt(db, at(8 * 60))).state).toBe(OCCURRENCE.FIRED);
  });

  it('posts nothing when the day\'s goal is already met, and closes the reminder', async () => {
    const { db, practiceId } = await setup([8 * 60, 9 * 60], at(7 * 60));
    await insertEntry(db.exec, {
      practiceId,
      date: DATE,
      slotId: NO_SLOT,
      status: 'COMPLETED',
      value: null,
      answeredAt: '2026-12-01T07:00:00Z',
      source: 'TEST',
      minutes: null,
      minuteOfDay: null,
      note: null,
    });
    const fired = await fireDue(db, at(8 * 60), false, sittingNow().wait);
    expect(fired).toEqual([]);
    expect((await occurrenceAt(db, at(8 * 60))).state).toBe(OCCURRENCE.SUPPRESSED);
  });

  it('posts only the latest of several overdue reminders; the others stay on Today', async () => {
    const { db } = await setup([8 * 60, 9 * 60, 10 * 60], at(7 * 60));
    // 10:30: the 10:00 one is half an hour late; the 08:00 and 09:00 ones are missed.
    const fired = await fireDue(db, at(10 * 60) + 30 * MINUTE, false, sittingNow().wait);
    const posted = fired.filter((f) => f.posted).map((f) => f.occurrence.scheduledAtEpochMs);
    expect(posted).toEqual([at(10 * 60)]);
    const silent = fired.filter((f) => !f.posted);
    expect(silent.map((f) => f.occurrence.state)).toEqual([OCCURRENCE.FIRED, OCCURRENCE.FIRED]);
    expect(silent.every((f) => f.occurrence.notifiedAtEpochMs === null)).toBe(true);
  });

  it('does not post a reminder more than an hour late, though it is marked FIRED', async () => {
    const { db } = await setup([8 * 60], at(7 * 60));
    const fired = await fireDue(db, at(8 * 60) + MAX_DELAY_MS + MINUTE, false, sittingNow().wait);
    expect(fired.map((f) => f.posted)).toEqual([false]);
    const row = await occurrenceAt(db, at(8 * 60));
    expect(row.state).toBe(OCCURRENCE.FIRED);
    expect(row.notifiedAtEpochMs).toBeNull();
  });

  it('fires silently while the reminders are paused', async () => {
    const { db } = await setup([8 * 60], at(7 * 60));
    const fired = await fireDue(db, at(8 * 60), true, sittingNow().wait);
    expect(fired.map((f) => f.posted)).toEqual([false]);
    expect((await occurrenceAt(db, at(8 * 60))).state).toBe(OCCURRENCE.FIRED);
  });

  it('closes a reminder already answered for its time', async () => {
    const { db, practiceId } = await setup([8 * 60], at(7 * 60));
    await insertEntry(db.exec, {
      practiceId, date: DATE, slotId: (await occurrenceAt(db, at(8 * 60))).slotId, status: 'COMPLETED', value: null,
      answeredAt: '2026-12-01T07:30:00Z', source: 'TEST', minutes: null, minuteOfDay: null, note: null,
    });
    expect(await fireDue(db, at(8 * 60), false, sittingNow().wait)).toEqual([]);
    expect((await occurrenceAt(db, at(8 * 60))).state).toBe(OCCURRENCE.SUPPRESSED);
  });
});
