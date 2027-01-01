import { describe, expect, it } from 'vitest';
import type { DayStatus, PracticeType } from '../../domain/model';
import type { TodayPracticeRow, TodaySlot } from '../../domain/today';
import type { PracticeRow } from '../../data/rows';
import { startRows, summarizeToday } from './start-today';

const slot = (minuteOfDay: number | null, status: TodaySlot['status'] = 'UNKNOWN'): TodaySlot => ({
  slotId: minuteOfDay === null ? null : minuteOfDay,
  minuteOfDay,
  status,
  occurrenceId: null,
});

const row = (
  slots: TodaySlot[],
  { dayStatus = 'PENDING', type = 'UNTIMED' as PracticeType, target = 1 }: { dayStatus?: DayStatus; type?: PracticeType; target?: number } = {},
): TodayPracticeRow => ({
  practiceId: 1,
  practiceName: 'Practice',
  dayStatus,
  colorArgb: 0,
  slots,
  goal: { target, type },
  done: slots.filter((s) => s.status === 'COMPLETED').length,
  week: null,
});

const NINE_AM = 9 * 60;

describe('summarizeToday', () => {
  it('counts the practices and those whose goal of the day is met', () => {
    const rows = [
      row([slot(8 * 60, 'COMPLETED')], { dayStatus: 'ALL_COMPLETED' }),
      row([slot(10 * 60)]),
      row([slot(11 * 60, 'MISSED')], { dayStatus: 'ALL_SKIPPED' }),
    ];
    expect(summarizeToday(rows, NINE_AM)).toEqual({ total: 3, done: 1, nextMinuteOfDay: 10 * 60 });
  });

  it('counts every practice that is not archived, also one without a reminder time', () => {
    const practice = (id: number, archived = false): PracticeRow =>
      ({ id, name: 'Practice', archived, practiceType: 'UNTIMED', colorArgb: 0, dailyGoal: 1, weeklyGoal: null }) as PracticeRow;
    const snapshot = { today: '2026-01-10', entriesToday: [], unresolvedOccurrences: [], entriesWeek: [] };
    const rows = startRows([practice(1), practice(2, true)], [], snapshot);
    expect(rows.map((r) => r.practiceId)).toEqual([1]);
    expect(summarizeToday(rows, NINE_AM)).toEqual({ total: 1, done: 0, nextMinuteOfDay: null });
  });

  it('gives the next reminder still ahead, and none when it is in the past', () => {
    const past = [row([slot(7 * 60), slot(8 * 60)])];
    expect(summarizeToday(past, NINE_AM).nextMinuteOfDay).toBeNull();
    const ahead = [row([slot(7 * 60), slot(20 * 60)])];
    expect(summarizeToday(ahead, NINE_AM).nextMinuteOfDay).toBe(20 * 60);
  });

  it('takes the earliest reminder ahead over all practices', () => {
    const rows = [row([slot(20 * 60)]), row([slot(12 * 60 + 30)])];
    expect(summarizeToday(rows, NINE_AM).nextMinuteOfDay).toBe(12 * 60 + 30);
  });

  it('has no next reminder for a practice whose goal is met', () => {
    const rows = [row([slot(10 * 60, 'COMPLETED'), slot(20 * 60)], { dayStatus: 'ALL_COMPLETED' })];
    expect(summarizeToday(rows, NINE_AM)).toEqual({ total: 1, done: 1, nextMinuteOfDay: null });
  });

  it('has no reminders: nothing counted and no next time', () => {
    expect(summarizeToday([], NINE_AM)).toEqual({ total: 0, done: 0, nextMinuteOfDay: null });
    expect(summarizeToday([row([])], NINE_AM)).toEqual({ total: 1, done: 0, nextMinuteOfDay: null });
  });
});
