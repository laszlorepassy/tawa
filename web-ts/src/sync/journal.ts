// Port of Journal.kt and ExtraScan.kt: finds out what changed in the tables since the last look, and writes it into the
// journal (`sync_items`) with the time it changed. Nothing that writes the tables has to know of the sync.
import type { EntryRow, PracticeRow, SlotRow } from '../data/rows';
import { NO_SLOT } from '../data/rows';
import {
  type EntryContent,
  type SyncContent,
  type SyncItem,
  type SyncKey,
  type SyncState,
  NO_SLOT_UID,
  answerKey,
  answeredSlotOf,
  changedItem,
  dayKey,
  daySourceOf,
  encodeContent,
  encodeItem,
  extraKey,
  formerAnswerKey,
  keyId,
  offsetKey,
  originKey,
  practiceKey,
} from './items';
import { amountOf, get, isLive, malaDays, offer, ofKind, put } from './merge';
import { missingMalas } from './mala-counts';
import { addOneDay, parseInstant } from './instants';
import { type Prayers, prayerItems } from './prayers';
import { entryContentOf, isMalaDayRow, practiceContentOf } from './sync-rows';

/** Which row of this device an item is, by its [keyId]. */
export interface LocalRow {
  key: SyncKey;
  id: number;
}

/** What `sync_items` holds: the items, and which row of this device each belongs to. */
export interface Journal {
  items: SyncState;
  localIds: Map<string, LocalRow>;
}

/** The tables that are synced, as they are now. */
export interface TableRows {
  practices: PracticeRow[];
  slots: SlotRow[];
  entries: EntryRow[];
  prayers: Prayers;
}

export const emptyJournal = (): Journal => ({ items: new Map(), localIds: new Map() });

/** Whether two contents are the same, as the Kotlin data classes compare. */
export const sameContent = (a: SyncContent | null, b: SyncContent | null): boolean =>
  JSON.stringify(a === null ? null : encodeContent(a)) === JSON.stringify(b === null ? null : encodeContent(b));

/** Whether two items are the same, as the data class compares. */
export const sameItem = (a: SyncItem, b: SyncItem): boolean =>
  JSON.stringify(encodeItem(a)) === JSON.stringify(encodeItem(b));

/** Finds what changed in [rows] since [before], and returns the journal as it stands now. */
export const scanJournal = (before: Journal, rows: TableRows, device: string, now: number): Journal => {
  const scan = new Scan(before, device, now);
  scan.read(rows);
  return scan.result();
};

const isEntry = (c: SyncContent | null): c is EntryContent => c !== null && c.type === 'entry';

/** A journal while it is written. Times are milliseconds since 1970. */
class JournalDraft {
  readonly items: SyncState;
  readonly localIds = new Map<string, LocalRow>();

  constructor(
    before: Journal,
    readonly now: number,
  ) {
    this.items = new Map(before.items);
  }

  record(key: SyncKey, content: SyncContent | null, firstAt: number, changedAt = this.now): void {
    const known = get(this.items, key);
    if (known === undefined) {
      put(this.items, { key, at: firstAt, content, aliasOf: null });
    } else if (!sameContent(known.content, content)) {
      put(this.items, changedItem(known, content, changedAt));
    }
  }

  /** Only this device writes [key], so its changes are numbered; when they were made is nobody's business. */
  count(key: SyncKey, amount: number): void {
    this.record(key, { type: 'amount', amount }, 0, 0);
  }

  /**
   * Malas have no time, see `malaTime`, so changes of theirs are numbered too. They begin at the end of their day: then
   * what was done wins over a "No" given to the same reminder on another device.
   */
  recordEntry(key: SyncKey, row: EntryRow): void {
    const answeredAt = parseInstant(row.answeredAt);
    const content = entryContentOf(row);
    if (row.value === null) {
      this.record(key, content, answeredAt);
    } else {
      const endOfDay = addOneDay(answeredAt);
      this.record(key, content, endOfDay, endOfDay);
    }
  }

  recordGone(item: SyncItem): void {
    const entry = isEntry(item.content) ? item.content : null;
    this.record(item.key, null, this.now, entry?.value == null ? this.now : 0);
  }

  setLocal(key: SyncKey, id: number): void {
    this.localIds.set(keyId(key), { key, id });
  }
}

const randomUuid = (): string => crypto.randomUUID();

class Scan {
  private readonly draft: JournalDraft;
  private readonly items: SyncState;
  private readonly answers = new Set<string>();
  private readonly prayers = new Set<string>();

  constructor(
    private readonly before: Journal,
    private readonly device: string,
    now: number,
  ) {
    this.draft = new JournalDraft(before, now);
    this.items = this.draft.items;
  }

  read(rows: TableRows): void {
    const practices = this.readPractices(rows.practices);
    const slots = this.readSlots(rows.slots, practices);
    this.readEntries(rows.entries, practices, slots);
    this.readPrayers(rows, practices);
    this.removeVanished();
  }

  result(): Journal {
    // Nothing has to be remembered of what a deleted practice had.
    const gone = [...this.items.entries()]
      .filter(([, item]) => item.key.kind !== 'PRACTICE' && item.key.practice !== '' && !isLive(this.items, practiceKey(item.key.practice)))
      .map(([id]) => id);
    for (const id of gone) this.items.delete(id);
    return { items: this.items, localIds: this.draft.localIds };
  }

  /** The keys that were known by their row and still have content, by row id. */
  private knownRows(kind: SyncKey['kind']): Map<number, SyncKey> {
    const known = new Map<number, SyncKey>();
    for (const { key, id } of this.before.localIds.values()) {
      if (key.kind === kind && isLive(this.items, key)) known.set(id, key);
    }
    return known;
  }

  /** The names of the practices by row id. */
  private readPractices(rows: PracticeRow[]): Map<number, string> {
    const known = this.knownRows('PRACTICE');
    const names = new Map<number, string>();
    for (const row of [...rows].sort((a, b) => a.id - b.id)) {
      const key = known.get(row.id) ?? practiceKey(randomUuid());
      const isNew = get(this.items, key) === undefined;
      this.draft.record(key, practiceContentOf(row), parseInstant(row.createdAt));
      this.draft.setLocal(key, row.id);
      const offset = row.malaOffset + missingMalas(this.items, key.practice);
      const offsetItem = get(this.items, offsetKey(key.practice));
      if ((offsetItem ? amountOf(offsetItem) : 0) !== offset) {
        this.draft.record(offsetKey(key.practice), { type: 'amount', amount: offset }, isNew ? 0 : this.draft.now);
      }
      if (isNew) put(this.items, { key: originKey(key.practice, this.device), at: 0, content: null, aliasOf: null });
      names.set(row.id, key.practice);
    }
    return names;
  }

  private readSlots(rows: SlotRow[], practices: Map<number, string>): Map<number, SyncKey> {
    const known = this.knownRows('SLOT');
    const keys = new Map<number, SyncKey>();
    for (const row of rows.filter((r) => practices.has(r.practiceId)).sort((a, b) => a.id - b.id)) {
      const practice = practices.get(row.practiceId) as string;
      const ofMinute: SyncKey = { kind: 'SLOT', practice, uid: String(row.minuteOfDay) };
      const key =
        known.get(row.id) ?? (get(this.items, ofMinute) !== undefined ? { ...ofMinute, uid: randomUuid() } : ofMinute);
      const isPracticeNew = !this.before.items.has(keyId(practiceKey(practice)));
      const practiceAt = get(this.items, practiceKey(practice))?.at;
      const content = { type: 'slot' as const, minuteOfDay: row.minuteOfDay, enabled: row.enabled, timerMinutes: row.timerMinutes ?? null };
      this.draft.record(key, content, isPracticeNew ? (practiceAt ?? this.draft.now) : this.draft.now);
      this.draft.setLocal(key, row.id);
      keys.set(row.id, key);
    }
    return keys;
  }

  private readEntries(rows: EntryRow[], practices: Map<number, string>, slots: Map<number, SyncKey>): void {
    const extras = new ExtraScan(this.draft, this.before, this.device);
    const slotIds = new Set([...slots.values()].map((key) => keyId(key)));
    for (const row of rows.filter((r) => practices.has(r.practiceId))) {
      const practice = practices.get(row.practiceId) as string;
      const slot = row.slotId === NO_SLOT ? NO_SLOT_UID : (slots.get(row.slotId)?.uid ?? null);
      if (slot === null) {
        extras.read(practice, row);
      } else {
        const key = answerKey(practice, row.date, slot);
        this.answers.add(keyId(key));
        this.draft.recordEntry(key, row);
      }
    }
    extras.finish(this.answers, slotIds);
  }

  private readPrayers(rows: TableRows, practices: Map<number, string>): void {
    for (const { key, content } of prayerItems(rows.prayers, rows.practices, practices).values()) {
      this.prayers.add(keyId(key));
      // Whoever joins does not know when this was chosen, and does not write over what was chosen since.
      this.draft.record(key, content, 0);
    }
  }

  private removeVanished(): void {
    for (const item of [...this.items.values()].filter((it) => it.content !== null)) {
      const id = keyId(item.key);
      let isHere: boolean;
      switch (item.key.kind) {
        case 'OFFSET':
        case 'ORIGIN':
        case 'DAY':
          isHere = true;
          break;
        case 'ANSWER':
          isHere = this.answers.has(id);
          break;
        case 'PRAYER':
          isHere = this.prayers.has(id);
          break;
        // The malas of a deleted reminder time are part of their day.
        case 'EXTRA':
          isHere = this.draft.localIds.has(id) || (isEntry(item.content) && item.content.value != null);
          break;
        default:
          isHere = this.draft.localIds.has(id);
      }
      if (!isHere) this.draft.recordGone(item);
    }
  }
}

/** The part of the scan about the entries that answer no reminder time. */
class ExtraScan {
  private readonly items: SyncState;
  /** The extras known from before, by practice, date and their slot id. */
  private readonly known = new Map<string, SyncKey>();
  private readonly added: { practice: string; row: EntryRow }[] = [];
  /** The malas said without a reminder on each day, by `[practice, date]` in JSON. */
  private readonly malas = new Map<string, number>();

  constructor(
    private readonly draft: JournalDraft,
    before: Journal,
    private readonly device: string,
  ) {
    this.items = draft.items;
    for (const { key, id: slotId } of before.localIds.values()) {
      if (key.kind !== 'EXTRA') continue;
      const content = get(this.items, key)?.content ?? null;
      const date = isEntry(content) ? content.date : null;
      this.known.set(JSON.stringify([key.practice, date, slotId]), key);
    }
  }

  read(practice: string, row: EntryRow): void {
    const key = this.known.get(JSON.stringify([practice, row.date, row.slotId]));
    if (isMalaDayRow(row)) {
      const day = JSON.stringify([practice, row.date]);
      this.malas.set(day, (this.malas.get(day) ?? 0) + (row.value ?? 0));
    } else if (key === undefined) {
      this.added.push({ practice, row });
    } else {
      this.write(key, row);
    }
  }

  /** After all rows were read. [answers] are the reminder times that still have one, [slots] those that exist. */
  finish(answers: Set<string>, slots: Set<string>): void {
    for (const { practice, row } of this.added) {
      const content = entryContentOf(row);
      this.write(this.formerAnswer(practice, content, answers) ?? this.newExtraKey(practice, content), row);
    }
    this.moveMalas(answers, slots);
    const shown = malaDays(this.items);
    for (const day of new Set([...shown.keys(), ...this.malas.keys()])) {
      const more = (this.malas.get(day) ?? 0) - (shown.get(day) ?? 0);
      if (more === 0) continue;
      const [practice, date] = JSON.parse(day) as [string, string];
      const key = dayKey(practice, date, this.device);
      const item = get(this.items, key);
      this.draft.count(key, (item ? amountOf(item) : 0) + more);
    }
  }

  private write(key: SyncKey, row: EntryRow): void {
    this.draft.setLocal(key, row.slotId);
    this.draft.recordEntry(key, row);
  }

  /** `PracticeRepository.deleteSlot` makes extras of the answers. */
  private formerAnswer(practice: string, content: EntryContent, answers: Set<string>): SyncKey | null {
    const found = ofKind(this.items, 'ANSWER', practice).find((it) => {
      const entry = isEntry(it.content) ? it.content : null;
      return (
        !answers.has(keyId(it.key)) &&
        entry !== null &&
        entry.value == null &&
        entry.date === content.date &&
        entry.answeredAt === content.answeredAt
      );
    });
    if (!found) return null;
    const key = formerAnswerKey(found.key);
    return get(this.items, key) === undefined ? key : null;
  }

  /** It also adds the malas of the answers to the day, which other devices do too, so these have a common name. */
  private moveMalas(answers: Set<string>, slots: Set<string>): void {
    const moving = ofKind(this.items, 'ANSWER').filter((it) => {
      const entry = isEntry(it.content) ? it.content : null;
      const slotKey = keyId({ kind: 'SLOT', practice: it.key.practice, uid: answeredSlotOf(it.key) });
      return (
        !answers.has(keyId(it.key)) &&
        answeredSlotOf(it.key) !== NO_SLOT_UID &&
        !slots.has(slotKey) &&
        entry !== null &&
        entry.value != null &&
        entry.status === 'COMPLETED'
      );
    });
    for (const it of moving) offer(this.items, { ...it, key: formerAnswerKey(it.key) });
  }

  private newExtraKey(practice: string, content: EntryContent): SyncKey {
    for (let ordinal = 0; ; ordinal++) {
      const key = extraKey(practice, content, ordinal);
      if (get(this.items, key) === undefined) return key;
    }
  }
}
