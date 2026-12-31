// Port of SyncItem.kt, with the JSON of SYNC_JSON (kotlinx.serialization, ignoreUnknownKeys, encodeDefaults off):
// null and default values are left out, the other fields come in declaration order, and "type" comes first in content.

/** In the order of the enum: that is the order of the fingerprint. */
export const SYNC_KINDS = [
  'PRACTICE',
  'OFFSET',
  'ORIGIN',
  'SLOT',
  'DAY',
  'ANSWER',
  'EXTRA',
  'PRAYER',
] as const;
export type SyncKind = (typeof SYNC_KINDS)[number];

/** The name of a thing on every device. `practice` is that of the practice it is, or belongs to. */
export interface SyncKey {
  kind: SyncKind;
  practice: string;
  uid: string;
}

export interface PracticeContent {
  type: 'practice';
  name: string;
  colorArgb: number;
  notes: string | null;
  archived: boolean;
  archivedAt: string | null;
  createdAt: string;
  timerMinutes: number;
  practiceType: string;
  dailyGoal: number;
  mantraOrder: number | null;
  mantraGoal: number | null;
  weeklyGoal: number | null;
}

/** Of `OFFSET` and `DAY`. */
export interface AmountContent {
  type: 'amount';
  amount: number;
}

export interface SlotContent {
  type: 'slot';
  minuteOfDay: number;
  enabled: boolean;
  timerMinutes: number | null;
}

export interface EntryContent {
  type: 'entry';
  date: string;
  status: string;
  value: number | null;
  answeredAt: string;
  source: string;
  minutes: number | null;
  minuteOfDay: number | null;
  note: string | null;
}

/** Of `PRAYER`: one of the two. */
export interface PrayerContent {
  type: 'prayer';
  isShown: boolean | null;
  wording: string | null;
}

export type SyncContent = PracticeContent | AmountContent | SlotContent | EntryContent | PrayerContent;

/** The last known content of a thing, `null` when it is gone, and since when. */
export interface SyncItem {
  key: SyncKey;
  at: number;
  content: SyncContent | null;
  aliasOf: string | null;
}

/** Everything one device knows, by [keyId]. */
export type SyncState = Map<string, SyncItem>;

export const keyId = (key: SyncKey): string => JSON.stringify([key.kind, key.practice, key.uid]);

export const practiceKey = (practice: string): SyncKey => ({ kind: 'PRACTICE', practice, uid: '' });
export const offsetKey = (practice: string): SyncKey => ({ kind: 'OFFSET', practice, uid: '' });
export const originKey = (practice: string, device: string): SyncKey => ({ kind: 'ORIGIN', practice, uid: device });
export const dayKey = (practice: string, date: string, source: string): SyncKey => ({
  kind: 'DAY',
  practice,
  uid: `${date}/${source}`,
});
export const answerKey = (practice: string, date: string, slot: string): SyncKey => ({
  kind: 'ANSWER',
  practice,
  uid: `${date}/${slot}`,
});
/** The same act has the same name wherever it is found, such as in a copy made with a backup. */
export const extraKey = (practice: string, entry: EntryContent, ordinal = 0): SyncKey => ({
  kind: 'EXTRA',
  practice,
  uid: `${entry.date}/${entry.answeredAt}/${ordinal}`,
});
/** What an answer becomes when its reminder time is deleted. */
export const formerAnswerKey = (answer: SyncKey): SyncKey => ({ kind: 'EXTRA', practice: answer.practice, uid: `slot/${answer.uid}` });

/** The reminder time's name when an answer has no reminder time. */
export const NO_SLOT_UID = '0';

/** Before the first `/` of the uid, or all of it. */
const before = (text: string): string => (text.includes('/') ? text.slice(0, text.indexOf('/')) : text);
/** After the first `/` of the uid, or all of it. */
const after = (text: string): string => (text.includes('/') ? text.slice(text.indexOf('/') + 1) : text);

/** The date of a `DAY`. */
export const dayOf = (key: SyncKey): string => before(key.uid);
/** Whose count a `DAY` is. */
export const daySourceOf = (key: SyncKey): string => after(key.uid);
/** The reminder time of an `ANSWER`. */
export const answeredSlotOf = (key: SyncKey): string => after(key.uid);

/** The item as it stands after its thing was removed. */
export const removedItem = (item: SyncItem, aliasOf: string | null = null): SyncItem => ({
  ...item,
  at: item.at + 1,
  content: null,
  aliasOf,
});

/** The item with another content, which has to win over the one before on every device. */
export const changedItem = (item: SyncItem, content: SyncContent | null, now = 0): SyncItem => ({
  ...item,
  at: Math.max(now, item.at + 1),
  content,
});

type Json = Record<string, unknown>;

/** Leaves out the fields that are null, as kotlinx leaves out the defaults. */
const compact = (fields: [string, unknown][]): Json => {
  const out: Json = {};
  for (const [name, value] of fields) if (value !== null && value !== undefined) out[name] = value;
  return out;
};

const encodeKey = (key: SyncKey): Json =>
  compact([
    ['kind', key.kind],
    ['practice', key.practice],
    ['uid', key.uid || null],
  ]);

export const encodeContent = (c: SyncContent): Json => {
  switch (c.type) {
    case 'practice':
      return compact([
        ['type', c.type],
        ['name', c.name],
        ['colorArgb', c.colorArgb],
        ['notes', c.notes],
        ['archived', c.archived || null],
        ['archivedAt', c.archivedAt],
        ['createdAt', c.createdAt],
        ['timerMinutes', c.timerMinutes],
        ['practiceType', c.practiceType],
        ['dailyGoal', c.dailyGoal],
        ['mantraOrder', c.mantraOrder],
        ['mantraGoal', c.mantraGoal],
        ['weeklyGoal', c.weeklyGoal],
      ]);
    case 'amount':
      return compact([
        ['type', c.type],
        ['amount', c.amount],
      ]);
    case 'slot':
      return compact([
        ['type', c.type],
        ['minuteOfDay', c.minuteOfDay],
        ['enabled', c.enabled],
        ['timerMinutes', c.timerMinutes],
      ]);
    case 'entry':
      return compact([
        ['type', c.type],
        ['date', c.date],
        ['status', c.status],
        ['value', c.value],
        ['answeredAt', c.answeredAt],
        ['source', c.source],
        ['minutes', c.minutes],
        ['minuteOfDay', c.minuteOfDay],
        ['note', c.note],
      ]);
    case 'prayer':
      return compact([
        ['type', c.type],
        ['isShown', c.isShown],
        ['wording', c.wording],
      ]);
  }
};

/** The JSON of an item, as the released apps write it. */
export const encodeItem = (item: SyncItem): Json =>
  compact([
    ['key', encodeKey(item.key)],
    ['at', item.at],
    ['content', item.content && encodeContent(item.content)],
    ['aliasOf', item.aliasOf],
  ]);

// ---- Reading. Anything else than what the released apps write is an error, as in kotlinx.

const fail = (what: string): never => {
  throw new Error(`Bad sync data: ${what}`);
};

const isObject = (v: unknown): v is Json => typeof v === 'object' && v !== null && !Array.isArray(v);
const isText = (v: unknown): v is string => typeof v === 'string';
const isBool = (v: unknown): v is boolean => typeof v === 'boolean';
const isKind = (v: unknown): v is SyncKind => isText(v) && (SYNC_KINDS as readonly string[]).includes(v);
const isInt = (v: unknown): v is number =>
  typeof v === 'number' && Number.isInteger(v) && v >= -(2 ** 31) && v < 2 ** 31;
const isLong = (v: unknown): v is number => typeof v === 'number' && Number.isSafeInteger(v);

const obj = (v: unknown, what: string): Json => (isObject(v) ? v : fail(what));

const req = <T>(o: Json, name: string, is: (v: unknown) => v is T): T => {
  const v = o[name];
  return is(v) ? v : fail(name);
};

const opt = <T>(o: Json, name: string, is: (v: unknown) => v is T): T | null => {
  const v = o[name];
  return v === undefined || v === null ? null : is(v) ? v : fail(name);
};

const withDefault = <T>(o: Json, name: string, is: (v: unknown) => v is T, fallback: T): T =>
  o[name] === undefined ? fallback : req(o, name, is);

const decodeKey = (v: unknown): SyncKey => {
  const o = obj(v, 'key');
  return {
    kind: req(o, 'kind', isKind),
    practice: req(o, 'practice', isText),
    uid: withDefault(o, 'uid', isText, ''),
  };
};

const decodeContent = (v: unknown): SyncContent => {
  const o = obj(v, 'content');
  switch (o.type) {
    case 'practice':
      return {
        type: 'practice',
        name: req(o, 'name', isText),
        colorArgb: req(o, 'colorArgb', isInt),
        notes: opt(o, 'notes', isText),
        archived: withDefault(o, 'archived', isBool, false),
        archivedAt: opt(o, 'archivedAt', isText),
        createdAt: req(o, 'createdAt', isText),
        timerMinutes: req(o, 'timerMinutes', isInt),
        practiceType: req(o, 'practiceType', isText),
        dailyGoal: req(o, 'dailyGoal', isInt),
        mantraOrder: opt(o, 'mantraOrder', isInt),
        mantraGoal: opt(o, 'mantraGoal', isInt),
        weeklyGoal: opt(o, 'weeklyGoal', isInt),
      };
    case 'amount':
      return { type: 'amount', amount: req(o, 'amount', isInt) };
    case 'slot':
      return {
        type: 'slot',
        minuteOfDay: req(o, 'minuteOfDay', isInt),
        enabled: req(o, 'enabled', isBool),
        timerMinutes: opt(o, 'timerMinutes', isInt),
      };
    case 'entry':
      return {
        type: 'entry',
        date: req(o, 'date', isText),
        status: req(o, 'status', isText),
        value: opt(o, 'value', isInt),
        answeredAt: req(o, 'answeredAt', isText),
        source: req(o, 'source', isText),
        minutes: opt(o, 'minutes', isInt),
        minuteOfDay: opt(o, 'minuteOfDay', isInt),
        note: opt(o, 'note', isText),
      };
    case 'prayer':
      return { type: 'prayer', isShown: opt(o, 'isShown', isBool), wording: opt(o, 'wording', isText) };
    default:
      return fail(`content type ${String(o.type)}`);
  }
};

/** The content of an item as the released apps wrote it (`null` is none); throws if it is not one. */
export const decodeContentOf = (v: unknown): SyncContent => decodeContent(v);

/** Reads an item as the released apps wrote it; throws if it is not one. */
export const decodeItem = (v: unknown): SyncItem => {
  const o = obj(v, 'item');
  return {
    key: decodeKey(o.key),
    at: req(o, 'at', isLong),
    content: o.content === undefined || o.content === null ? null : decodeContent(o.content),
    aliasOf: opt(o, 'aliasOf', isText),
  };
};
