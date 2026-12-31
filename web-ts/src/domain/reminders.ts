import type { Entry, Instant, LocalDate } from './model';

/**
 * The moment a reminder time of [date] rings, in the browser's local zone. A time in a daylight-saving gap rings
 * an hour later; one in the repeated hour rings at its first occurrence.
 */
export const resolveOccurrenceInstant = (date: LocalDate, minuteOfDay: number): Instant => {
  const [y = 0, m = 1, d = 1] = date.split('-').map(Number);
  return new Date(y, m - 1, d, Math.floor(minuteOfDay / 60), minuteOfDay % 60).getTime();
};

/** Reminders closer together than this get one push, at the last of them: it spares the relay. */
const PUSH_GROUP_MS = 5 * 60_000;

/** The times a relay is to push at, of the [times] of the reminders, the earliest first. */
export const pushTimes = (times: Instant[]): Instant[] => {
  const result: Instant[] = [];
  let first: Instant | null = null;
  for (const t of times) {
    if (first !== null && t - first <= PUSH_GROUP_MS) {
      result[result.length - 1] = t;
    } else {
      first = t;
      result.push(t);
    }
  }
  return result;
};

/**
 * Whether one of these entries of a practice's day settles the reminder time [slotId]: under its own id, or with no
 * slot (`null` here, the `NO_SLOT` of the Kotlin entity). `MISSED` can still be corrected, so it does not settle one.
 */
export const answerSlot = (entries: Entry[], slotId: number): boolean =>
  entries.some(
    (e) =>
      (e.status === 'COMPLETED' || e.status === 'SKIPPED') && (e.slotId === slotId || e.slotId === null),
  );
