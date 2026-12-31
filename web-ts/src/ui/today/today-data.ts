// What the Today screen reads of the database for one day: the active practices that have an enabled reminder time,
// each as a row of the day, in the order of Today. Port of TodayViewModel.kt's reading of the day.
import type { Db } from '../../data/db';
import { allPractices, allSlots } from '../../data/queries';
import type { PracticeRow } from '../../data/rows';
import { isSettledToday, isSettled, orderTodayRows, readTodaySnapshot, buildTodayPracticeRow, type TodayPracticeRow, type TodaySlot } from '../../domain/today';
import type { LocalDate, PracticeType } from '../../domain/model';

export interface TodayPracticeInfo {
  id: number;
  name: string;
  type: PracticeType;
  /** The length of a timed sitting when it is only ticked. */
  timerMinutes: number;
}

export interface TodayData {
  /** The day these rows are of; the screen drops rows of a day it no longer shows. */
  date: LocalDate;
  /** Rows of the practices with at least one enabled reminder time, unordered. */
  rows: TodayPracticeRow[];
  /** Every active practice, whether it has reminder times or not: the choice of a new reminder. */
  active: TodayPracticeInfo[];
}

/** Reads the day [date] in one go. Run it inside `live`, so that it follows the data. */
export const readToday = async (db: Db, date: LocalDate): Promise<TodayData> => {
  const practices = (await allPractices(db.exec)).filter((p) => !p.archived);
  const slots = await allSlots(db.exec);
  const snapshot = await readTodaySnapshot(db, date);
  const rows: TodayPracticeRow[] = [];
  for (const practice of practices) {
    const own = slots.filter((s) => s.practiceId === practice.id);
    if (own.some((s) => s.enabled)) rows.push(buildTodayPracticeRow(practice, own, snapshot));
  }
  return {
    date,
    rows,
    active: practices.map((p) => infoOf(p)),
  };
};

const infoOf = (p: PracticeRow): TodayPracticeInfo => ({
  id: p.id,
  name: p.name,
  type: p.practiceType,
  timerMinutes: p.timerMinutes,
});

/** Rows in the order of Today, given the clock. */
export const orderedRows = (data: TodayData, now: number): TodayPracticeRow[] =>
  orderTodayRows(data.rows, data.date, now);

/** The slots of a row by their time, those without one first: the order they are listed in. */
export const sortedSlots = (slots: TodaySlot[]): TodaySlot[] =>
  [...slots].sort((a, b) => {
    if (a.minuteOfDay === null || b.minuteOfDay === null) {
      return a.minuteOfDay === b.minuteOfDay ? 0 : a.minuteOfDay === null ? -1 : 1;
    }
    return a.minuteOfDay - b.minuteOfDay;
  });

/** The answer a quick button of a row gives: the first open time of the day, if any. */
export const openSlotOf = (row: TodayPracticeRow): TodaySlot | undefined => sortedSlots(row.slots).find((s) => s.status === 'UNKNOWN');

/**
 * What the one button of a row does, for today: start a timed sitting, count malas, or say that the time is done. A
 * practice that asks more than it has times gets a button to add one. `null` where nothing is asked.
 */
export type QuickAction = 'begin' | 'malas' | 'done' | 'extra' | null;

export const quickActionOf = (row: TodayPracticeRow, isPastDay: boolean): QuickAction => {
  if (isPastDay || isSettled(row)) return null;
  const open = openSlotOf(row);
  if (open) {
    if (row.goal.type === 'TIMED') return 'begin';
    if (row.goal.type === 'COUNT') return 'malas';
    return 'done';
  }
  return row.goal.type === 'UNTIMED' && !isSettledToday(row) ? 'extra' : null;
};
