// The timing of a sitting, as pure functions of the wall clock (ports of CountdownFraction, Countdown, SittingMarks,
// SittingGap, SittingTimer and the Sitting model). Nothing here counts ticks: every answer is worked out from the
// timestamps, so a phone that slept, or a hidden tab whose timers ran late, gets the right time back.
import type { TodaySlot, TodayPracticeRow } from '../../domain/today';
import { EVERY_MINUTES, type IntervalGong, type Sitting } from './sitting-types';

export const MILLIS_PER_MINUTE = 60_000;
const MILLIS_PER_SECOND = 1000;
const SECONDS_PER_MINUTE = 60;
const MINUTES_PER_HOUR = 60;

/** How long the page may be gone before a running sitting counts as stopped: a reload or a quick reopen does not stop it. */
export const SITTING_GAP_MILLIS = 2 * MILLIS_PER_MINUTE;

/** A gong later than this, as after a phone that slept, would only mislead. */
export const MAX_MARK_DELAY_MILLIS = 60_000;

/** The dedication opens by itself when this much is left. */
export const DEDICATION_LAST_MILLIS = 60_000;

const twoDigits = (n: number): string => String(n).padStart(2, '0');

/** `m:ss`, from an hour on `h:mm:ss`, of whole seconds. */
export const clockText = (seconds: number): string => {
  const minutes = Math.floor(seconds / SECONDS_PER_MINUTE);
  const hours = Math.floor(minutes / MINUTES_PER_HOUR);
  const rest = seconds % SECONDS_PER_MINUTE;
  return hours === 0
    ? `${minutes}:${twoDigits(rest)}`
    : `${hours}:${twoDigits(minutes % MINUTES_PER_HOUR)}:${twoDigits(rest)}`;
};

/** The countdown: rounded up, so it shows its full length first and never 0:00 while it runs. */
export const countdownText = (leftMillis: number): string =>
  clockText(Math.ceil(Math.max(0, leftMillis) / MILLIS_PER_SECOND));

/** What is left of a sitting of [minutes], from 1 at its start to 0 at its end; 0 when the length is unknown. */
export const countdownFraction = (leftMillis: number, minutes: number): number => {
  if (minutes <= 0) return 0;
  return Math.min(1, Math.max(0, leftMillis / (minutes * MILLIS_PER_MINUTE)));
};

/** When a sitting of [length] minutes that begins at [startAt] is signalled before its end, earliest first. */
export const sittingMarks = (startAt: number, length: number, interval: IntervalGong): number[] => {
  const whole = length * MILLIS_PER_MINUTE;
  if (interval === 'OFF') return [];
  if (interval === 'HALFWAY') return [startAt + Math.floor(whole / 2)];
  const every = (EVERY_MINUTES[interval] ?? 0) * MILLIS_PER_MINUTE;
  const marks: number[] = [];
  if (every <= 0) return marks;
  for (let at = every; at < whole; at += every) marks.push(startAt + at);
  return marks;
};

/** The marks due after [after] and not later than [now], earliest first. */
export const marksDue = (marks: readonly number[], after: number, now: number): number[] =>
  marks.filter((m) => m > after && m <= now);

/** Whether a mark due at [due] is still worth a gong at [now]: a late one, as after a sleep, would only mislead. */
export const isMarkTimely = (due: number, now: number): boolean => now - due <= MAX_MARK_DELAY_MILLIS;

/** Whether a sitting is over: not paused, and its end has come. */
export const isSittingOver = (sitting: Sitting, now: number): boolean =>
  sitting.pausedAt === null && now >= sitting.endAt;

/** What is left of [sitting] at [now], counted without the time it was paused. */
export const leftAt = (sitting: Sitting, now: number): number =>
  sitting.pausedAt !== null ? Math.max(0, sitting.pausedLeft ?? 0) : Math.max(0, sitting.endAt - now);

/** Whether the dedication opens now: with [leftMillis] to go of [minutes]; never in a sitting of one minute. */
export const isDedicationDue = (leftMillis: number, minutes: number, hasDedication: boolean): boolean =>
  hasDedication && minutes > 1 && leftMillis >= 1 && leftMillis <= DEDICATION_LAST_MILLIS;

/** Whole minutes sat at [now] of a sitting, from its length and what is left. */
const satMinutes = (sitting: Sitting, left: number): number =>
  Math.floor((sitting.minutes * MILLIS_PER_MINUTE - left) / MILLIS_PER_MINUTE);

/**
 * This sitting as stopped at [now], with its whole minutes so far; `null` when it is not recorded: a free one, or under
 * a minute.
 */
export const interruptedAt = (sitting: Sitting, now: number): Sitting | null => {
  if (sitting.isFree) return null;
  const sat = satMinutes(sitting, leftAt(sitting, now));
  return sat < 1 ? null : { ...sitting, minutes: sat, interrupted: true };
};

/** Pauses [sitting] at [now]: what is left is kept, and the sitting does not end until it is resumed. */
export const pauseSitting = (sitting: Sitting, now: number): Sitting =>
  sitting.pausedAt !== null ? sitting : { ...sitting, pausedAt: now, pausedLeft: Math.max(0, sitting.endAt - now) };

/**
 * Resumes a paused [sitting] at [now]: its end moves by the time it was paused, and so do the gongs due after the
 * pause. A sitting that was not paused is given back as it is.
 */
export const resumeSitting = (sitting: Sitting, now: number): Sitting => {
  if (sitting.pausedAt === null) return sitting;
  const pausedAt = sitting.pausedAt;
  const shift = now - pausedAt;
  return {
    ...sitting,
    endAt: now + (sitting.pausedLeft ?? 0),
    marks: sitting.marks.map((m) => (m > pausedAt ? m + shift : m)),
    pausedAt: null,
    pausedLeft: null,
  };
};

/** What a running sitting became after its page went away (SittingAfterGap in SittingGap.kt). */
export type SittingAfterGap = { kind: 'resume' } | { kind: 'endedAtLastSign'; kept: Sitting | null };

/**
 * Decides what a running sitting becomes after its page went away. [lastSignMillis] is the last time the page was known
 * to be alive with the sitting running. A gap up to [graceMillis] is a reload or a quick reopen, and the sitting goes on.
 */
export const sittingAfterGap = (
  running: Sitting,
  lastSignMillis: number,
  nowMillis: number,
  graceMillis: number = SITTING_GAP_MILLIS,
): SittingAfterGap => {
  const isBack = nowMillis - lastSignMillis <= graceMillis;
  // Its end came before the page went away: it is over, and it is recorded in full.
  const isOver = running.pausedAt === null && lastSignMillis >= running.endAt;
  // A sign from before this sitting began belongs to an earlier one.
  const isStale = !running.isFree && lastSignMillis < running.startAt;
  if (isBack || isOver || isStale) return { kind: 'resume' };
  if (running.isFree) return { kind: 'endedAtLastSign', kept: null };
  const sat = satMinutes(running, leftAt(running, lastSignMillis));
  // Its end passed while the page was gone (a locked phone): it may well have been sat through, so it is asked about.
  if (running.pausedAt === null && nowMillis >= running.endAt) {
    const minutes = Math.max(1, sat);
    return { kind: 'endedAtLastSign', kept: { ...running, minutes, interrupted: true, fullMinutes: running.minutes } };
  }
  return { kind: 'endedAtLastSign', kept: sat < 1 ? null : { ...running, minutes: sat, interrupted: true } };
};

/** The reminder slot a sitting that began on a page answers: the pending one nearest to its start, earliest on a tie. */
export const nearestPendingSlot = (row: TodayPracticeRow, startMinute: number): TodaySlot | undefined => {
  let best: TodaySlot | undefined;
  let bestDistance = Number.POSITIVE_INFINITY;
  const pending = row.slots
    .filter((s) => s.status === 'UNKNOWN')
    .sort((a, b) => (a.minuteOfDay ?? -1) - (b.minuteOfDay ?? -1));
  for (const slot of pending) {
    const distance = Math.abs((slot.minuteOfDay ?? startMinute) - startMinute);
    if (distance < bestDistance) {
      best = slot;
      bestDistance = distance;
    }
  }
  return best;
};
