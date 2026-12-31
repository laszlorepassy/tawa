// Port of OpenPracticeItem.kt: the names of the practice of the open sittings in the sync, one after the other. Each
// device of an earlier version made it by itself, and a shared name tells that it is the same one.
import type { Exec } from '../data/db';
import { allPractices, findPracticeSyncItem, type SyncItemRow } from '../data/queries';

const nameAt = (n: number): string => (n === 1 ? 'open-practice' : `open-practice-${n}`);

/** The row of the practice of the open sittings here, whichever device made it; `null` if none is left. */
export const findOpenPracticeRow = async (exec: Exec): Promise<number | null> => {
  for (let n = 1; ; n++) {
    const item = await findPracticeSyncItem(exec, nameAt(n));
    if (item === null) return null;
    const row = (await followed(exec, item)).localId;
    if (row !== null && (await allPractices(exec)).some((p) => p.id === row)) return row;
  }
};

/** The item at the end of the aliases of [item]; a circle of them stops where it began. */
const followed = async (exec: Exec, item: SyncItemRow): Promise<SyncItemRow> => {
  let last = item;
  const seen = new Set<string>([item.practice]);
  for (;;) {
    const next = last.aliasOf !== null && !seen.has(last.aliasOf) ? last.aliasOf : null;
    if (next === null) return last;
    seen.add(next);
    const found = await findPracticeSyncItem(exec, next);
    if (found === null) return last;
    last = found;
  }
};
