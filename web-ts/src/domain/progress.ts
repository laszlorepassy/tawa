import { addDays, daysBetween, startOfWeek } from './dates';
import { DailyGoal, DayStatus, Entry, LocalDate, interrupted } from './model';

/** How one day stands against its goal: [done] sittings, malas or times (not capped) of [target]. */
export interface DayProgress {
  done: number;
  target: number;
  met: boolean;
}

/** The sittings, malas or times recorded in [entries], whatever their dates. */
export const amountOf = (goal: DailyGoal, entries: Entry[]): number => {
  const completed = entries.filter((e) => e.status === 'COMPLETED');
  if (goal.type === 'COUNT') return completed.reduce((sum, e) => sum + (e.value ?? 0), 0);
  return completed.length;
};

export const progressOn = (goal: DailyGoal, date: LocalDate, entries: Entry[]): DayProgress => {
  const done = amountOf(goal, entries.filter((e) => e.date === date));
  return { done, target: goal.target, met: done >= goal.target };
};

export const rollupDay = (date: LocalDate, goal: DailyGoal, entries: Entry[]): DayStatus => {
  const progress = progressOn(goal, date, entries);
  const onDate = entries.filter((e) => e.date === date && !interrupted(e));
  if (progress.met) return 'ALL_COMPLETED';
  if (progress.done > 0) return 'PARTIAL';
  if (onDate.length > 0 && onDate.every((e) => e.status === 'SKIPPED')) return 'ALL_SKIPPED';
  return 'PENDING';
};

/** The time of the come-back reminder where no reminder time is set: 09:00, in minutes since midnight. */
export const COME_BACK_DEFAULT_MINUTE = 540;

/** From 21:00 it waits for the next day, unless the owner's own reminder time is that late. */
export const LATEST_MINUTE = 1260;

/** What decides whether the come-back reminder sounds. */
export interface ComeBack {
  /** After how many whole days with nothing done; `null` while it is off. */
  afterDays: number | null;
  /** The last day anything was done in any practice; `null` if nothing ever was. */
  lastDone: LocalDate | null;
  /** The day it last sounded. */
  lastSounded: LocalDate | null;
  /** Whether there is a practice that is not archived. */
  hasPractice: boolean;
  /** The minute of the day it sounds at, at the earliest; defaults to [COME_BACK_DEFAULT_MINUTE]. */
  minute?: number;
}

/** Once after the days missed; then not again before something is done after it sounded. */
export const isComeBackDue = (cb: ComeBack, today: LocalDate, minuteOfDay: number): boolean => {
  if (cb.afterDays == null || cb.lastDone == null || !cb.hasPractice) return false;
  // Neither the day it was last done nor today is a whole day missed.
  const missed = daysBetween(cb.lastDone, today) - 1;
  const hasSounded = cb.lastSounded != null && cb.lastSounded > cb.lastDone;
  const minute = cb.minute ?? COME_BACK_DEFAULT_MINUTE;
  const isTime = minuteOfDay >= minute && (minuteOfDay < LATEST_MINUTE || minute >= LATEST_MINUTE);
  return !hasSounded && missed >= cb.afterDays && isTime;
};

/** How one week stands against its goal: on [done] days (not capped) of [target]. */
export interface WeekProgress {
  done: number;
  target: number;
  met: boolean;
}

/** The week of a weekly goal that [date] is in: Monday to Sunday, both included. */
export const goalWeek = (date: LocalDate): { from: LocalDate; to: LocalDate } => {
  const monday = startOfWeek(date, 1);
  return { from: monday, to: addDays(monday, 6) };
};

/** A day counts once it meets this goal, however many sittings it has beyond that. */
export const weekProgressOn = (goal: DailyGoal, date: LocalDate, days: number, entries: Entry[]): WeekProgress => {
  const week = goalWeek(date);
  const byDay = new Map<LocalDate, Entry[]>();
  for (const e of entries) {
    if (e.date < week.from || e.date > week.to) continue;
    byDay.set(e.date, [...(byDay.get(e.date) ?? []), e]);
  }
  let done = 0;
  for (const [day, ofDay] of byDay) {
    if (progressOn(goal, day, ofDay).met) done++;
  }
  return { done, target: days, met: done >= days };
};
