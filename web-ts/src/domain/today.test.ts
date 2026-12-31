import { describe, expect, test } from 'vitest';
import type { OccurrenceRow } from '../data/queries';
import type { EntryRow, PracticeRow, SlotRow } from '../data/rows';
import { resolveOccurrenceInstant } from './reminders';
import { addDays, localClock } from './dates';
import type { DayStatus, EntryStatus, PracticeType } from './model';
import {
  buildTodayPracticeRow,
  canBeginSitting,
  isGoalMet,
  isSettled,
  isSettledToday,
  minuteReached,
  orderTodayRows,
  reminderProgress,
  reminderSegmentsOf,
  type TodayPracticeRow,
  type TodaySlot,
} from './today';

const TODAY = '2026-09-06';
const NOW = resolveOccurrenceInstant(TODAY, 14 * 60 + 42);
const at = (minute: number, date = TODAY) => resolveOccurrenceInstant(date, minute);

const slot = (minuteOfDay: number | null, status: EntryStatus = 'UNKNOWN', slotId: number | null = 1): TodaySlot => ({
  slotId,
  minuteOfDay,
  status,
  occurrenceId: null,
});

const row = (id: number, slots: TodaySlot[], goal: TodayPracticeRow['goal'] = { target: 1, type: 'TIMED' }): TodayPracticeRow => ({
  practiceId: id,
  practiceName: `Practice${id}`,
  dayStatus: 'PENDING' as DayStatus,
  colorArgb: 0,
  slots,
  goal,
  done: 0,
  week: null,
});

/** As `row`, but the day's status and the done count come from the answers, as `buildTodayPracticeRow` gives them. */
const progressRow = (id: number, slots: TodaySlot[], goal: TodayPracticeRow['goal'] = { target: 1, type: 'TIMED' }): TodayPracticeRow => {
  const done = slots.filter((s) => s.status === 'COMPLETED').length;
  return { ...row(id, slots, goal), done, dayStatus: done >= goal.target ? 'ALL_COMPLETED' : 'PENDING' };
};

const order = (...rows: TodayPracticeRow[]) => orderTodayRows(rows, TODAY, NOW).map((r) => r.practiceId);

describe('the order of Today', () => {
  const eight = 8 * 60;
  const nine = 9 * 60;
  const evening = 21 * 60;

  test('what waits comes first, then what is later today, and last what is answered', () => {
    const done = row(1, [slot(eight, 'COMPLETED')]);
    const missed = row(2, [slot(nine, 'MISSED')]);
    const later = row(3, [slot(evening)]);
    const overdue = row(4, [slot(eight)]);

    expect(order(done, missed, later, overdue)).toEqual([4, 3, 1, 2]);
  });

  test('more wanted than there are times keeps a practice among the waiting ones', () => {
    const more = row(1, [slot(eight, 'COMPLETED')], { target: 2, type: 'UNTIMED' });

    expect(order(row(2, [slot(evening)]), more)).toEqual([1, 2]);
  });

  test('what waits without a time is above what has one', () => {
    expect(order(row(1, [slot(eight)]), row(2, [slot(null)]))).toEqual([2, 1]);
  });

  test('what is later is ordered by its nearest time', () => {
    expect(order(row(1, [slot(23 * 60)]), row(2, [slot(evening)]))).toEqual([2, 1]);
  });

  test('a practice with several times waits if any of them has passed without an answer', () => {
    const later = row(1, [slot(20 * 60)]);
    const waiting = row(2, [slot(eight, 'UNKNOWN', 1), slot(evening, 'UNKNOWN', 2)]);
    const answered = row(3, [slot(eight, 'COMPLETED', 1), slot(evening, 'UNKNOWN', 2)]);

    expect(order(answered, later, waiting)).toEqual([2, 1, 3]);
  });

  test('nothing stays nothing', () => {
    expect(order()).toEqual([]);
  });
});

describe('the progress of a practice', () => {
  test('a practice is settled once its goal is met or every slot is answered', () => {
    const rows = [
      progressRow(1, [slot(480, 'COMPLETED')]),
      progressRow(2, [slot(480, 'COMPLETED'), slot(720)], { target: 2, type: 'TIMED' }),
      progressRow(3, [slot(480, 'MISSED'), slot(720, 'SKIPPED')]),
      progressRow(4, [slot(480, 'COMPLETED'), slot(720)]),
      progressRow(5, [slot(1140)]),
    ];

    expect(rows.filter(isSettled).map((r) => r.practiceId)).toEqual([1, 3, 4]);
  });

  test('a met week settles a practice, though today itself is still open', () => {
    const open = row(1, [slot(480)]);
    const met: TodayPracticeRow = { ...open, week: { done: 3, target: 3, met: true } };

    expect([isGoalMet(met), isSettled(met), isSettledToday(met)]).toEqual([true, true, false]);
    expect(isSettled({ ...open, week: { done: 2, target: 3, met: false } })).toBe(false);
  });

  test('the line counts what was done against the goal and names the earliest unanswered time', () => {
    const progress = reminderProgress(
      progressRow(1, [slot(480, 'COMPLETED'), slot(600, 'MISSED'), slot(1140), slot(780)], { target: 3, type: 'TIMED' }),
      480,
    );

    expect(progress).toEqual({ done: 1, target: 3, nextMinuteOfDay: 780 });
  });

  test('an unanswered time that has passed is not next', () => {
    // 06:00 and 13:20 are answered, 07:25, 09:45 and 16:00 are not.
    const r = progressRow(1, [slot(360, 'COMPLETED'), slot(445), slot(585), slot(800, 'COMPLETED'), slot(960)], { target: 5, type: 'TIMED' });
    const nextAt = (hour: number, minute: number) => reminderProgress(r, hour * 60 + minute).nextMinuteOfDay;

    expect(nextAt(12, 19)).toBe(960);
    expect(nextAt(7, 24)).toBe(445);
    // Still next in its own minute.
    expect(nextAt(7, 25)).toBe(445);
    expect(nextAt(7, 26)).toBe(585);
    expect(nextAt(16, 0)).toBe(960);
    expect(nextAt(16, 1)).toBeNull();
  });

  test('no next time once every slot is answered, or once the goal is met', () => {
    const answered = reminderProgress(progressRow(1, [slot(480, 'COMPLETED'), slot(1140, 'MISSED')], { target: 2, type: 'TIMED' }), 0);
    expect(answered).toEqual({ done: 1, target: 2, nextMinuteOfDay: null });

    const met = progressRow(1, [slot(480, 'COMPLETED'), slot(1140)]);
    expect(reminderProgress(met, 0).nextMinuteOfDay).toBeNull();
  });

  test('all of a past day is over and nothing of a later one', () => {
    const now = Date.parse('2026-12-24T11:19:40Z');
    const local = localClock(now);
    expect(minuteReached(local.date, now)).toBe(local.minuteOfDay);
    expect(minuteReached(addDays(local.date, -1), now)).toBe(24 * 60);
    expect(minuteReached(addDays(local.date, 1), now)).toBe(0);
  });

  test('the segments of the reminders are lit once they are done', () => {
    expect(reminderSegmentsOf([slot(480, 'COMPLETED'), slot(600, 'MISSED'), slot(720)])).toEqual([true, false, false]);
  });

  test('only a timed practice can be begun, of today, while its time is open', () => {
    expect(canBeginSitting(slot(480), 'TIMED', false)).toBe(true);
    expect(canBeginSitting(slot(480), 'TIMED', true)).toBe(false);
    expect(canBeginSitting(slot(480, 'COMPLETED'), 'TIMED', false)).toBe(false);
    expect(canBeginSitting(slot(480), 'UNTIMED' as PracticeType, false)).toBe(false);
  });
});

describe('the rows of Today', () => {
  const practice = (overrides: Partial<PracticeRow> = {}): PracticeRow => ({
    id: 1,
    name: 'Shiné',
    colorArgb: 9,
    notes: null,
    archived: false,
    archivedAt: null,
    createdAt: '2026-01-01T00:00:00Z',
    timerMinutes: 5,
    practiceType: 'TIMED',
    dailyGoal: 1,
    malaOffset: 0,
    mantraOrder: null,
    looseMantras: 0,
    mantraGoal: null,
    weeklyGoal: null,
    ...overrides,
  });
  const twoSlots: SlotRow[] = [
    { id: 10, practiceId: 1, minuteOfDay: 480, enabled: true },
    { id: 11, practiceId: 1, minuteOfDay: 1140, enabled: true },
  ];
  const entry = (slotId: number, status: EntryStatus, practiceId = 1): EntryRow => ({
    practiceId, date: TODAY, slotId, status, value: null, answeredAt: `${TODAY}T08:00:00Z`, source: 'IN_APP',
    minutes: null, minuteOfDay: null, note: null,
  });
  const occurrence = (id: number, slotId: number, scheduledDate = TODAY): OccurrenceRow => ({
    id, practiceId: 1, slotId, scheduledDate, scheduledAtEpochMs: 0, state: 'ARMED', exact: false,
    notifiedAtEpochMs: null, resolveDeadlineMs: 0,
  });

  test('a day with one of two times answered is partial, and each time keeps its own status', () => {
    const built = buildTodayPracticeRow(practice({ dailyGoal: 2 }), twoSlots, {
      entriesToday: [entry(10, 'COMPLETED')],
      unresolvedOccurrences: [occurrence(5, 11)],
      today: TODAY,
    });

    expect(built.dayStatus).toBe('PARTIAL');
    expect(built.slots.map((s) => s.status)).toEqual(['COMPLETED', 'UNKNOWN']);
    expect(built.slots.map((s) => s.occurrenceId)).toEqual([null, 5]);
    expect(built.done).toBe(1);
    expect(built.colorArgb).toBe(9);
  });

  test('without a timer a practice can be done more times than it has reminder times', () => {
    const wanted = practice({ practiceType: 'UNTIMED', dailyGoal: 2 });
    const once = { entriesToday: [entry(0, 'COMPLETED')], unresolvedOccurrences: [], today: TODAY };

    const built = buildTodayPracticeRow(wanted, [], once);

    expect(built.done).toBe(1);
    expect(isSettled(built)).toBe(false);
    expect(isSettled(buildTodayPracticeRow({ ...wanted, dailyGoal: 1 }, [], once))).toBe(true);
  });

  test('a slot never adopts another day\'s occurrence', () => {
    const built = buildTodayPracticeRow(practice(), twoSlots, {
      entriesToday: [],
      unresolvedOccurrences: [occurrence(5, 10, addDays(TODAY, 1)), occurrence(6, 11, addDays(TODAY, 2))],
      today: TODAY,
    });

    expect(built.slots.map((s) => s.occurrenceId)).toEqual([null, null]);
  });

  test('a weekly goal counts the days of its week that met it', () => {
    const built = buildTodayPracticeRow(practice({ weeklyGoal: 3, dailyGoal: 1 }), twoSlots, {
      entriesToday: [entry(10, 'COMPLETED')],
      unresolvedOccurrences: [],
      today: TODAY,
      entriesWeek: [entry(10, 'COMPLETED')],
    });

    expect(built.goal).toEqual({ target: 1, type: 'TIMED' });
    expect(built.week).toEqual({ done: 1, target: 3, met: false });
  });

  test('a practice without reminder times has one untimed slot', () => {
    const built = buildTodayPracticeRow(practice(), [], { entriesToday: [], unresolvedOccurrences: [], today: TODAY });

    expect(built.slots).toEqual([{ slotId: null, minuteOfDay: null, status: 'UNKNOWN', occurrenceId: null, value: null, minutes: null, note: null }]);
  });
});
