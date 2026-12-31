import { describe, expect, it } from 'vitest';
import { amountOf, chartBars, measuresOf } from './chart';
import type { PracticeDay, PracticeOfDay } from './stats';

const practice = (over: Partial<PracticeOfDay> = {}): PracticeOfDay => ({
  practiceId: 1,
  name: 'Sitting',
  colorArgb: 0xff000000,
  type: 'TIMED',
  sittings: [{ minuteOfDay: 420, extra: false, minutes: 10, interrupted: false, note: null, slotId: 1 }],
  malas: 0,
  ...over,
});

describe('chartBars', () => {
  const days: PracticeDay[] = [
    { date: '2026-12-31', practices: [practice()] },
    { date: '2026-12-29', practices: [practice({ sittings: [{ minuteOfDay: null, extra: true, minutes: 5, interrupted: false, note: null, slotId: -1 }, { minuteOfDay: null, extra: true, minutes: null, interrupted: true, note: null, slotId: -2 }] })] },
  ];

  it('gives one bar per day, the empty ones too, oldest first', () => {
    const bars = chartBars(days, 'DAY', '2026-12-31', 1, 3);
    expect(bars.map((b) => b.first)).toEqual(['2026-12-29', '2026-12-30', '2026-12-31']);
    expect(bars.map((b) => b.minutes)).toEqual([5, 0, 10]);
    expect(bars.map((b) => b.times)).toEqual([1, 0, 1]);
  });

  it('groups by week from the chosen first day', () => {
    // 2026-12-31 is a Thursday; the week starts on Monday (1), so its week begins on 2026-12-28.
    const bars = chartBars(days, 'WEEK', '2026-12-31', 1, 2);
    expect(bars.map((b) => b.first)).toEqual(['2026-12-21', '2026-12-28']);
    expect(bars[1]?.minutes).toBe(15);
  });

  it('groups by month, going back across the year', () => {
    const bars = chartBars(days, 'MONTH', '2027-01-05', 1, 2);
    expect(bars.map((b) => b.first)).toEqual(['2026-12-01', '2027-01-01']);
    expect(bars[0]?.times).toBe(2);
    expect(bars[1]?.times).toBe(0);
  });
});

describe('measuresOf and amountOf', () => {
  it('counts malas for a counted practice and times for an untimed one', () => {
    expect(measuresOf('COUNT', [])).toEqual(['MALAS']);
    expect(measuresOf('UNTIMED', [])).toEqual(['TIMES']);
  });

  it('offers minutes for a timed practice only where the minutes were measured', () => {
    expect(measuresOf('TIMED', [{ date: '2026-01-01', practices: [practice()] }])).toEqual(['TIMES', 'MINUTES']);
    const unmeasured = practice({ sittings: [{ minuteOfDay: 420, extra: false, minutes: null, interrupted: false, note: null, slotId: 1 }] });
    expect(measuresOf('TIMED', [{ date: '2026-01-01', practices: [unmeasured] }])).toEqual(['TIMES']);
  });

  it('reads the amount of the measure asked for', () => {
    const bar = { first: '2026-01-01', minutes: 30, malas: 4, times: 2 };
    expect([amountOf(bar, 'MINUTES'), amountOf(bar, 'MALAS'), amountOf(bar, 'TIMES')]).toEqual([30, 4, 2]);
  });
});
