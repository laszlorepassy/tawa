// Replacing the practices with those of a backup: what the import of the page and the tests both do. Plain TypeScript,
// so that a test can run it; the page keeps the copy of the present data and the settings around it (backup-actions.ts).
import { type BackupFile, toData } from './backup';
import type { Db } from './db';
import { OCCURRENCE, replanAll, type Env } from './planner';
import { allOccurrences } from './queries';
import { replaceData } from './store';

/**
 * Replaces all the practices with the ones of [backup]. The reminders that were armed are cancelled first, and the
 * ones of the new data are planned after it.
 */
export const restoreBackup = async (db: Db, env: Env, backup: BackupFile): Promise<void> => {
  const armed = (await allOccurrences(db.exec)).filter((o) => o.state === OCCURRENCE.ARMED).map((o) => o.id);
  await replaceData(db, toData(backup));
  for (const id of armed) await env.alarms.cancel(id);
  try {
    await replanAll(db, env);
  } catch (failure) {
    // The data is already replaced; a failure to plan the reminders is logged and does not undo the import.
    console.error(failure);
  }
};
