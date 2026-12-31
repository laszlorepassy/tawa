// The sittings whose practice was deleted while they ran or waited: kept under `tawa.sitting-unassigned` as a list, the
// format of SittingStore.unassigned (oldest first), so that they are not lost and the released app's list is read too.
// Until the owner says which practice a sitting belonged to, it waits here (see sitting.svelte.ts).
import { parseSittingValue } from './sitting-settings';
import type { SittingStorage } from './sitting-disk';
import type { Sitting } from './sitting-types';

export const UNASSIGNED_KEY = 'tawa.sitting-unassigned';

/** The waiting sittings, oldest first; anything stored that is not a sitting is left out, and no text gives none. */
export const loadUnassigned = (storage: SittingStorage): Sitting[] => {
  let json: string | null;
  try {
    json = storage.getItem(UNASSIGNED_KEY);
  } catch {
    return [];
  }
  if (json === null) return [];
  try {
    const value: unknown = JSON.parse(json);
    if (!Array.isArray(value)) return [];
    return value.map(parseSittingValue).filter((s): s is Sitting => s !== null);
  } catch {
    return [];
  }
};

/** Keeps the waiting sittings; none removes the key. `false` when the browser has no room for them. */
export const saveUnassigned = (storage: SittingStorage, sittings: readonly Sitting[]): boolean => {
  try {
    if (sittings.length === 0) storage.removeItem(UNASSIGNED_KEY);
    else storage.setItem(UNASSIGNED_KEY, JSON.stringify(sittings));
    return true;
  } catch {
    return false;
  }
};
