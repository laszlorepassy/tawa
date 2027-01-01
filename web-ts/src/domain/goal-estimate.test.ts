import { describe, expect, it } from 'vitest';
import { estimateGoalDate } from './goal-estimate';

const TODAY = '2027-01-01';

describe('estimateGoalDate', () => {
  it('has no estimate without a goal', () => {
    expect(estimateGoalDate({ goal: null, done: 0, days: [{ date: '2026-12-30', malas: 10 }], today: TODAY })).toBeNull();
  });

  it('has no estimate when the goal is met or passed', () => {
    const days = [{ date: '2026-12-30', malas: 10 }];
    expect(estimateGoalDate({ goal: 1000, done: 1000, days, today: TODAY })).toBeNull();
    expect(estimateGoalDate({ goal: 1000, done: 1200, days, today: TODAY })).toBeNull();
  });

  it('has no estimate when nothing was counted in the last 30 days', () => {
    expect(estimateGoalDate({ goal: 100000, done: 0, days: [], today: TODAY })).toBeNull();
    expect(estimateGoalDate({ goal: 100000, done: 0, days: [{ date: '2026-11-01', malas: 50 }], today: TODAY })).toBeNull();
  });

  it('divides by 30 days when the first record is older than the window', () => {
    // 30 malas in the window, 3 240 mantras over 30 days: 108 a day. 10 800 left: 100 days.
    const days = [{ date: '2026-12-03', malas: 30 }];
    expect(estimateGoalDate({ goal: 10800, done: 0, days, today: TODAY })).toBe('2027-04-11');
  });

  it('divides by the days since the first record when it is within the window, counting both ends', () => {
    // First record 2026-12-30: 3 days counting today. 10 malas = 1 080 mantras in 3 days: 360 a day. 3 600 left: 10 days.
    const days = [{ date: '2026-12-30', malas: 10 }];
    expect(estimateGoalDate({ goal: 3600, done: 0, days, today: TODAY })).toBe('2027-01-11');
  });

  it('counts only the malas of the last 30 days, but the first record is the oldest of all', () => {
    // Old malas do not count toward the pace; the first record 2026-11-01 is older than the window, so 30 days divide.
    const days = [
      { date: '2026-11-01', malas: 1000 },
      { date: '2026-12-30', malas: 10 },
    ];
    expect(estimateGoalDate({ goal: 3600, done: 0, days, today: TODAY })).toBe('2027-04-11');
  });

  it('ignores the days after today', () => {
    const days = [
      { date: '2026-12-30', malas: 10 },
      { date: '2027-01-05', malas: 1000 },
    ];
    expect(estimateGoalDate({ goal: 3600, done: 0, days, today: TODAY })).toBe('2027-01-11');
  });

  it('counts what is left in whole days, rounding up', () => {
    // 108 a day; 1 mantra left is still a day.
    const days = [{ date: '2026-12-03', malas: 30 }];
    expect(estimateGoalDate({ goal: 3241, done: 3240, days, today: TODAY })).toBe('2027-01-02');
  });

  it('has no estimate further than 50 years away', () => {
    // 1 mala in 30 days: 3.6 mantras a day; 100 000 mantras take about 76 years.
    const days = [{ date: '2026-12-03', malas: 1 }];
    expect(estimateGoalDate({ goal: 100000, done: 0, days, today: TODAY })).toBeNull();
  });

  it('still estimates within 50 years', () => {
    // 10 malas in 30 days: 36 mantras a day; 100 000 mantras take about 2 778 days, under 50 years.
    const days = [{ date: '2026-12-03', malas: 10 }];
    const estimate = estimateGoalDate({ goal: 100000, done: 0, days, today: TODAY });
    expect(estimate).toBe('2034-08-10');
  });
});
