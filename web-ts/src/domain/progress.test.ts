import { describe, expect, it } from 'vitest';
import { addDays } from './dates';
import { ComeBack, isComeBackDue, progressOn, rollupDay, weekProgressOn, goalWeek } from './progress';
import { DailyGoal, Entry, EntryStatus, LocalDate, ReminderSlot, suggestedDailyGoal } from './model';

const entry = (date: LocalDate, slotId: number | null, status: EntryStatus = 'COMPLETED', value?: number | null): Entry =>
  ({ practiceId: 1, date, slotId, status, value });

const TODAY: LocalDate = '2026-12-21';
const ago = (days: number): LocalDate => addDays(TODAY, -days);

describe('ComeBack', () => {
  const morning = 9 * 60;
  const atLimit: ComeBack = { afterDays: 3, lastDone: ago(4), lastSounded: null, hasPractice: true };

  it('sounds exactly at the limit, not a day before', () => {
    expect(isComeBackDue(atLimit, TODAY, morning)).toBe(true);
    expect(isComeBackDue({ ...atLimit, lastDone: ago(3) }, TODAY, morning)).toBe(false);
  });

  it('sounds only once', () => {
    const sounded = { ...atLimit, lastDone: ago(9), lastSounded: ago(5) };
    expect(isComeBackDue(sounded, TODAY, morning)).toBe(false);
  });

  it('can sound again once something was done since', () => {
    expect(isComeBackDue({ ...atLimit, lastSounded: ago(10) }, TODAY, morning)).toBe(true);
    // Done later on the very day it sounded.
    expect(isComeBackDue({ ...atLimit, lastSounded: ago(4) }, TODAY, morning)).toBe(true);
  });

  it('newer activity brought by the sync silences it', () => {
    expect(isComeBackDue({ ...atLimit, lastDone: ago(1) }, TODAY, morning)).toBe(false);
  });

  it('stays silent when off, without a practice, or before anything was done', () => {
    expect(isComeBackDue({ ...atLimit, afterDays: null }, TODAY, morning)).toBe(false);
    expect(isComeBackDue({ ...atLimit, hasPractice: false }, TODAY, morning)).toBe(false);
    expect(isComeBackDue({ ...atLimit, lastDone: null }, TODAY, morning)).toBe(false);
  });

  it('waits for its time, and not into the night', () => {
    expect(isComeBackDue(atLimit, TODAY, 8 * 60 + 59)).toBe(false);
    expect(isComeBackDue(atLimit, TODAY, 21 * 60)).toBe(false);
    expect(isComeBackDue({ ...atLimit, minute: 1320 }, TODAY, 22 * 60)).toBe(true);
  });
});

describe('DailyGoal', () => {
  const sixADay: DailyGoal = { target: 6, type: 'TIMED' };
  const sittings = (daysAgo: number, count: number): Entry[] =>
    Array.from({ length: count }, (_, i) => entry(ago(daysAgo), i));
  const malas = (daysAgo: number, count: number | null): Entry =>
    entry(ago(daysAgo), null, 'COMPLETED', count);

  it('the suggested goal is the number of reminder times, capped at six', () => {
    expect([0, 1, 5, 6, 8].map(suggestedDailyGoal)).toEqual([1, 1, 5, 6, 6]);
  });

  it('six of eight opportunities meet a goal of six', () => {
    const progress = progressOn(sixADay, TODAY, sittings(0, 6));

    expect(progress.met).toBe(true);
    expect(progress.done).toBe(6);
  });

  it('a no adds nothing and takes nothing away', () => {
    const declined = entry(TODAY, 9, 'MISSED');

    expect(progressOn(sixADay, TODAY, [...sittings(0, 4), declined])).toEqual(
      progressOn(sixADay, TODAY, sittings(0, 4)),
    );
  });

  it('what is only done or not counts by the times, whatever its reminders', () => {
    const goal: DailyGoal = { target: 2, type: 'UNTIMED' };

    expect(progressOn(goal, TODAY, sittings(0, 1)).met).toBe(false);
    expect(progressOn(goal, TODAY, sittings(0, 2)).met).toBe(true);
  });

  it('malas are summed and a mala answer without a number adds nothing', () => {
    const goal: DailyGoal = { target: 10, type: 'COUNT' };
    const progress = progressOn(goal, TODAY, [malas(0, 7), malas(0, 2), malas(0, null), malas(1, 50)]);

    expect(progress.done).toBe(9);
    expect(progress.met).toBe(false);
  });
});

describe('DayRollup', () => {
  const date: LocalDate = '2026-09-01';
  const slots: ReminderSlot[] = [
    { id: 1, practiceId: 1, minuteOfDay: 480, enabled: true },
    { id: 2, practiceId: 1, minuteOfDay: 840, enabled: true },
    { id: 3, practiceId: 1, minuteOfDay: 1200, enabled: true },
  ];
  const everySlot: DailyGoal = { target: slots.length, type: 'TIMED' };
  const at = (slotId: number, status: EntryStatus): Entry => ({ practiceId: 1, date, slotId, status });

  it('a 3-slot day with 2 completed and 1 unknown reports partial completion', () => {
    const entries = [at(1, 'COMPLETED'), at(2, 'COMPLETED'), at(3, 'UNKNOWN')];
    expect(rollupDay(date, everySlot, entries)).toBe('PARTIAL');
  });

  it('a sitting stopped early leaves the day as it was', () => {
    const stopped: Entry = { ...at(-1, 'SKIPPED'), minutes: 3 };
    expect(rollupDay(date, everySlot, [stopped])).toBe('PENDING');
    expect(rollupDay(date, everySlot, [stopped, at(1, 'COMPLETED')])).toBe('PARTIAL');
  });

  it('all slots completed rolls up to ALL_COMPLETED', () => {
    const entries = slots.map((s) => at(s.id, 'COMPLETED'));
    expect(rollupDay(date, everySlot, entries)).toBe('ALL_COMPLETED');
  });

  it('a missed slot alongside a completed one rolls up to PARTIAL', () => {
    const entries = [at(1, 'COMPLETED'), at(2, 'MISSED'), at(3, 'COMPLETED')];
    expect(rollupDay(date, everySlot, entries)).toBe('PARTIAL');
  });

  it('a day answered only with no is still open, not a failure', () => {
    const entries = slots.map((s) => at(s.id, 'MISSED'));
    expect(rollupDay(date, everySlot, entries)).toBe('PENDING');
  });

  it('a no alongside only unknown and skipped slots is still open', () => {
    const entries = [at(1, 'MISSED'), at(2, 'SKIPPED'), at(3, 'UNKNOWN')];
    expect(rollupDay(date, everySlot, entries)).toBe('PENDING');
  });

  it('a met goal completes the day although a reminder time went unanswered', () => {
    const entries = [at(1, 'COMPLETED'), at(3, 'COMPLETED')];
    expect(rollupDay(date, { target: 2, type: 'TIMED' }, entries)).toBe('ALL_COMPLETED');
  });

  it('all slots skipped rolls up to ALL_SKIPPED', () => {
    const entries = slots.map((s) => at(s.id, 'SKIPPED'));
    expect(rollupDay(date, everySlot, entries)).toBe('ALL_SKIPPED');
  });

  it('no entries at all rolls up to PENDING', () => {
    expect(rollupDay(date, everySlot, [])).toBe('PENDING');
  });

  it('a practice without reminder times and without an entry rolls up to PENDING', () => {
    expect(rollupDay(date, { target: 1, type: 'TIMED' }, [])).toBe('PENDING');
  });
});

describe('WeeklyGoal', () => {
  const monday: LocalDate = '2026-12-21';
  const sunday: LocalDate = '2026-12-27';
  const once: DailyGoal = { target: 1, type: 'TIMED' };

  const sitting = (date: LocalDate, slot = 1, status: EntryStatus = 'COMPLETED'): Entry =>
    ({ practiceId: 1, date, slotId: slot, status });

  it('the week runs from Monday to Sunday', () => {
    expect(goalWeek(monday)).toEqual({ from: monday, to: sunday });
    expect(goalWeek(sunday)).toEqual({ from: monday, to: sunday });
  });

  it('days are counted, not sittings, and only those of this week', () => {
    const entries = [
      sitting(addDays(monday, -1)),
      sitting(monday),
      sitting(monday, 2),
      sitting(addDays(monday, 1), 1, 'SKIPPED'),
      sitting(sunday),
      sitting(addDays(sunday, 1)),
    ];

    const progress = weekProgressOn(once, addDays(monday, 2), 3, entries);

    expect(progress).toEqual({ done: 2, target: 3, met: false });
    expect(weekProgressOn(once, monday, 2, entries).met).toBe(true);
  });
});
