// The weekly backup of the browser, which has no folder: when a week has passed since the last backup, or since the owner
// put the question off, a notice offers to save one. It is saved only from its button: a browser may block a download
// that starts by itself. The keys are those of Kotlin's WeeklyBackupDownload.wasmJs.kt.
import { buildBackup, backupFileName, serialize } from '../../data/backup';
import { weeklyDownloadStep, type Settings } from '../../data/export';
import { loadData } from '../../data/store';
import { write, dbStatus } from '../../data/app-db.svelte';
import { readAllSettings } from '../settings/settings-store';
import { downloadText } from './download';

const SWITCH_KEY = 'tawa.weekly-backup';
const ATTEMPT_KEY = 'tawa.weekly-backup-attempt';
export const LAST_BACKUP_KEY = 'tawa.last-backup';
/** How often an open page checks whether a backup is due (BACKUP_CHECK_MILLIS). */
const CHECK_EVERY_MS = 10 * 60 * 1000;

/** Set while a backup is due; the page offers to save one. */
export const weeklyNotice = $state({ due: false });
/** "Not now": asked again in a week. */
export const putOffWeeklyBackup = (): void => {
  localStorage.setItem(ATTEMPT_KEY, String(Date.now()));
  weeklyNotice.due = false;
};

/** Whether the weekly download is on. It is on until it is turned off. */
export const weeklyBackupOn = (): boolean => localStorage.getItem(SWITCH_KEY) !== 'off';

export const setWeeklyBackupOn = (on: boolean): void => {
  if (on) localStorage.removeItem(SWITCH_KEY);
  else localStorage.setItem(SWITCH_KEY, 'off');
  if (!on) weeklyNotice.due = false;
};

const storedMillis = (key: string): number | null => {
  const stored = localStorage.getItem(key);
  const value = stored === null ? NaN : Number(stored);
  return Number.isFinite(value) ? value : null;
};

/** When a backup was last made by hand or tried by the weekly download, in epoch milliseconds. */
export const lastBackupMillis = (): number | null => {
  const times = [storedMillis(LAST_BACKUP_KEY), storedMillis(ATTEMPT_KEY)].filter((t): t is number => t !== null);
  return times.length === 0 ? null : Math.max(...times);
};

/** Records a backup made by hand. */
export const recordManualBackup = (nowMs: number): void => {
  localStorage.setItem(LAST_BACKUP_KEY, String(nowMs));
  weeklyNotice.due = false;
};

/** Offers a backup if it is due and the switch is on. Does nothing while the data is not open. */
export const checkWeeklyDownload = async (): Promise<void> => {
  if (dbStatus() !== 'ready' || !weeklyBackupOn()) return;
  await write(async (db) => {
    const now = Date.now();
    const data = await loadData(db);
    const step = weeklyDownloadStep(now, lastBackupMillis(), data.practices.length > 0);
    if (step === 'START_COUNT') localStorage.setItem(ATTEMPT_KEY, String(now));
    if (step === 'DOWNLOAD') weeklyNotice.due = true;
  });
};

/** The "Save" of the notice: downloads the backup file. */
export const saveWeeklyBackup = async (settings: () => Settings = readAllSettings): Promise<void> => {
  await write(async (db) => {
    const now = Date.now();
    const text = serialize(buildBackup(await loadData(db), settings(), now));
    if (downloadText(backupFileName(now), text, 'application/json')) recordManualBackup(now);
  });
};

let started = false;

/** Starts the checks: now, and then every ten minutes while the page is open. Once per page. */
export const startWeeklyChecks = (): void => {
  if (started) return;
  started = true;
  const check = () => void checkWeeklyDownload().catch(console.error);
  check();
  setInterval(check, CHECK_EVERY_MS);
};
