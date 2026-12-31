import { isSyncedSetting, notifyDataChanged } from './change-hooks';
// The settings, in localStorage as the Kotlin web app keeps them (BrowserPreferences.kt): one JSON object under
// `tawa.settings`, each value as [type, value]. Keys this app does not know are kept as they are.
export const SETTINGS_KEY = 'tawa.settings';

type Value = string | number | boolean | string[];
type Stored = Record<string, [string, Value]>;

const readAll = (): Stored => {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(SETTINGS_KEY) ?? '{}');
    return typeof value === 'object' && value !== null ? (value as Stored) : {};
  } catch {
    return {};
  }
};

export const getString = (key: string): string | null => {
  const entry = readAll()[key];
  return entry?.[0] === 's' ? (entry[1] as string) : null;
};
export const getBoolean = (key: string): boolean | null => {
  const entry = readAll()[key];
  return entry?.[0] === 'b' ? (entry[1] as boolean) : null;
};
export const getInt = (key: string): number | null => {
  const entry = readAll()[key];
  return entry?.[0] === 'i' ? (entry[1] as number) : null;
};

let notSaved: () => void = () => {};

/** Told when a setting cannot be kept because the browser has no room for it, so that the page can say so. */
export const onSettingsNotSaved = (listener: () => void): void => {
  notSaved = listener;
};

const put = (key: string, entry: [string, Value] | null): void => {
  const all = readAll();
  if (isSyncedSetting(key)) queueMicrotask(notifyDataChanged);
  if (entry) all[key] = entry;
  else delete all[key];
  try {
    localStorage.setItem(SETTINGS_KEY, JSON.stringify(all));
  } catch {
    // No room in the browser: the setting stays as it was, and the owner is told.
    notSaved();
  }
};

/** `null` removes the setting. */
export const setString = (key: string, value: string | null): void => put(key, value === null ? null : ['s', value]);
export const setBoolean = (key: string, value: boolean | null): void => put(key, value === null ? null : ['b', value]);
export const setInt = (key: string, value: number | null): void => put(key, value === null ? null : ['i', value]);
