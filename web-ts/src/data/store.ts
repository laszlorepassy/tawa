// The whole of the data as rows (what a backup carries), read from and written to the database.
import type { Db } from './db';
import {
  allPractices,
  allSlots,
  deleteAllPractices,
  insertEntry,
  insertPractice,
  insertSlot,
  allEntries,
} from './queries';
import type { Data } from './rows';

/** Every practice, reminder time and entry, in the order they were written. */
export const loadData = (db: Db): Promise<Data> =>
  db.transaction(async (exec) => ({
    practices: await allPractices(exec),
    slots: await allSlots(exec),
    entries: await allEntries(exec),
  }));

/**
 * Replaces all the practices with [data], as `BackupImporter.replaceAll` does: all of it is written, or none. The ids
 * are new (the autoincrement goes on), and the slot ids of the entries follow the slots. The cascade removes what
 * belonged to the old practices; `sync_items` stay as they are.
 */
export const replaceData = (db: Db, data: Data): Promise<void> =>
  db.transaction(async (exec) => {
    await deleteAllPractices(exec);

    const practiceIds = new Map<number, number>();
    for (const practice of data.practices) {
      practiceIds.set(practice.id, await insertPractice(exec, { ...practice, id: 0 }));
    }
    const slotIds = new Map<number, number>();
    for (const slot of data.slots) {
      const practiceId = practiceIds.get(slot.practiceId);
      if (practiceId === undefined) throw new Error(`The slot ${slot.id} belongs to no practice of the data.`);
      slotIds.set(slot.id, await insertSlot(exec, { ...slot, id: 0, practiceId }));
    }
    for (const entry of data.entries) {
      const practiceId = practiceIds.get(entry.practiceId);
      if (practiceId === undefined) throw new Error(`An entry of ${entry.date} belongs to no practice of the data.`);
      // Negative ids (extras of their day), 0 (no slot) and ids without a slot stay as they are, as in Kotlin.
      const slotId = slotIds.get(entry.slotId) ?? entry.slotId;
      await insertEntry(exec, { ...entry, practiceId, slotId });
    }
  });
