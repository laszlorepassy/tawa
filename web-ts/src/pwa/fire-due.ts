// The part of the reminders that changes the database: the occurrences that are due are fired, and the ones fired are
// returned with the name of their practice to be shown (WebReminders.kt). Plain TypeScript, so that a test can run it;
// the page's sound, notice and timers are in pwa/reminders.svelte.ts.
import type { Db } from '../data/db';
import { OCCURRENCE } from '../data/planner';
import { findPractice, unresolvedOccurrences, upsertOccurrence, type OccurrenceRow } from '../data/queries';
import { dueOccurrences } from './reminder-rules';

/** An occurrence that has just fired, and the name of its practice (`Tawa` when the practice is gone). */
export interface Fired {
  occurrence: OccurrenceRow;
  name: string;
}

/** Fires the occurrences due at [nowMs] (none while [paused]), in one transaction, and says which they were. */
export const fireDue = (db: Db, nowMs: number, paused: boolean): Promise<Fired[]> =>
  db.transaction(async (exec) => {
    const due = dueOccurrences(await unresolvedOccurrences(exec), nowMs, paused);
    const result: Fired[] = [];
    for (const occurrence of due) {
      await upsertOccurrence(exec, { ...occurrence, state: OCCURRENCE.FIRED, notifiedAtEpochMs: nowMs });
      const practice = await findPractice(exec, occurrence.practiceId);
      result.push({ occurrence, name: practice?.name ?? 'Tawa' });
    }
    return result;
  });
