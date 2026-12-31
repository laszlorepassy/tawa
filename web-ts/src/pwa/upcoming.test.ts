import { describe, expect, it } from 'vitest';
import type { EntryRow, PracticeRow, SlotRow } from '../data/rows';
import { resolveOccurrenceInstant } from '../domain/reminders';
import { upcomingReminders, type UpcomingData } from './upcoming';

const TODAY = '2026-12-01';
const at = (date: string, minute: number): number => resolveOccurrenceInstant(date, minute);
const MORNING = 8 * 60;
const NOON = 12 * 60;

const practice = (overrides: Partial<PracticeRow> = {}): PracticeRow => ({
  id: 1,
  name: 'Shiné',
  colorArgb: 7,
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

const slot = (overrides: Partial<SlotRow> = {}): SlotRow => ({
  id: 1,
  practiceId: 1,
  minuteOfDay: MORNING,
  enabled: true,
  ...overrides,
});

const entry = (overrides: Partial<EntryRow> = {}): EntryRow => ({
  practiceId: 1,
  date: TODAY,
  slotId: 1,
  status: 'COMPLETED',
  value: null,
  answeredAt: '2026-12-01T07:00:00Z',
  source: 'TEST',
  minutes: null,
  minuteOfDay: null,
  note: null,
  ...overrides,
});

const data = (overrides: Partial<UpcomingData> = {}): UpcomingData => ({
  practices: [practice()],
  slots: [slot()],
  entries: [],
  ...overrides,
});

/** Midnight today, as the plan is made in the morning of the first day: everything of today is still to come. */
const MIDNIGHT = at(TODAY, 0);

describe('the reminders still to ring (the closed app\'s push plan)', () => {
  it('lists the reminder times of the next days, the earliest first, and no further than the days asked', () => {
    const list = upcomingReminders(data(), MIDNIGHT, 14, false);
    expect(list).toHaveLength(14);
    expect(list[0]).toEqual({ at: at(TODAY, MORNING), name: 'Shiné' });
    expect(list[13]?.at).toBe(at('2026-12-14', MORNING));
    expect(list.map((r) => r.at)).toEqual([...list.map((r) => r.at)].sort((a, b) => a - b));
  });

  it('reaches fourteen days, though the planner arms only the next few', () => {
    const list = upcomingReminders(data(), MIDNIGHT, 14, false);
    expect(list.some((r) => r.at === at('2026-12-10', MORNING))).toBe(true);
  });

  it('leaves out a reminder answered for its time, and those whose day\'s goal is met', () => {
    const answered = upcomingReminders(
      data({ entries: [entry({ date: TODAY, slotId: 1 })] }),
      MIDNIGHT,
      2,
      false,
    );
    expect(answered.map((r) => r.at)).toEqual([at('2026-12-02', MORNING)]);

    // A goal of two sittings, one of them done on the 2nd and that answering another time: the day is not met.
    const notMet = upcomingReminders(
      data({ practices: [practice({ dailyGoal: 2 })], slots: [slot(), slot({ id: 2, minuteOfDay: NOON })], entries: [entry({ date: '2026-12-02', slotId: 2 })] }),
      MIDNIGHT,
      2,
      false,
    );
    expect(notMet.map((r) => r.at)).toContain(at('2026-12-02', MORNING));

    // The goal of one sitting met on the 2nd by a sitting at another time: the day's reminders are silent.
    const met = upcomingReminders(
      data({ entries: [entry({ date: '2026-12-02', slotId: 99 })] }),
      MIDNIGHT,
      3,
      false,
    );
    expect(met.map((r) => r.at)).toEqual([at(TODAY, MORNING), at('2026-12-03', MORNING)]);
  });

  it('leaves out archived practices and disabled reminder times', () => {
    const list = upcomingReminders(
      data({
        practices: [practice(), practice({ id: 2, name: 'Old', archived: true })],
        slots: [slot(), slot({ id: 2, practiceId: 2 }), slot({ id: 3, minuteOfDay: NOON, enabled: false })],
      }),
      MIDNIGHT,
      1,
      false,
    );
    expect(list).toEqual([{ at: at(TODAY, MORNING), name: 'Shiné' }]);
  });

  it('is only the times still to come', () => {
    const list = upcomingReminders(data(), at(TODAY, 9 * 60), 1, false);
    expect(list).toEqual([]);
  });

  it('is empty while the reminders are paused', () => {
    expect(upcomingReminders(data(), MIDNIGHT, 14, true)).toEqual([]);
  });
});
