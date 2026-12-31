// Who is told when the data changes: the sync watches the tables and the prayers, so that it writes its journal and
// sends what is new (Sync.kt's `watch`). Called after each write that changed rows, and after each change of a setting
// the sync keeps.
const listeners = new Set<() => void>();

export const onDataChanged = (listener: () => void): (() => void) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};

export const notifyDataChanged = (): void => {
  for (const listener of listeners) listener();
};

/** The settings the sync keeps: the prayers, and the setups kept for single practices. */
export const isSyncedSetting = (key: string): boolean => key === 'sitting_practice_setups' || key.startsWith('sitting_text_');
