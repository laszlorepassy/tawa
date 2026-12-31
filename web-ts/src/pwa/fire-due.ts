// The reminders that are due are fired, as the shared Kotlin app does it: ReminderLoop.fireDue and
// ReminderFireHandler.kt. A reminder that comes due during a sitting waits for its end (it is held, and stays ARMED);
// one already answered or whose day's goal is met is SUPPRESSED; of several overdue only the latest is posted, and
// only up to an hour late; a reminder that is not posted stays FIRED and open on Today. Plain TypeScript, so that a
// test can run it; the page's sound and notifications are in pwa/reminders.svelte.ts.
import type { Db, Exec } from '../data/db';
import { OCCURRENCE, answersSlot } from '../data/planner';
import { entriesOfDay, findOccurrence, findPractice, unresolvedOccurrences, upsertOccurrence, type OccurrenceRow } from '../data/queries';
import { entryOfRow, type PracticeRow } from '../data/rows';
import { goalOf, type PracticeType } from '../domain/model';
import { progressOn } from '../domain/progress';
import { dueOccurrences } from './reminder-rules';

/** A reminder later than this is not posted, as after a phone that was off: it only waits on Today. */
export const MAX_DELAY_MS = 60 * 60_000;
/** The longest sitting, by which one that waited for its end may be later still. */
export const MAX_WAIT_MS = 180 * 60_000;
/** A reminder this late or less is on time. */
const ON_TIME_MS = 2 * 60_000;
/** How many held reminders are kept (the Kotlin SittingStore keeps 50). */
const MAX_WAITING = 50;

/** The sitting, as the reminders need it: whether one runs, and the reminders held back until it ends. */
export interface SittingWait {
  running(): boolean;
  /** Keeps [id] back until the sitting ends. */
  hold(id: number): void;
  /** Whether [id] came due during a sitting. */
  held(id: number): boolean;
  forget(id: number): void;
}

/** The held reminders, kept in [initial] and saved through [save] at each change. */
export const createSittingWait = (
  running: () => boolean,
  initial: readonly number[] = [],
  save: (ids: number[]) => void = () => {},
): SittingWait => {
  let ids = [...initial];
  const write = (): void => save([...ids]);
  return {
    running,
    hold(id) {
      ids = [...ids.filter((x) => x !== id), id].slice(-MAX_WAITING);
      write();
    },
    held: (id) => ids.includes(id),
    forget(id) {
      if (!ids.includes(id)) return;
      ids = ids.filter((x) => x !== id);
      write();
    },
  };
};

/** A reminder that has just been fired: the occurrence as it is now, its practice (name and type), and whether it was posted. */
export interface Fired {
  occurrence: OccurrenceRow;
  name: string;
  type: PracticeType;
  posted: boolean;
}

/** Fires the reminders due at [nowMs], in one transaction. [paused] fires them silently: they stay open on Today. */
export const fireDue = (db: Db, nowMs: number, paused: boolean, sitting: SittingWait): Promise<Fired[]> =>
  db.transaction(async (exec) => {
    const late = (o: OccurrenceRow): number => nowMs - o.scheduledAtEpochMs;
    const due = dueOccurrences(await unresolvedOccurrences(exec), nowMs).sort(
      (a, b) => b.scheduledAtEpochMs - a.scheduledAtEpochMs,
    );
    const isOnTime = (o: OccurrenceRow): boolean => late(o) <= ON_TIME_MS || sitting.held(o.id);
    const onTime = due.filter(isOnTime);
    const missed = due.filter((o) => !isOnTime(o));

    const fired: Fired[] = [];
    let shown = false;
    // The earliest first, as they come one by one.
    for (const o of [...onTime].reverse()) {
      const result = await fireOne(exec, o.id, paused, nowMs, sitting);
      if (result) fired.push(result);
      if (result?.posted) shown = true;
    }
    // Of the missed ones only the latest is posted; the others only stay on Today.
    for (const o of missed) {
      const result = await fireOne(exec, o.id, paused || shown, nowMs, sitting);
      if (result) fired.push(result);
      if (result?.posted) shown = true;
    }
    return fired;
  });

/** ReminderFireHandler.fire: `null` when nothing was fired (held back, closed, or suppressed). */
const fireOne = async (
  exec: Exec,
  id: number,
  silent: boolean,
  nowMs: number,
  sitting: SittingWait,
): Promise<Fired | null> => {
  if (!silent && waits(sitting, id)) return null;
  const mayBeLate = MAX_DELAY_MS + (sitting.held(id) ? MAX_WAIT_MS : 0);
  sitting.forget(id);
  const occurrence = await findOccurrence(exec, id);
  if (occurrence?.state !== OCCURRENCE.ARMED) return null;
  const practice = await findPractice(exec, occurrence.practiceId);
  if (!practice) return null;
  const mayPost = !silent && nowMs - occurrence.scheduledAtEpochMs <= mayBeLate;
  return decide(exec, occurrence, practice, mayPost, nowMs);
};

/** Holds [id] back when a sitting runs; `false` when none does (also when it has just ended). */
const waits = (sitting: SittingWait, id: number): boolean => {
  if (!sitting.running()) return false;
  sitting.hold(id);
  // It may have ended just now, too early to have released this one.
  return sitting.running();
};

const decide = async (
  exec: Exec,
  occurrence: OccurrenceRow,
  practice: PracticeRow,
  mayPost: boolean,
  nowMs: number,
): Promise<Fired | null> => {
  const entries = await entriesOfDay(exec, occurrence.practiceId, occurrence.scheduledDate);
  const isMet = progressOn(goalOf(practice), occurrence.scheduledDate, entries.map(entryOfRow)).met;
  if (answersSlot(entries, occurrence.slotId) || isMet) {
    await upsertOccurrence(exec, { ...occurrence, state: OCCURRENCE.SUPPRESSED });
    return null;
  }
  // A reminder that may not be posted is still FIRED: it stays open on Today, without a notification.
  const fired: OccurrenceRow = {
    ...occurrence,
    state: OCCURRENCE.FIRED,
    notifiedAtEpochMs: mayPost ? nowMs : null,
  };
  await upsertOccurrence(exec, fired);
  return { occurrence: fired, name: practice.name, type: practice.practiceType, posted: mayPost };
};
