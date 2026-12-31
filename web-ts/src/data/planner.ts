// Port of OccurrencePlanner.kt and OccurrenceResolver.kt: plans the reminders of the next days into
// reminder_occurrences and arms or cancels their alarms. Every change runs in one transaction, and the alarms are
// called inside it, so an alarm must never touch the database.
import { addDays, localClock } from '../domain/dates';
import type { LocalDate } from '../domain/model';
import { resolveOccurrenceInstant } from '../domain/reminders';
import type { Db, Exec } from './db';
import {
  allPractices,
  deleteClosedOccurrencesBefore,
  deleteOccurrence,
  deleteOccurrencesOfPractice,
  entriesOfDay,
  findOccurrenceBySlotDate,
  occurrencesOfPractice,
  setOccurrenceExact,
  slotsOfPractice,
  unresolvedOccurrences,
  upsertOccurrence,
  type OccurrenceRow,
} from './queries';
import { NO_SLOT, type EntryRow, type PracticeRow } from './rows';

/** Arms and cancels the alarms of reminder occurrences. On the web: timers and notifications. */
export interface Alarms {
  /** Arms the alarm of occurrence [id] for [atEpochMs]. Resolves `false` when it can only be inexact. */
  schedule(id: number, atEpochMs: number): Promise<boolean>;
  /** Cancels the alarm and the notice of occurrence [id]. */
  cancel(id: number): Promise<void>;
}

/** What the planning and the answers need from outside the database. */
export interface Env {
  alarms: Alarms;
  /** Milliseconds since 1970. */
  now(): number;
  /** Hours after a reminder time until it is closed by itself; 24 in the app. */
  resolveDeadlineHours?: number;
}

/** The states of a reminder occurrence, as the database stores them. */
export const OCCURRENCE = {
  ARMED: 'ARMED',
  FIRED: 'FIRED',
  RESOLVED: 'RESOLVED',
  ABANDONED: 'ABANDONED',
  SUPPRESSED: 'SUPPRESSED',
} as const;

const HORIZON_DAYS = 3;
const KEPT_DAYS = 30;
const HOUR_MS = 3_600_000;
const DEFAULT_DEADLINE_HOURS = 24;

/**
 * An instant as the Kotlin app writes it: `2026-01-01T08:00:00Z`, with milliseconds only when there are some.
 */
export const isoInstant = (ms: number): string => {
  const iso = new Date(ms).toISOString();
  return ms % 1000 === 0 ? iso.replace('.000Z', 'Z') : iso;
};

const deadlineHours = (env: Env): number => env.resolveDeadlineHours ?? DEFAULT_DEADLINE_HOURS;

interface SlotPlan {
  practiceId: number;
  slotId: number;
  minuteOfDay: number;
}

/** Reads one practice's entries of a date once; every reminder time walks the same dates. */
const answersOf = (exec: Exec, practiceId: number) => {
  const byDate = new Map<LocalDate, EntryRow[]>();
  return async (date: LocalDate): Promise<EntryRow[]> => {
    let entries = byDate.get(date);
    if (!entries) {
      entries = await entriesOfDay(exec, practiceId, date);
      byDate.set(date, entries);
    }
    return entries;
  };
};

/** Whether one of these entries settles [slotId], under its own id or under the `NO_SLOT` sentinel. */
export const answersSlot = (entries: EntryRow[], slotId: number): boolean =>
  entries.some(
    (e) => (e.status === 'COMPLETED' || e.status === 'SKIPPED') && (e.slotId === slotId || e.slotId === NO_SLOT),
  );

/** Plans every practice for today and the next days, inside a transaction of its own. */
export const replanAll = (db: Db, env: Env): Promise<void> => db.transaction((exec) => replanIn(exec, env));

/** [replanAll] inside a transaction that the caller already has. */
export const replanIn = async (exec: Exec, env: Env): Promise<void> => {
  const today = localClock(env.now()).date;
  const dates = Array.from({ length: HORIZON_DAYS + 1 }, (_, i) => addDays(today, i));
  for (const practice of await allPractices(exec)) {
    await planPractice(exec, env, practice, dates);
  }
};

const planPractice = async (exec: Exec, env: Env, practice: PracticeRow, dates: LocalDate[]): Promise<void> => {
  if (practice.archived) {
    await cancelAllFor(exec, env, practice.id);
    return;
  }
  const enabled = (await slotsOfPractice(exec, practice.id)).filter((s) => s.enabled);
  await cancelStaleArmed(exec, env, practice.id, new Set(enabled.map((s) => s.id)));

  const entriesOn = answersOf(exec, practice.id);
  for (const slot of enabled) {
    const plan: SlotPlan = { practiceId: practice.id, slotId: slot.id, minuteOfDay: slot.minuteOfDay };
    for (const date of dates) await planDate(exec, env, plan, date, entriesOn);
  }
};

const planDate = async (
  exec: Exec,
  env: Env,
  plan: SlotPlan,
  date: LocalDate,
  entriesOn: (date: LocalDate) => Promise<EntryRow[]>,
): Promise<void> => {
  const existing = await findOccurrenceBySlotDate(exec, plan.practiceId, plan.slotId, date);
  if (!existing && answersSlot(await entriesOn(date), plan.slotId)) return;

  const scheduledAt = resolveOccurrenceInstant(date, plan.minuteOfDay);
  const moved = existing?.scheduledAtEpochMs !== scheduledAt;
  const past = scheduledAt <= env.now();
  // A reminder that already rang rings again only if its time was moved to later in the day; an answered one is
  // closed for good.
  const rings =
    existing === null ||
    existing.state === OCCURRENCE.ARMED ||
    (existing.state === OCCURRENCE.FIRED && moved && !past);
  if (!rings) return;

  // A time that had passed when it was set waits on Today for an answer, and never rings.
  const missedOnSetting = moved && past;
  const base = existing ?? newOccurrence(plan, date);
  const occurrence: OccurrenceRow = {
    ...base,
    scheduledAtEpochMs: scheduledAt,
    resolveDeadlineMs: scheduledAt + deadlineHours(env) * HOUR_MS,
    state: missedOnSetting ? OCCURRENCE.FIRED : OCCURRENCE.ARMED,
    notifiedAtEpochMs: null,
  };
  if (existing && moved) await env.alarms.cancel(existing.id);
  const id = await upsertOccurrence(exec, occurrence);
  if (!missedOnSetting) {
    const exact = await env.alarms.schedule(id, scheduledAt);
    await setOccurrenceExact(exec, id, exact);
  }
};

const newOccurrence = (plan: SlotPlan, date: LocalDate): OccurrenceRow => ({
  id: 0,
  practiceId: plan.practiceId,
  slotId: plan.slotId,
  scheduledDate: date,
  scheduledAtEpochMs: 0,
  state: OCCURRENCE.ARMED,
  exact: false,
  notifiedAtEpochMs: null,
  resolveDeadlineMs: 0,
});

/** Cancels and forgets every occurrence of a practice: it is archived. */
const cancelAllFor = async (exec: Exec, env: Env, practiceId: number): Promise<void> => {
  for (const occ of await occurrencesOfPractice(exec, practiceId)) await env.alarms.cancel(occ.id);
  await deleteOccurrencesOfPractice(exec, practiceId);
};

/** Removes the armed occurrences of reminder times that no longer exist or are no longer enabled. */
const cancelStaleArmed = async (exec: Exec, env: Env, practiceId: number, enabledSlotIds: Set<number>): Promise<void> => {
  const stale = (await occurrencesOfPractice(exec, practiceId)).filter(
    (o) => o.state === OCCURRENCE.ARMED && !enabledSlotIds.has(o.slotId),
  );
  for (const occ of stale) {
    await env.alarms.cancel(occ.id);
    await deleteOccurrence(exec, occ.id);
  }
};

/** Closes the occurrences after their deadline, and arms those whose alarm should have fired by now. */
export const reconcile = (db: Db, env: Env): Promise<void> =>
  db.transaction(async (exec) => {
    const now = env.now();
    for (const occ of await unresolvedOccurrences(exec)) {
      const hardDeadline = occ.scheduledAtEpochMs + deadlineHours(env) * HOUR_MS;
      if (hardDeadline <= now) {
        await env.alarms.cancel(occ.id);
        await upsertOccurrence(exec, { ...occ, state: OCCURRENCE.ABANDONED });
      } else if (occ.state === OCCURRENCE.ARMED && occ.scheduledAtEpochMs < now) {
        await reArm(exec, env, occ.id, now);
      } else if (occ.state === OCCURRENCE.ARMED) {
        await reArm(exec, env, occ.id, occ.scheduledAtEpochMs);
      }
    }
  });

const reArm = async (exec: Exec, env: Env, id: number, atEpochMs: number): Promise<void> => {
  const exact = await env.alarms.schedule(id, atEpochMs);
  await setOccurrenceExact(exec, id, exact);
};

/** Closes the occurrences of finished days, and drops the closed ones of more than 30 days ago. */
export const sweepMidnight = (db: Db, today: LocalDate): Promise<void> =>
  db.transaction(async (exec) => {
    for (const occ of await unresolvedOccurrences(exec)) {
      if (occ.scheduledDate >= today) continue;
      await upsertOccurrence(exec, { ...occ, state: OCCURRENCE.RESOLVED });
    }
    await deleteClosedOccurrencesBefore(exec, addDays(today, -KEPT_DAYS));
  });
