// When a counted practice with a total goal is expected to reach it, at the pace of the last days it was counted on.
import { addDays, daysBetween } from './dates';
import type { LocalDate } from './model';
import { MANTRAS_PER_MALA } from './stats';

/** The pace is the count of the last this many days, or of the days since the first record when there are fewer. */
export const PACE_WINDOW_DAYS = 30;
/** An estimate further away than this is not shown. */
export const ESTIMATE_LIMIT_DAYS = 50 * 365.25;

/** The malas recorded on one day of a practice. */
export interface CountedDay {
  date: LocalDate;
  malas: number;
}

export interface GoalEstimateInput {
  /** The total goal, in mantras; `null` when there is none. */
  goal: number | null;
  /** The mantras counted so far, the loose ones too. */
  done: number;
  /** The days with malas of this practice, in any order. */
  days: CountedDay[];
  today: LocalDate;
}

/**
 * The day the total goal is expected to be reached at the pace of the last [PACE_WINDOW_DAYS] days, counting today
 * (or of the days since the first record, when that is shorter, counting both ends). `null` when there is no goal, the
 * goal is met, nothing was counted in the window, or the day is more than 50 years away.
 */
export const estimateGoalDate = ({ goal, done, days, today }: GoalEstimateInput): LocalDate | null => {
  if (goal === null || done >= goal) return null;
  const windowStart = addDays(today, -(PACE_WINDOW_DAYS - 1));
  const counted = days.filter((d) => d.malas > 0 && d.date <= today);
  const recent = counted.filter((d) => d.date >= windowStart).reduce((sum, d) => sum + d.malas, 0);
  if (recent === 0) return null;
  const first = counted.reduce((min, d) => (d.date < min ? d.date : min), counted[0]?.date ?? today);
  const span = Math.min(PACE_WINDOW_DAYS, daysBetween(first, today) + 1);
  const mantrasPerDay = (recent * MANTRAS_PER_MALA) / span;
  const daysLeft = Math.ceil((goal - done) / mantrasPerDay);
  if (daysLeft > ESTIMATE_LIMIT_DAYS) return null;
  return addDays(today, daysLeft);
};
