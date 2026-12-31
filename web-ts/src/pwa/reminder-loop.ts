// The loop of the reminders, as ReminderLoop.tick does it (reminding/ReminderLoop.kt): the plan of the reminders is made
// again at the start, on return to the page, once an hour, and at a day change; then the due reminders are fired. Plain
// TypeScript, so that a test can run the days through it; reminders.svelte.ts calls it with the page's database and clock.
import type { Db } from '../data/db';
import { reconcile, replanAll, sweepMidnight, type Env } from '../data/planner';
import { localClock } from '../domain/dates';
import type { Instant, LocalDate } from '../domain/model';
import { fireDue, type Fired, type SittingWait } from './fire-due';

/** How often the plan is made again even if nothing seems to have changed. */
export const PLAN_PERIOD_MS = 60 * 60_000;

/** When the plan was last made, and on which day. */
export interface PlanMark {
  at: Instant;
  day: LocalDate;
}

/**
 * Whether the plan must be made again: never made, made more than an hour ago, made in the future (the clock was set
 * back), or on another day.
 */
export const planDue = (mark: PlanMark | null, now: Instant, today: LocalDate): boolean => {
  if (mark === null) return true;
  const fresh = now - mark.at >= 0 && now - mark.at <= PLAN_PERIOD_MS;
  return !fresh || mark.day !== today;
};

/** Makes the plan again when it is due (or when [force]d, as on return to the page). Returns the new mark. */
export const replanIfDue = async (
  db: Db,
  env: Env,
  mark: PlanMark | null,
  now: Instant,
  force = false,
): Promise<PlanMark | null> => {
  const today = localClock(now).date;
  if (!force && !planDue(mark, now, today)) return mark;
  await reconcile(db, env);
  await sweepMidnight(db, today);
  await replanAll(db, env);
  return { at: now, day: today };
};

export interface LoopResult {
  plan: PlanMark | null;
  fired: Fired[];
}

/** One round of the loop: the plan when it is due, then the reminders that are due. Each step is its own transaction. */
export const loopTick = async (
  db: Db,
  env: Env,
  sitting: SittingWait,
  paused: boolean,
  mark: PlanMark | null,
  now: Instant,
  force = false,
): Promise<LoopResult> => {
  const plan = await replanIfDue(db, env, mark, now, force);
  const fired = await fireDue(db, now, paused, sitting);
  return { plan, fired };
};
