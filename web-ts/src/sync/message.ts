// Port of SyncMessage.kt (and Fingerprint.kt). Messages are JSON with the class discriminator "type" first,
// sealed with cipher.ts. SYNC_VERSION is the version this app writes.

import {
  MAX_DAILY_GOAL,
  MAX_MANTRA_GOAL,
  MAX_TIMER_MINUTES,
  MAX_WEEKLY_GOAL,
  MIN_DAILY_GOAL,
  MIN_TIMER_MINUTES,
  MIN_WEEKLY_GOAL,
  PRACTICE_TYPES,
} from '../domain/model';
import { type Bytes, open, seal, toHex } from './cipher';
import {
  type EntryContent,
  type PracticeContent,
  SYNC_KINDS,
  type SyncItem,
  type SyncState,
  decodeItem,
  encodeItem,
  keyId,
  dayOf,
} from './items';

export const SYNC_VERSION = 4;

const MINUTES_PER_DAY = 1440;
const ENTRY_STATUSES = ['COMPLETED', 'MISSED', 'SKIPPED'];

/** The first words of everyone when one arrives. With the same fingerprint there is nothing more to say. */
export interface HelloMessage {
  type: 'hello';
  version: number;
  fingerprint: string;
}

/** Everything the sender knows. */
export interface StateMessage {
  type: 'state';
  version: number;
  items: SyncItem[];
}

/** For a device that shows its code but is not in sync with any other yet. */
export interface InviteMessage {
  type: 'invite';
  code: string;
}

/**
 * What two devices say to each other to connect directly (WebRTC, on the local network): sealed like the others, but
 * never kept by the relay. `ready` is said by a device that can connect directly; the one with the lower name offers,
 * and the other answers, with `to` set. The released apps cannot read it, and drop it.
 */
export interface RtcMessage {
  type: 'rtc';
  from: string;
  kind: 'ready' | 'offer' | 'answer';
  to?: string;
  sdp?: string;
  /** In `ready`: which connection of the sender this is. In `offer` and `answer`: which offer. Older versions send none. */
  attempt?: string;
}

export type SyncMessage = HelloMessage | StateMessage | InviteMessage | RtcMessage;

type Json = Record<string, unknown>;

const isObject = (v: unknown): v is Json => typeof v === 'object' && v !== null && !Array.isArray(v);
const isText = (v: unknown): v is string => typeof v === 'string';
const isInt = (v: unknown): v is number =>
  typeof v === 'number' && Number.isInteger(v) && v >= -(2 ** 31) && v < 2 ** 31;

const fail = (what: string): never => {
  throw new Error(`Bad sync message: ${what}`);
};

/** Serializes a message the way the released apps do. */
export const encodeMessage = (m: SyncMessage): string => {
  switch (m.type) {
    case 'hello':
      return JSON.stringify({ type: m.type, version: m.version, fingerprint: m.fingerprint });
    case 'state':
      return JSON.stringify({ type: m.type, version: m.version, items: m.items.map(encodeItem) });
    case 'invite':
      return JSON.stringify({ type: m.type, code: m.code });
    case 'rtc':
      return JSON.stringify({ type: m.type, from: m.from, kind: m.kind, to: m.to, sdp: m.sdp, attempt: m.attempt });
  }
};

const decodeMessage = (v: unknown): SyncMessage => {
  if (!isObject(v)) return fail('not an object');
  switch (v.type) {
    case 'hello':
      if (!isInt(v.version) || !isText(v.fingerprint)) return fail('hello');
      return { type: 'hello', version: v.version, fingerprint: v.fingerprint };
    case 'state':
      if (!isInt(v.version) || !Array.isArray(v.items)) return fail('state');
      return { type: 'state', version: v.version, items: v.items.map(decodeItem) };
    case 'invite':
      if (!isText(v.code)) return fail('invite');
      return { type: 'invite', code: v.code };
    case 'rtc': {
      const { from, kind, to, sdp, attempt } = v;
      if (!isText(from) || (kind !== 'ready' && kind !== 'offer' && kind !== 'answer')) return fail('rtc');
      if (to !== undefined && !isText(to)) return fail('rtc to');
      if (kind !== 'ready' && (!isText(sdp) || !isText(to))) return fail('rtc sdp');
      return { type: 'rtc', from, kind, to: isText(to) ? to : undefined, sdp: isText(sdp) ? sdp : undefined, attempt: isText(attempt) ? attempt : undefined };
    }
    default:
      return fail(`message type ${String(v.type)}`);
  }
};

/** The version as `intOrNull` reads it: a number, or text of one. */
const versionOf = (v: unknown): number | null => {
  const n = typeof v === 'string' && /^[+-]?\d+$/.test(v) ? Number(v) : v;
  return isInt(n) ? n : null;
};

/** Seals [message] for the relay. */
export const sealMessage = (secret: Bytes, message: SyncMessage): Promise<Bytes> =>
  seal(secret, new TextEncoder().encode(encodeMessage(message)));

/**
 * Reads a message. A newer version may send what this one cannot read: it is then an empty state, which must not be
 * taken for rubbish and written over. Throws if the message is damaged, or not made with [secret].
 */
export const openMessage = async (secret: Bytes, sealed: Bytes): Promise<SyncMessage> => {
  const json: unknown = JSON.parse(new TextDecoder().decode(await open(secret, sealed)));
  const version = isObject(json) ? versionOf(json.version) : null;
  if (version !== null && version > SYNC_VERSION) return { type: 'state', version, items: [] };
  return decodeMessage(json);
};

const isDate = (text: string): boolean => {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(text);
  if (!m) return false;
  const year = Number(m[1]);
  const month = Number(m[2]);
  const day = Number(m[3]);
  const leap = (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0;
  const days = month === 2 ? (leap ? 29 : 28) : [4, 6, 9, 11].includes(month) ? 30 : 31;
  return month >= 1 && month <= 12 && day >= 1 && day <= days;
};

const isInstant = (text: string): boolean => {
  const m = /^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})(?::(\d{2})(?:\.\d{1,9})?)?(Z|[+-]\d{2}:\d{2})$/.exec(text);
  if (!m || !isDate(m[1] ?? '')) return false;
  return Number(m[2]) <= 23 && Number(m[3]) <= 59 && Number(m[4] ?? 0) <= 59;
};

const isTime = (minuteOfDay: number): boolean => Number.isInteger(minuteOfDay) && minuteOfDay >= 0 && minuteOfDay < MINUTES_PER_DAY;
const isLength = (minutes: number | null): boolean =>
  minutes === null || (minutes >= MIN_TIMER_MINUTES && minutes <= MAX_TIMER_MINUTES);

const isValidPractice = (c: PracticeContent): boolean =>
  isInstant(c.createdAt) &&
  (c.archivedAt === null || isDate(c.archivedAt)) &&
  isLength(c.timerMinutes) &&
  (c.mantraGoal === null || (c.mantraGoal >= 1 && c.mantraGoal <= MAX_MANTRA_GOAL)) &&
  (c.weeklyGoal === null || (c.weeklyGoal >= MIN_WEEKLY_GOAL && c.weeklyGoal <= MAX_WEEKLY_GOAL)) &&
  c.dailyGoal >= MIN_DAILY_GOAL &&
  c.dailyGoal <= MAX_DAILY_GOAL &&
  (PRACTICE_TYPES as readonly string[]).includes(c.practiceType);

const isValidEntry = (c: EntryContent): boolean =>
  isDate(c.date) &&
  isInstant(c.answeredAt) &&
  ENTRY_STATUSES.includes(c.status) &&
  (c.value ?? 0) >= 0 &&
  (c.minutes ?? 0) >= 0 &&
  isTime(c.minuteOfDay ?? 0);

/** Whether this app could work with the item; the same rules as in the Kotlin app. */
const isValidItem = (item: SyncItem): boolean => {
  const c = item.content;
  const kind = item.key.kind;
  if (c === null) return true;
  switch (c.type) {
    case 'practice':
      return kind === 'PRACTICE' && isValidPractice(c);
    case 'amount':
      if (kind === 'OFFSET') return true;
      return kind === 'DAY' && isDate(dayOf(item.key));
    case 'slot':
      return kind === 'SLOT' && isTime(c.minuteOfDay) && isLength(c.timerMinutes);
    case 'prayer':
      return kind === 'PRAYER';
    case 'entry':
      return (kind === 'ANSWER' || kind === 'EXTRA') && isValidEntry(c);
  }
};

/** Throws if the other device sent something this app cannot work with; nothing is taken over then. */
export const toState = (m: StateMessage): SyncState => {
  if (!m.items.every(isValidItem)) throw new Error('The other device sent something unusable');
  return new Map(m.items.map((item): [string, SyncItem] => [keyId(item.key), item]));
};

const compareText = (a: string, b: string): number => (a < b ? -1 : a > b ? 1 : 0);

const compareItems = (x: SyncItem, y: SyncItem): number =>
  SYNC_KINDS.indexOf(x.key.kind) - SYNC_KINDS.indexOf(y.key.kind) ||
  compareText(x.key.practice, y.key.practice) ||
  compareText(x.key.uid, y.key.uid);

/** The same on two devices exactly when they know the same: SHA-256 over the items' JSON in key order. */
export const fingerprint = async (state: SyncState): Promise<string> => {
  const parts = [...state.values()]
    .sort(compareItems)
    .map((item) => new TextEncoder().encode(JSON.stringify(encodeItem(item))));
  const all = new Uint8Array(parts.reduce((sum, part) => sum + part.length, 0));
  let at = 0;
  for (const part of parts) {
    all.set(part, at);
    at += part.length;
  }
  return toHex(await crypto.subtle.digest('SHA-256', all));
};
