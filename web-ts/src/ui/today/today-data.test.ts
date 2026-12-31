import { describe, expect, it } from 'vitest';
import type { PracticeType } from '../../domain/model';
import type { TodayPracticeRow, TodaySlot } from '../../domain/today';
import { quickActionOf, sortedSlots } from './today-data';

const slot = (status: TodaySlot['status'], minuteOfDay: number | null = null, slotId: number | null = 1): TodaySlot => ({
  slotId,
  minuteOfDay,
  status,
  occurrenceId: null,
});

const row = (type: PracticeType, target: number, slots: TodaySlot[], dayStatus: TodayPracticeRow['dayStatus'] = 'PENDING'): TodayPracticeRow => ({
  practiceId: 1,
  practiceName: 'Practice',
  dayStatus,
  colorArgb: 0,
  slots,
  goal: { target, type },
  done: slots.filter((s) => s.status === 'COMPLETED').length,
  week: null,
});

describe('quickActionOf', () => {
  it('begins a timed sitting of an open time today', () => {
    expect(quickActionOf(row('TIMED', 1, [slot('UNKNOWN', 600)]), false)).toBe('begin');
  });

  it('counts malas for an open time of a counted practice', () => {
    expect(quickActionOf(row('COUNT', 108, [slot('UNKNOWN', 600)]), false)).toBe('malas');
  });

  it('says an untimed open time is done', () => {
    expect(quickActionOf(row('UNTIMED', 1, [slot('UNKNOWN', 600)]), false)).toBe('done');
  });

  it('offers one more time to an untimed practice that asks more than it has times', () => {
    expect(quickActionOf(row('UNTIMED', 3, [slot('COMPLETED', 600)], 'PARTIAL'), false)).toBe('extra');
  });

  it('offers nothing once the day is settled', () => {
    expect(quickActionOf(row('UNTIMED', 1, [slot('COMPLETED', 600)], 'ALL_COMPLETED'), false)).toBeNull();
  });

  it('offers nothing on a past day', () => {
    expect(quickActionOf(row('TIMED', 1, [slot('UNKNOWN', 600)]), true)).toBeNull();
  });
});

describe('sortedSlots', () => {
  it('lists the times in order, those without one first', () => {
    const sorted = sortedSlots([slot('UNKNOWN', 900, 2), slot('UNKNOWN', null, 3), slot('UNKNOWN', 480, 1)]);
    expect(sorted.map((s) => s.slotId)).toEqual([3, 1, 2]);
  });
});
