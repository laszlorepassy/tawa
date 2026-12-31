// The weekly backup of the browser, which has no folder: when a week has passed since the last backup made by hand, or
// tried by this, the backup file is downloaded. The browser may block the download; the page says so (Kotlin's
// WeeklyBackupDownload.wasmJs.kt keeps the same keys).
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

/** Set when a download was started by itself; the page says so until it is dismissed. */
export const weeklyNotice = $state({ downloaded: false });
export const dismissWeeklyNotice = (): void => {
  weeklyNotice.downloaded = false;
};

/** Whether the weekly download is on. It is on until it is turned off. */
export const weeklyBackupOn = (): boolean => localStorage.getItem(SWITCH_KEY) !== 'off';

export const setWeeklyBackupOn = (on: boolean): void => {
  if (on) localStorage.removeItem(SWITCH_KEY);
  else localStorage.setItem(SWITCH_KEY, 'off');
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
export const recordManualBackup = (nowMs: number): void => localStorage.setItem(LAST_BACKUP_KEY, String(nowMs));

/** Downloads the backup if it is due and the switch is on. Does nothing while the data is not open. */
export const checkWeeklyDownload = async (settings: () => Settings = readAllSettings): Promise<void> => {
  if (dbStatus() !== 'ready' || !weeklyBackupOn()) return;
  await write(async (db) => {
    const now = Date.now();
    const data = await loadData(db);
    const step = weeklyDownloadStep(now, lastBackupMillis(), data.practices.length > 0);
    if (step === 'WAIT') return;
    localStorage.setItem(ATTEMPT_KEY, String(now));
    if (step === 'START_COUNT') return;
    const text = serialize(buildBackup(data, settings(), now));
    if (downloadText(backupFileName(now), text, 'application/json')) weeklyNotice.downloaded = true;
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
