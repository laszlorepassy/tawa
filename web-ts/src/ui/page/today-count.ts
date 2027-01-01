// What the practice page says of today of a practice that is done or not: how many times, also when once is the goal.

import type { LocalDate } from '../../domain/model';
import { completedOf, type PracticeDay } from '../../domain/stats';

/** How many times a practice was done on [date], from the days with something done. */
export const timesOnDay = (days: PracticeDay[], practiceId: number, date: LocalDate): number => {
  const of = days.find((day) => day.date === date)?.practices.find((p) => p.practiceId === practiceId);
  return of ? completedOf(of) : 0;
};

export type TodayCount = { kind: 'none' } | { kind: 'times'; done: number } | { kind: 'of'; done: number; target: number };

export const todayCount = (done: number, target: number): TodayCount => {
  if (target > 1) return { kind: 'of', done, target };
  return done > 0 ? { kind: 'times', done } : { kind: 'none' };
};
