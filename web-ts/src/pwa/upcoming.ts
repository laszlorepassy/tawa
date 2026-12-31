// The reminders that are still to ring in the next days, for the closed app's push plan: a port of
// scheduling/UpcomingReminder.kt (upcomingReminders). A reminder that is answered, or whose day's goal is met, is left out;
// archived practices and disabled reminder times too. While the reminders are paused, the plan is empty
// (web/Main.kt updatePush). Plain TypeScript, so a test can run it.
import { answersSlot } from '../data/planner';
import type { EntryRow, PracticeRow, SlotRow } from '../data/rows';
import { entryOfRow } from '../data/rows';
import { addDays, localClock } from '../domain/dates';
import { goalOf, type Instant } from '../domain/model';
import { progressOn } from '../domain/progress';
import { resolveOccurrenceInstant } from '../domain/reminders';

/** One reminder that is still to ring: when, and the name of its practice. */
export interface UpcomingReminder {
  at: Instant;
  name: string;
}

/** The rows the list is made of. */
export interface UpcomingData {
  practices: PracticeRow[];
  slots: SlotRow[];
  /** Entries of at least the days listed (others are ignored). */
  entries: EntryRow[];
}

/**
 * The reminders of today and the next [days] - 1 days that are still to ring, the earliest first. Empty while [paused].
 */
export const upcomingReminders = (
  data: UpcomingData,
  now: Instant,
  days: number,
  paused: boolean,
): UpcomingReminder[] => {
  if (paused) return [];
  const today = localClock(now).date;
  const dates = Array.from({ length: days }, (_, i) => addDays(today, i));
  const result: UpcomingReminder[] = [];
  for (const practice of data.practices) {
    if (practice.archived) continue;
    const slots = data.slots.filter((s) => s.practiceId === practice.id && s.enabled);
    const goal = goalOf(practice);
    for (const date of dates) {
      const dayEntries = data.entries.filter((e) => e.practiceId === practice.id && e.date === date);
      const isMet = progressOn(goal, date, dayEntries.map(entryOfRow)).met;
      for (const slot of slots) {
        if (isMet || answersSlot(dayEntries, slot.id)) continue;
        result.push({ at: resolveOccurrenceInstant(date, slot.minuteOfDay), name: practice.name });
      }
    }
  }
  return result.filter((r) => r.at > now).sort((a, b) => a.at - b.at);
};
