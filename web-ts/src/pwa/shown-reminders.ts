// The reminders that a notification has told, by the notification's tag, so that a tap on it can bring up the question.
// They are kept in the tab's sessionStorage: a quiet update reloads the page, and a tap after that must still find them.
export const SHOWN_KEY = 'tawa.reminders.shown';

/** The map from a notification's tag to what it told. Its entries are stored as JSON pairs. */
export const loadShown = <T>(storage: Pick<Storage, 'getItem'>, key: string = SHOWN_KEY): Map<string, T> => {
  try {
    const value: unknown = JSON.parse(storage.getItem(key) ?? '[]');
    if (!Array.isArray(value)) return new Map();
    const pairs = value.filter(
      (pair): pair is [string, T] => Array.isArray(pair) && pair.length === 2 && typeof pair[0] === 'string',
    );
    return new Map(pairs);
  } catch {
    return new Map();
  }
};

export const saveShown = <T>(storage: Pick<Storage, 'setItem'>, shown: Map<string, T>, key: string = SHOWN_KEY): void => {
  try {
    storage.setItem(key, JSON.stringify([...shown]));
  } catch {
    // No room in the browser: the shown reminders are only kept for this load of the page.
  }
};

/** What a tap on the notification with [tag] brings up: its own reminder, or else the latest one (a push of the closed app
 * has a tag of its own). */
export const pickShown = <T>(shown: Map<string, T>, tag: string): T | undefined => shown.get(tag) ?? [...shown.values()].at(-1);
