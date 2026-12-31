// The copies of the data as it was before each import, kept in the browser's local storage under `tawa.copy.<name>`,
// as BrowserSafetyCopies.kt and SafetyCopies.kt do: the newest three are kept, and the oldest go first when there is
// no room for a new one.
import { backupTime } from '../../data/backup';

export const COPY_PREFIX = 'tawa.copy.';
/** How many copies are kept (KEPT_COPIES). */
export const KEPT_COPIES = 3;

/** The names of the copies, sorted; a name is the backup file's name, so the sort is by time. */
export const copyNames = (): string[] =>
  Object.keys(localStorage)
    .filter((key) => key.startsWith(COPY_PREFIX))
    .map((key) => key.slice(COPY_PREFIX.length))
    .sort();

/** The copies to delete once a new one is stored: the oldest past the newest [KEPT_COPIES]. */
export const copiesToRemove = (names: string[]): string[] => [...names].sort().slice(0, -KEPT_COPIES);

/** The copies to delete when there is no room, oldest first: all but the newest, which is the last good copy. */
export const copiesToRemoveForRoom = (names: string[]): string[] => [...names].sort().slice(0, -1);

const tryWrite = (name: string, text: string): boolean => {
  try {
    localStorage.setItem(COPY_PREFIX + name, text);
    return true;
  } catch {
    return false;
  }
};

/** Keeps [text] as the copy [name]. `false` if it could not be written, even after the old copies made room. */
export const keepCopy = (name: string, text: string): boolean => {
  if (!tryWrite(name, text)) {
    let stored = false;
    for (const old of copiesToRemoveForRoom(copyNames())) {
      localStorage.removeItem(COPY_PREFIX + old);
      if (tryWrite(name, text)) {
        stored = true;
        break;
      }
    }
    if (!stored) return false;
  }
  for (const old of copiesToRemove(copyNames())) localStorage.removeItem(COPY_PREFIX + old);
  return true;
};

export const readCopy = (name: string): string | null => localStorage.getItem(COPY_PREFIX + name);

/** The newest copy: its name, and when it was saved (`YYYY-MM-DDTHH:mm:ss`). */
export const latestCopy = (): { name: string; savedAt: string } | null => {
  for (const name of [...copyNames()].reverse()) {
    const savedAt = backupTime(name);
    if (savedAt !== null) return { name, savedAt };
  }
  return null;
};
