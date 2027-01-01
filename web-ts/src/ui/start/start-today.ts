// What the returning start screen says of today: how many of the practices are done, and the next reminder still ahead. A
// practice is done when its goal of the day is met (isGoalMet), the same rule as on the Today screen.
import type { Db } from '../../data/db';
import { allPractices, allSlots } from '../../data/queries';
import type { PracticeRow, SlotRow } from '../../data/rows';
import type { LocalDate } from '../../domain/model';
import { buildTodayPracticeRow, isGoalMet, readTodaySnapshot, reminderProgress, type TodayPracticeRow, type TodaySnapshot } from '../../domain/today';

/** The day's row of every practice that is not archived, with a reminder time or without one (the Today screen shows only
 * those with one). */
export const startRows = (practices: PracticeRow[], slots: SlotRow[], snapshot: TodaySnapshot): TodayPracticeRow[] =>
  practices
    .filter((practice) => !practice.archived)
    .map((practice) => buildTodayPracticeRow(practice, slots.filter((slot) => slot.practiceId === practice.id), snapshot));

export const readStartRows = async (db: Db, date: LocalDate): Promise<TodayPracticeRow[]> =>
  startRows(await allPractices(db.exec), await allSlots(db.exec), await readTodaySnapshot(db, date));

export interface StartTodaySummary {
  /** The practices counted. */
  total: number;
  /** Of them, the ones whose goal of the day is met. */
  done: number;
  /** The earliest reminder time still ahead today, in minutes after midnight; `null` when none is left. */
  nextMinuteOfDay: number | null;
}

/** Counts today for the start screen, given the clock as minutes after midnight ([minuteNow]). */
export const summarizeToday = (rows: TodayPracticeRow[], minuteNow: number): StartTodaySummary => {
  const upcoming = rows
    .map((row) => reminderProgress(row, minuteNow).nextMinuteOfDay)
    .filter((minute): minute is number => minute !== null);
  return {
    total: rows.length,
    done: rows.filter(isGoalMet).length,
    nextMinuteOfDay: upcoming.length === 0 ? null : Math.min(...upcoming),
  };
};
