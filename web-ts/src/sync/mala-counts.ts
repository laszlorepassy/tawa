// Port of MalaCounts.kt: what the counts of the malas come to, and how a day below nothing is settled.
import { type SyncKey, type SyncState, dayKey, daySourceOf, offsetKey } from './items';
import { amountOf, get, malaDays as malaDaysOf, ofKind, put } from './merge';

/** In `DAY`, what several devices took away from a day beyond what it had. */
export const MISSING = 'missing';

/** What the practice's `malaOffset` shows: the starting total, less what was missing. */
export const shownOffset = (state: SyncState, practice: string): number => {
  const offset = get(state, offsetKey(practice));
  return (offset ? amountOf(offset) : 0) - missingMalas(state, practice);
};

/** The malas taken back from a day beyond what it had, on several devices. */
export const missingMalas = (state: SyncState, practice: string): number =>
  ofKind(state, 'DAY', practice)
    .filter((it) => daySourceOf(it.key) === MISSING)
    .reduce((sum, it) => sum + amountOf(it), 0);

/** The malas of each day, by `[practice, date]` in JSON (see `malaDays` in merge.ts). */
export const malaDays = malaDaysOf;

/**
 * Lets no day have less than nothing. It follows from the counts alone, so it does not matter that every device does
 * it. The missing malas of a day are kept in an item of their own, which only grows.
 */
export const settleMalas = (state: SyncState): SyncState => {
  const result: SyncState = new Map(state);
  for (const [id, malas] of malaDaysOf(result)) {
    if (malas >= 0) continue;
    const [practice, date] = JSON.parse(id) as [string, string];
    const key: SyncKey = dayKey(practice, date, MISSING);
    const known = get(result, key);
    const missing = (known ? amountOf(known) : 0) - malas;
    // It only grows, so the largest is the latest.
    put(result, { key, at: missing, content: { type: 'amount', amount: missing }, aliasOf: null });
  }
  return result;
};
