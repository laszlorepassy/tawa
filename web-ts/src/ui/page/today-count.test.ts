import { describe, expect, it } from 'vitest';
import type { PracticeDay } from '../../domain/stats';
import { timesOnDay, todayCount } from './today-count';

describe('the times of a day, as the editing starts from them', () => {
  const sitting = (interrupted: boolean) => ({ interrupted });
  const days = [
    { date: '2026-01-02', practices: [{ practiceId: 1, sittings: [sitting(false), sitting(false), sitting(true)] }] },
  ] as unknown as PracticeDay[];

  it('counts what was completed of the practice on that day', () => {
    expect(timesOnDay(days, 1, '2026-01-02')).toBe(2);
  });

  it('is zero on another day and for another practice', () => {
    expect(timesOnDay(days, 1, '2026-01-01')).toBe(0);
    expect(timesOnDay(days, 2, '2026-01-02')).toBe(0);
  });
});

describe('the line of today', () => {
  it('says how many times once it is done, also the first time', () => {
    expect(todayCount(1, 1)).toEqual({ kind: 'times', done: 1 });
    expect(todayCount(3, 1)).toEqual({ kind: 'times', done: 3 });
  });

  it('says not yet done before the first time', () => {
    expect(todayCount(0, 1)).toEqual({ kind: 'none' });
  });

  it('keeps the count beside a goal of several times', () => {
    expect(todayCount(0, 2)).toEqual({ kind: 'of', done: 0, target: 2 });
    expect(todayCount(3, 2)).toEqual({ kind: 'of', done: 3, target: 2 });
  });
});
