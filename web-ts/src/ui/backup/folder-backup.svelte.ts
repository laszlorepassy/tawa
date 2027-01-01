// The daily backup of a computer: into a folder the user picks once, which may be one that Drive, OneDrive or Dropbox
// keeps in step. While the app is open it writes one file a day, and rewrites it when the data changed. Only where the
// browser can keep a folder (Chrome and Edge on a computer); a phone has no lasting access to one.
import { BackupError, buildBackup, parseAndValidate, serialize } from '../../data/backup';
import { loadData } from '../../data/store';
import { dbStatus, write } from '../../data/app-db.svelte';
import { readAllSettings } from '../settings/settings-store';
import { dailyFileName, filesToRemove } from './folder-rules';
import { recordManualBackup } from './weekly-download.svelte';
import { settleAttempt } from '../../pwa/permission-rules';
import { showMessage } from '../snackbar.svelte';
import { t } from '../i18n.svelte';

type Access = { mode: 'readwrite' };
/** What the DOM types leave out of a folder handle. */
type Folder = FileSystemDirectoryHandle & {
  queryPermission(access: Access): Promise<PermissionState>;
  requestPermission(access: Access): Promise<PermissionState>;
  keys(): AsyncIterable<string>;
};
type Picker = (options: { id: string; mode: 'readwrite' }) => Promise<Folder>;

const DB_NAME = 'tawa-backup-folder';
const STORE = 'folder';
const SAVED_KEY = 'tawa.folder-backup-saved';
const CHECK_EVERY_MS = 10 * 60 * 1000;

const picker = (): Picker | undefined => (window as unknown as { showDirectoryPicker?: Picker }).showDirectoryPicker;

export const folderBackupSupported = (): boolean => picker() !== undefined && !/Android/i.test(navigator.userAgent);

export const folderBackup = $state({
  /** The name of the chosen folder, `null` while none is chosen. */
  name: null as string | null,
  /** When the last file was written, in epoch milliseconds. */
  savedAt: Number(localStorage.getItem(SAVED_KEY)) || (null as number | null),
  /** The browser wants a click before it lets the folder be written again. */
  needsPermission: false,
  /** "Not now" was chosen on the dialog for this visit. Kept here: the dialog is shown again after a sitting. */
  putOff: false,
  failed: false,
});

export const putOffFolder = (): void => {
  folderBackup.putOff = true;
};

const request = <T>(run: (store: IDBObjectStore) => IDBRequest<T>): Promise<T> =>
  new Promise((resolve, reject) => {
    const open = indexedDB.open(DB_NAME, 1);
    open.onupgradeneeded = () => open.result.createObjectStore(STORE);
    open.onerror = () => reject(open.error);
    open.onsuccess = () => {
      const transaction = open.result.transaction(STORE, 'readwrite');
      const result = run(transaction.objectStore(STORE));
      transaction.oncomplete = () => {
        open.result.close();
        resolve(result.result);
      };
      transaction.onerror = () => {
        open.result.close();
        reject(transaction.error);
      };
    };
  });

let folder: Folder | null = null;
// The data of the last file written by this page, so that an unchanged one is not written again.
let written: string | null = null;

/** Writes today's file, if a folder is chosen and there is something to keep. An empty app replaces no backup. */
const save = async (): Promise<void> => {
  if (!folder || dbStatus() !== 'ready') return;
  if ((await folder.queryPermission({ mode: 'readwrite' })) !== 'granted') {
    folderBackup.needsPermission = true;
    return;
  }
  folderBackup.needsPermission = false;
  const now = new Date();
  const name = dailyFileName(now);
  const { data, text } = await write(async (db) => {
    const loaded = await loadData(db);
    const settings = readAllSettings();
    return {
      data: loaded.practices.length === 0 ? null : JSON.stringify([name, loaded, settings]),
      text: serialize(buildBackup(loaded, settings, now.getTime())),
    };
  });
  if (data === null || data === written) return;
  // A file that could not be read back is not worth writing over a good one.
  try {
    parseAndValidate(text);
  } catch (failure) {
    throw failure instanceof BackupError ? new Error(`Backup refused: ${failure.failure.kind}`) : failure;
  }
  const file = await (await folder.getFileHandle(name, { create: true })).createWritable();
  await file.write(text);
  await file.close();
  written = data;
  folderBackup.failed = false;
  folderBackup.savedAt = now.getTime();
  localStorage.setItem(SAVED_KEY, String(now.getTime()));
  recordManualBackup(now.getTime());
  const names: string[] = [];
  for await (const entry of folder.keys()) names.push(entry);
  for (const old of filesToRemove(names)) await folder.removeEntry(old);
};

let running: Promise<void> = Promise.resolve();
/** One save at a time; a failure is shown on the backup screen. */
const check = (): Promise<void> =>
  (running = running.then(save).catch((failure) => {
    console.error(failure);
    folderBackup.failed = true;
  }));

/** Asks for the folder, straight from a click, and saves into it at once. */
export const chooseFolder = async (): Promise<void> => {
  const pick = picker();
  if (!pick) return;
  let chosen: Folder;
  try {
    chosen = await pick({ id: 'tawa-backup', mode: 'readwrite' });
  } catch {
    return; // The picker was closed.
  }
  folder = chosen;
  written = null;
  folderBackup.name = chosen.name;
  folderBackup.failed = false;
  await request((store) => store.put(chosen, STORE));
  await check();
};

/**
 * The click that the browser wants before the folder may be written again. Whatever the answer, the dialog is put off for
 * this visit; a refusal is told.
 */
export const allowFolder = (): Promise<void> =>
  settleAttempt(
    async () => {
      if (!folder || (await folder.requestPermission({ mode: 'readwrite' })) !== 'granted') return false;
      await check();
      return true;
    },
    { putOff: putOffFolder, failed: () => showMessage(t('web_folder_refused')) },
  ).then(() => undefined);

/** Ends the daily backup; the files already written stay. */
export const forgetFolder = async (): Promise<void> => {
  folder = null;
  written = null;
  Object.assign(folderBackup, { name: null, savedAt: null, needsPermission: false, failed: false });
  localStorage.removeItem(SAVED_KEY);
  await request((store) => store.delete(STORE));
};

let started = false;

/** Reads the chosen folder, then saves now, every ten minutes, and when the app is put aside. Once per page. */
export const startFolderBackups = (): void => {
  if (started || !folderBackupSupported()) return;
  started = true;
  void request<Folder | undefined>((store) => store.get(STORE))
    .then((stored) => {
      if (!stored) return;
      folder = stored;
      folderBackup.name = stored.name;
      return check();
    })
    .catch(console.error);
  setInterval(() => void check(), CHECK_EVERY_MS);
  document.addEventListener('visibilitychange', () => void check());
};
