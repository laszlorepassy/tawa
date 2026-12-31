// Port of PrayerItems.kt and of the prayer part of SittingSettingsStore.kt: which of the texts a sitting begins and
// ends with is shown, by scope, and the owner's wording of them. Only these are synced; the rest of the sitting settings
// stay on the device. The settings are read and written through `PrayerStorage`, the same keys as the Kotlin app.
import type { PracticeRow } from '../data/rows';
import type { SetupChoices, SittingText } from '../ui/sitting/sitting-types';
import { parseOwnSetups } from '../ui/sitting/sitting-settings';
import { type PrayerContent, type SyncItem, type SyncKey, type SyncState, keyId, practiceKey } from './items';
import { setupKeyOf } from './instants';
import { ofKind, get } from './merge';

/** The scope of the general setup; any other scope is a setup key or `free`. */
export const GENERAL_SCOPE = '';
export const FREE_SETUP_KEY = 'free';
const WORDING = 'wording/';
const FREE = 'free/';

export const SITTING_TEXTS: SittingText[] = ['OPENING', 'DEDICATION'];

/** Whether [text] is shown at the start or the end of a sitting of [scope]. */
export interface PrayerSwitch {
  scope: string;
  text: SittingText;
  isShown: boolean;
}

/** What was chosen of the prayers: the switches, and the owner's wording of the texts. */
export interface Prayers {
  switches: PrayerSwitch[];
  wordings: Partial<Record<SittingText, string>>;
}

export const NO_PRAYERS: Prayers = { switches: [], wordings: {} };

/** The settings the prayers are kept in, as the Kotlin app keeps them. */
export interface PrayerStorage {
  getBoolean(key: string): boolean | null;
  getString(key: string): string | null;
  setBoolean(key: string, value: boolean | null): void;
  setString(key: string, value: string | null): void;
}

const shownKey = (text: SittingText): string => `sitting_text_${text.toLowerCase()}`;
const wordingKey = (text: SittingText): string => `sitting_text_${text.toLowerCase()}_own`;
const PRACTICE_SETUPS_KEY = 'sitting_practice_setups';

/** The prayer items of [prayers]: by name, the practice they are of, and the text. */
export const prayerItems = (
  prayers: Prayers,
  practices: PracticeRow[],
  names: Map<number, string>,
): Map<string, { key: SyncKey; content: PrayerContent }> => {
  const byScope = new Map<string, string>();
  for (const row of practices) {
    const name = names.get(row.id);
    if (name !== undefined) byScope.set(setupKeyOf(row.createdAt), name);
  }
  const result = new Map<string, { key: SyncKey; content: PrayerContent }>();
  const put = (key: SyncKey, content: PrayerContent) => result.set(keyId(key), { key, content });
  for (const { scope, text, isShown } of prayers.switches) {
    let key: SyncKey | null;
    if (scope === GENERAL_SCOPE) key = { kind: 'PRAYER', practice: '', uid: text };
    else if (scope === FREE_SETUP_KEY) key = { kind: 'PRAYER', practice: '', uid: FREE + text };
    else {
      // What is left of a practice deleted since is nobody's.
      const name = byScope.get(scope);
      key = name === undefined ? null : { kind: 'PRAYER', practice: name, uid: text };
    }
    if (key) put(key, { type: 'prayer', isShown, wording: null });
  }
  for (const text of SITTING_TEXTS) {
    const own = prayers.wordings[text];
    if (own !== undefined) put({ kind: 'PRAYER', practice: '', uid: WORDING + text }, { type: 'prayer', isShown: null, wording: own });
  }
  return result;
};

/** The prayers as [state] has them. A later version may know of more texts, which are not read. */
export const prayersOf = (state: SyncState): Prayers => {
  const shown = new Map<string, PrayerSwitch>();
  const wordings: Partial<Record<SittingText, string>> = {};
  for (const item of ofKind(state, 'PRAYER')) {
    const content = item.content;
    if (!content || content.type !== 'prayer') continue;
    const uid = item.key.uid;
    // `substringAfter('/')`: the whole uid when it has no slash.
    const tail = uid.includes('/') ? uid.slice(uid.indexOf('/') + 1) : uid;
    const text = SITTING_TEXTS.find((t) => t === tail);
    if (text === undefined) continue;
    let scope: string | undefined;
    if (item.key.practice !== '') {
      const row = get(state, practiceKey(item.key.practice));
      const createdAt = row?.content && row.content.type === 'practice' ? row.content.createdAt : undefined;
      scope = createdAt === undefined ? undefined : setupKeyOf(createdAt);
    } else if (uid.startsWith(FREE)) {
      scope = FREE_SETUP_KEY;
    } else {
      scope = GENERAL_SCOPE;
    }
    if (scope === undefined) continue;
    if (content.wording != null) wordings[text] = content.wording;
    if (content.isShown != null) shown.set(JSON.stringify([scope, text]), { scope, text, isShown: content.isShown });
  }
  return { switches: [...shown.values()], wordings };
};

/** What [choices] says of [text]; `undefined` when it says nothing. */
const shownIn = (choices: SetupChoices | undefined, text: SittingText): boolean | undefined =>
  (text === 'OPENING' ? choices?.opening : choices?.dedication) ?? undefined;

/** The setups kept for single practices and the free timer, as the settings keep them (JSON). */
const readOwn = (storage: PrayerStorage): Record<string, SetupChoices> => parseOwnSetups(storage.getString(PRACTICE_SETUPS_KEY));

/** Reads the prayers of this device. */
export const readPrayers = (storage: PrayerStorage): Prayers => {
  const general: PrayerSwitch[] = [];
  for (const text of SITTING_TEXTS) {
    const value = storage.getBoolean(shownKeyOf(text));
    if (value !== null) general.push({ scope: GENERAL_SCOPE, text, isShown: value });
  }
  const own: PrayerSwitch[] = [];
  for (const [scope, choices] of Object.entries(readOwn(storage))) {
    for (const text of SITTING_TEXTS) {
      const shown = shownIn(choices, text);
      if (shown !== undefined) own.push({ scope, text, isShown: shown });
    }
  }
  const wordings: Partial<Record<SittingText, string>> = {};
  for (const text of SITTING_TEXTS) {
    const value = storage.getString(wordingKeyOf(text));
    if (value !== null) wordings[text] = value;
  }
  return { switches: [...general, ...own], wordings };
};

const shownKeyOf = shownKey;
const wordingKeyOf = wordingKey;

/** Makes the prayers those of [after], as another device has them: only what changed is written. */
export const writePrayers = (storage: PrayerStorage, after: Prayers): void => {
  const before = readPrayers(storage);
  if (sameSwitches(before, after) && sameWordings(before, after)) return;
  const own = readOwn(storage);
  const placeOf = (p: PrayerSwitch) => JSON.stringify([p.scope, p.text]);
  const beforeMap = new Map(before.switches.map((p) => [placeOf(p), p.isShown]));
  const afterMap = new Map(after.switches.map((p) => [placeOf(p), p.isShown]));
  const places = new Map<string, { scope: string; text: SittingText }>();
  for (const p of [...before.switches, ...after.switches]) places.set(placeOf(p), { scope: p.scope, text: p.text });
  for (const [id, { scope, text }] of places) {
    const isShown = afterMap.get(id);
    if (isShown === beforeMap.get(id)) continue;
    if (scope !== GENERAL_SCOPE) {
      const choices = { ...(own[scope] ?? {}) };
      if (text === 'OPENING') choices.opening = isShown;
      else choices.dedication = isShown;
      own[scope] = choices;
    } else {
      storage.setBoolean(shownKeyOf(text), isShown ?? null);
    }
  }
  if (Object.keys(own).length > 0) storage.setString(PRACTICE_SETUPS_KEY, JSON.stringify(own));
  for (const text of SITTING_TEXTS) storage.setString(wordingKeyOf(text), after.wordings[text] ?? null);
};

/** What is kept at [from] goes to [to], where what is there already is kept. */
export const moveSetup = (storage: PrayerStorage, from: string, to: string): void => {
  const own = readOwn(storage);
  const moved = own[from];
  if (moved === undefined) return;
  const { [from]: _gone, ...rest } = own;
  storage.setString(PRACTICE_SETUPS_KEY, JSON.stringify({ ...rest, [to]: own[to] ?? moved }));
};

const sameSwitches = (a: Prayers, b: Prayers): boolean => {
  const norm = (p: Prayers) => JSON.stringify(p.switches.map((s) => [s.scope, s.text, s.isShown]).sort());
  return norm(a) === norm(b);
};
const sameWordings = (a: Prayers, b: Prayers): boolean =>
  SITTING_TEXTS.every((t) => a.wordings[t] === b.wordings[t]);

/**
 * Sets whether the opening and the dedication are shown for a sitting of [scope] (`GENERAL_SCOPE` for the general one,
 * a setup key for a practice): what the settings screen does. A text that is `undefined` is left as it was, `null`
 * takes its choice away.
 */
export const setPrayerChoices = (
  storage: PrayerStorage,
  scope: string,
  choices: { opening?: boolean | null; dedication?: boolean | null },
): void => {
  const before = readPrayers(storage);
  const sameText = (p: PrayerSwitch, text: SittingText) => p.scope === scope && p.text === text;
  let switches = before.switches;
  for (const text of SITTING_TEXTS) {
    const value = text === 'OPENING' ? choices.opening : choices.dedication;
    if (value === undefined) continue;
    switches = switches.filter((p) => !sameText(p, text));
    if (value !== null) switches = [...switches, { scope, text, isShown: value }];
  }
  writePrayers(storage, { ...before, switches });
};

/** Sets the owner's own wording of [text], or takes it away (`null`): what the settings screen does. */
export const setPrayerWording = (storage: PrayerStorage, text: SittingText, wording: string | null): void => {
  const before = readPrayers(storage);
  const wordings = { ...before.wordings };
  if (wording === null) delete wordings[text];
  else wordings[text] = wording;
  writePrayers(storage, { ...before, wordings });
};
