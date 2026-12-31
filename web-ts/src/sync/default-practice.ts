// Port of DefaultPracticeItem.kt: the name of the default practice in the sync. Each device adds that practice by
// itself, so with a name of their own they would not know that it is the same one.
import type { Exec } from '../data/db';
import { allEntries, allPractices, allSlots, allSyncItems, deleteAllSyncItems, saveSyncItems, type SyncItemRow } from '../data/queries';
import { practiceKey, type SyncKey } from './items';
import { contentOfRow } from './item-rows';
import { sameContent } from './journal';
import { practiceContentOf } from './sync-rows';

/** The key of the default practice, on every device. */
export const DEFAULT_PRACTICE: SyncKey = practiceKey('default-practice');

const isDefault = (row: SyncItemRow): boolean =>
  row.kind === DEFAULT_PRACTICE.kind && row.practice === DEFAULT_PRACTICE.practice && row.uid === DEFAULT_PRACTICE.uid;

/**
 * Forgets everything the other devices were told, except of the default practice while it is as the app made it, or
 * once it was deleted. One in use is like any other practice then: it can no longer be lost to such a deletion.
 */
export const forgetItems = async (exec: Exec): Promise<void> => {
  const found = (await allSyncItems(exec)).find(isDefault);
  const kept = found ? await stillDefault(exec, found) : null;
  await deleteAllSyncItems(exec);
  if (kept) await saveSyncItems(exec, [kept]);
};

const stillDefault = async (exec: Exec, item: SyncItemRow): Promise<SyncItemRow | null> => {
  if (item.aliasOf !== null) return null;
  const row = (await allPractices(exec)).find((p) => p.id === item.localId);
  if (item.content === null || row === undefined) return { ...item, content: null, localId: null };
  const isUsed =
    (await allSlots(exec)).some((s) => s.practiceId === row.id) || (await allEntries(exec)).some((e) => e.practiceId === row.id);
  if (item.atEpochMs === 0 && sameContent(contentOfRow(item), practiceContentOf(row)) && !isUsed) return item;
  return null;
};

