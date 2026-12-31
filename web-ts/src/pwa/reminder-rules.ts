// The reminders of the page: which occurrences are due, how long a timer waits, and when the come-back reminder sounds.
// Pure ports of the rules in the shared Kotlin app (ComeBack.kt, ReminderLoop); reminders.ts does the database and the
// page work around them.

import type { LocalDate } from '../domain/model';

/** A reminder occurrence, as far as the page needs it. */
export interface DueCandidate {
  id: number;
  state: string;
  scheduledAtEpochMs: number;
}

/** The longest a browser timer may wait (a 32-bit signed delay); a later time is looked at again when it comes. */
export const MAX_TIMER_DELAY = 2_147_483_647;

/** The occurrences that are due now: armed, and their time has come. Nothing is due while the reminders are paused. */
export const dueOccurrences = <T extends DueCandidate>(rows: readonly T[], now: number, paused: boolean): T[] =>
  paused ? [] : rows.filter((row) => row.state === 'ARMED' && row.scheduledAtEpochMs <= now);

/** The armed occurrences still to come, the earliest first: what the push plan lists. */
export const upcomingOccurrences = <T extends DueCandidate>(rows: readonly T[], now: number): T[] =>
  rows
    .filter((row) => row.state === 'ARMED' && row.scheduledAtEpochMs > now)
    .sort((a, b) => a.scheduledAtEpochMs - b.scheduledAtEpochMs);

/** The delay of a timer for [at]: none when it is past, and at most [MAX_TIMER_DELAY]. */
export const timerDelay = (at: number, now: number): number => Math.min(Math.max(0, at - now), MAX_TIMER_DELAY);

// ---- The come-back reminder (ComeBack.kt) ----

/** The time of the come-back reminder where no reminder time is set: 09:00. */
export const COME_BACK_DEFAULT_MINUTE = 540;
/** From 21:00 it waits for the next day, unless the owner's own reminder time is that late. */
const LATEST_MINUTE = 1260;

export interface ComeBackState {
  /** After how many whole days with nothing done; `null` while it is off. */
  afterDays: number | null;
  /** The last day anything was done in any practice, `null` if nothing ever was. */
  lastDone: LocalDate | null;
  /** The day it last sounded. */
  lastSounded: LocalDate | null;
  /** Whether a practice that is not archived exists. */
  hasPractice: boolean;
  /** The minute of the day it sounds at, at the earliest. */
  minute: number;
}

const DAY_MS = 24 * 60 * 60 * 1000;

/** Whole days from one date to another (`to` minus `from`), both as `YYYY-MM-DD`. */
export const daysFrom = (from: LocalDate, to: LocalDate): number => {
  const [fy = 0, fm = 1, fd = 1] = from.split('-').map(Number);
  const [ty = 0, tm = 1, td = 1] = to.split('-').map(Number);
  return Math.round((Date.UTC(ty, tm - 1, td) - Date.UTC(fy, fm - 1, fd)) / DAY_MS);
};

/**
 * Once after the days missed; then not again before something is done after it sounded. Neither the day it was last done
 * nor today counts as a whole day missed.
 */
export const comeBackDue = (state: ComeBackState, now: { date: LocalDate; minuteOfDay: number }): boolean => {
  if (state.afterDays === null || state.lastDone === null || !state.hasPractice) return false;
  const missed = daysFrom(state.lastDone, now.date) - 1;
  const hasSounded = state.lastSounded !== null && state.lastSounded > state.lastDone;
  const isTime =
    now.minuteOfDay >= state.minute && (now.minuteOfDay < LATEST_MINUTE || state.minute >= LATEST_MINUTE);
  return !hasSounded && missed >= state.afterDays && isTime;
};
