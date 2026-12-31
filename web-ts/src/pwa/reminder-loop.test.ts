import { describe, expect, it } from 'vitest';
import { openNodeDb } from '../data/node-db';
import { createPractice, type NewPractice } from '../data/practices';
import { type Alarms, type Env } from '../data/planner';
import { allOccurrences } from '../data/queries';
import { openSchema } from '../data/schema';
import { addDays } from '../domain/dates';
import { resolveOccurrenceInstant } from '../domain/reminders';
import { createSittingWait, type Fired } from './fire-due';
import { loopTick, planDue, PLAN_PERIOD_MS, type PlanMark } from './reminder-loop';

const MINUTE = 60_000;
const DAY = 24 * 60 * MINUTE;
const FIRST_DAY = '2026-12-01';
const REMINDER_MINUTE = 8 * 60;
const START = resolveOccurrenceInstant(FIRST_DAY, 0);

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

describe('the loop of the reminders over ten days', () => {
  it('rings the daily reminder on each of ten days, with the plan made again as the days go on', async () => {
    const db = openNodeDb();
    await openSchema(db);
    // The clock is set by the test; the planner reads it through env.now.
    let now = START;
    const alarms: Alarms = { schedule: async () => true, cancel: async () => {} };
    const env: Env = { alarms, now: () => now };
    await createPractice(db, env, practice(), [{ id: 0, minuteOfDay: REMINDER_MINUTE, enabled: true }]);

    const sitting = createSittingWait(() => false);
    let mark: PlanMark | null = null;
    const posted: Fired[] = [];
    // Every ten minutes, as the page's loop looks at the clock; the day changes on the way.
    for (now = START; now < START + 10 * DAY; now += 10 * MINUTE) {
      const round = await loopTick(db, env, sitting, false, mark, now);
      mark = round.plan;
      posted.push(...round.fired.filter((f) => f.posted));
    }

    for (let day = 0; day < 10; day++) {
      const date = addDays(FIRST_DAY, day);
      const onDay = posted.filter((f) => f.occurrence.scheduledDate === date);
      expect(onDay.map((f) => f.occurrence.scheduledAtEpochMs), `day ${date}`).toEqual([
        resolveOccurrenceInstant(date, REMINDER_MINUTE),
      ]);
    }
    // The reminders of the days after the fourth are planned too: only the plan made again brings them.
    const planned = await allOccurrences(db.exec);
    expect(planned.some((o) => o.scheduledDate === addDays(FIRST_DAY, 9))).toBe(true);
  });
});

describe('when the plan is due', () => {
  const at = resolveOccurrenceInstant(FIRST_DAY, 600);

  it('is due when it was never made, an hour has passed, or the day has changed', () => {
    expect(planDue(null, at, FIRST_DAY)).toBe(true);
    expect(planDue({ at, day: FIRST_DAY }, at + PLAN_PERIOD_MS + 1, FIRST_DAY)).toBe(true);
    expect(planDue({ at, day: FIRST_DAY }, at + MINUTE, addDays(FIRST_DAY, 1))).toBe(true);
  });

  it('is not due within the hour on the same day, nor when the clock was set back', () => {
    expect(planDue({ at, day: FIRST_DAY }, at + PLAN_PERIOD_MS, FIRST_DAY)).toBe(false);
    expect(planDue({ at, day: FIRST_DAY }, at - MINUTE, FIRST_DAY)).toBe(true);
  });
});
