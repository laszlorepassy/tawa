// The one Sync of the page and what the sync screens do with it. It is made when the database is ready, and it runs while
// the page is visible (WebSync.kt), so that the pairings of the released app go on without any action of the user.
import { createAppSync } from '../../sync/app-sync';
import { keepSyncWhileVisible } from '../../sync/page-sync';
import { bindSync } from '../../sync/sync-status.svelte';
import type { Exchange, Sync } from '../../sync/sync';
import type { JoinResult } from '../../sync/sync-types';
import { openedDb, write } from '../../data/app-db.svelte';
import { env } from '../env';
import { t, type TextKey } from '../i18n.svelte';
import { showMessage } from '../snackbar.svelte';
import { JOIN_TEXT } from './sync-texts';

let sync: Sync | null = null;

/** Makes the sync once the database is open, and keeps it running while the page is visible. Does nothing twice. */
export const startSync = (): void => {
  if (sync) return;
  const db = openedDb();
  if (!db) return;
  sync = createAppSync({ db, write, env });
  bindSync(sync);
  keepSyncWhileVisible(sync);
};

const current = (): Sync => {
  if (!sync) throw new Error('The sync has not started');
  return sync;
};

/** The outcome of the last "Sync now". */
export interface SyncNowOutcome {
  key: TextKey;
  failed: boolean;
}

const OUTCOMES: Record<Exchange, SyncNowOutcome> = {
  DONE: { key: 'web_sync_done', failed: false },
  FAILED: { key: 'web_sync_failed', failed: true },
  OTHER_VERSION: { key: 'sync_log_other_version', failed: true },
};

const syncNowState = $state({ running: false, outcome: null as SyncNowOutcome | null });

/** What the "Sync now" button shows. */
export const syncNowView = {
  get running(): boolean {
    return syncNowState.running;
  },
  get outcome(): SyncNowOutcome | null {
    return syncNowState.outcome;
  },
};

/** One exchange with the relay and the devices that are there, now. */
export const syncNow = async (): Promise<void> => {
  if (syncNowState.running || !sync) return;
  syncNowState.running = true;
  syncNowState.outcome = null;
  try {
    const result = await sync.once();
    syncNowState.outcome = result ? OUTCOMES[result] : null;
  } catch (failure) {
    console.error(failure);
    syncNowState.outcome = OUTCOMES.FAILED;
  } finally {
    syncNowState.running = false;
  }
};

/** Makes a code for the other device to join with. */
export const offerCode = (): void => {
  current()
    .offer()
    .catch((failure: unknown) => {
      console.error(failure);
      showMessage(t('web_change_failed'));
    });
};

/** Takes back a code nobody has taken. */
export const withdrawCode = (): void => current().withdraw();

/** Empties the sync log. */
export const clearLog = (): void => current().log.clear();

/** Takes this device out of the sync. What it has stays on it. */
export const unpairDevice = (): void => current().unpair();

/** Joins the device that shows [code], and says so. `null` when the join failed; the reason is in the log. */
export const joinWithCode = async (code: string): Promise<JoinResult | null> => {
  try {
    const result = await current().accept(code.trim());
    showMessage(t(JOIN_TEXT[result]));
    return result;
  } catch (failure) {
    console.error(failure);
    showMessage(t('web_change_failed'));
    return null;
  }
};
