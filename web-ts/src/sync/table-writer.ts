// Port of TableWriter.kt: makes the tables of this device say what the merged state says. Has to run in a transaction.
import type { Exec } from '../data/db';
import type { EntryRow, PracticeRow, SlotRow } from '../data/rows';
import { NO_SLOT } from '../data/rows';
import {
  deleteEntry,
  deletePractice,
  deleteSlot,
  insertPractice,
  insertSlot,
  malaTime,
  updatePractice,
  updateSlot,
  upsertEntry,
} from '../data/queries';
import { MANTRAS_PER_MALA } from '../domain/stats';
import {
  type EntryContent,
  type SyncItem,
  type SyncKey,
  type SyncState,
  NO_SLOT_UID,
  answeredSlotOf,
  keyId,
  practiceKey,
} from './items';
import { type LocalRow, type Journal, type TableRows } from './journal';
import { current, isLive, ofKind, malaDays } from './merge';
import { shownOffset } from './mala-counts';
import { practiceRowOf, slotRowOf, entryRowOf, isMalaDayRow, COMPLETED, SOURCE_IN_APP } from './sync-rows';

/** The rows of one kind that were kept, under the name they have now, by [keyId]. */
const keptRows = (before: Journal, after: SyncState, kind: SyncKey['kind']): Map<string, LocalRow> => {
  const rows = [...before.localIds.values()].filter((r) => r.key.kind === kind);
  // Stable: a thing that is no longer live comes first, so that a live one overwrites it.
  rows.sort((a, b) => Number(isLive(after, a.key)) - Number(isLive(after, b.key)));
  const named = new Map<string, LocalRow>();
  for (const { key, id } of rows) {
    const now = current(after, key);
    named.set(keyId(now), { key: now, id });
  }
  return new Map([...named].filter(([, row]) => isLive(after, row.key)));
};

/** A row with its columns in one order and nulls for missing ones, so that rows read and rows made compare alike. */
const canon = (row: object): string =>
  JSON.stringify(
    Object.fromEntries(Object.keys(row).sort().map((k) => [k, (row as Record<string, unknown>)[k] ?? null])),
  );
const sameRow = (a: EntryRow | undefined, b: EntryRow): boolean => a !== undefined && canon(a) === canon(b);
const sameSlot = (a: SlotRow | undefined, b: SlotRow): boolean => a !== undefined && canon(a) === canon(b);
const samePractice = (a: PracticeRow | undefined, b: PracticeRow): boolean => a !== undefined && canon(a) === canon(b);

/** Returns the row of each thing, for the journal. */
export const writeTables = async (
  exec: Exec,
  before: Journal,
  after: SyncState,
  rows: TableRows,
): Promise<Map<string, LocalRow>> => {
  const practices = await writePractices(exec, before, after, rows);
  const slots = await writeSlots(exec, before, after, rows, practices.names);
  const extras = await writeEntries(exec, before, after, rows, practices.names, slots);
  const all = new Map<string, LocalRow>([...practices.rows, ...slots, ...extras]);
  return new Map([...all].filter(([, row]) => isLive(after, row.key)));
};

/** Makes the practices what [after] says. Returns their rows, and the ids by name. */
const writePractices = async (
  exec: Exec,
  before: Journal,
  after: SyncState,
  rows: TableRows,
): Promise<{ rows: Map<string, LocalRow>; names: Map<string, number> }> => {
  const kept = keptRows(before, after, 'PRACTICE');
  const stored = new Map(rows.practices.map((p) => [p.id, p]));
  const keptIds = new Set([...kept.values()].map((r) => r.id));
  for (const id of stored.keys()) if (!keptIds.has(id)) await deletePractice(exec, id);

  const loose = looseMantras(before, after, rows);
  const result = new Map<string, LocalRow>();
  const names = new Map<string, number>();
  for (const item of ofKind(after, 'PRACTICE')) {
    if (item.content === null || item.content.type !== 'practice') continue;
    const practice = item.key.practice;
    const mantras = loose.get(keyId(item.key)) ?? 0;
    // A mala that fills up here is new to the others: the next scan finds it in the starting total.
    const offset = shownOffset(after, practice) + Math.trunc(mantras / MANTRAS_PER_MALA);
    const id = kept.get(keyId(item.key))?.id ?? 0;
    const row = practiceRowOf(item.content, id, offset, mantras % MANTRAS_PER_MALA);
    if (row.id === 0) {
      row.id = await insertPractice(exec, row);
    } else if (!samePractice(stored.get(row.id), row)) {
      await updatePractice(exec, row);
    }
    result.set(keyId(item.key), { key: item.key, id: row.id });
    names.set(practice, row.id);
  }
  return { rows: result, names };
};

/** The single mantras of this device. Practices that became one bring theirs together. */
const looseMantras = (before: Journal, after: SyncState, rows: TableRows): Map<string, number> => {
  const stored = new Map(rows.practices.map((p) => [p.id, p.looseMantras]));
  const sums = new Map<string, number>();
  for (const r of before.localIds.values()) {
    if (r.key.kind !== 'PRACTICE') continue;
    // The name is the current one, so the mantras of practices that became one add up.
    const id = keyId(current(after, r.key));
    sums.set(id, (sums.get(id) ?? 0) + (stored.get(r.id) ?? 0));
  }
  return sums;
};

/** Makes the reminder times what [after] says; returns their rows. */
const writeSlots = async (
  exec: Exec,
  before: Journal,
  after: SyncState,
  rows: TableRows,
  practices: Map<string, number>,
): Promise<Map<string, LocalRow>> => {
  const stored = new Map(rows.slots.map((s) => [s.id, s]));
  const kept = [...keptRows(before, after, 'SLOT').values()].filter(
    (row) => (stored.get(row.id)?.practiceId ?? null) === (practices.get(row.key.practice) ?? null),
  );
  const keptIds = new Set(kept.map((r) => r.id));
  for (const id of stored.keys()) if (!keptIds.has(id)) await deleteSlot(exec, id);

  const wanted: { key: SyncKey; row: SlotRow }[] = [];
  for (const item of ofKind(after, 'SLOT')) {
    const practiceId = practices.get(item.key.practice);
    if (practiceId === undefined || item.content === null || item.content.type !== 'slot') continue;
    const id = keptFor(kept, item.key)?.id ?? 0;
    wanted.push({ key: item.key, row: slotRowOf(item.content, id, practiceId) });
  }
  // Two reminders may trade times, and no two rows may have the same one even for a moment.
  for (const { row } of wanted) {
    const old = stored.get(row.id);
    if (old !== undefined && old.minuteOfDay !== row.minuteOfDay) {
      await updateSlot(exec, { ...old, minuteOfDay: -old.id });
    }
  }
  const result = new Map<string, LocalRow>();
  for (const { key, row } of wanted) {
    if (row.id === 0) {
      row.id = await insertSlot(exec, row);
    } else if (!sameSlot(stored.get(row.id), row)) {
      await updateSlot(exec, row);
    }
    result.set(keyId(key), { key, id: row.id });
  }
  return result;
};

/** The kept row of [key] (which is named as now). */
const keptFor = (kept: LocalRow[], key: SyncKey): LocalRow | undefined =>
  kept.find((row) => keyId(row.key) === keyId(key));

/** Writes the entries; returns the extras, with their slot ids. */
const writeEntries = async (
  exec: Exec,
  before: Journal,
  after: SyncState,
  rows: TableRows,
  practices: Map<string, number>,
  slots: Map<string, LocalRow>,
): Promise<Map<string, LocalRow>> => {
  const stored = new Map(rows.entries.map((e) => [placeOf(e), e]));
  const lowest = new Map<string, number>();
  for (const e of rows.entries) {
    const day = JSON.stringify([e.practiceId, e.date]);
    lowest.set(day, Math.min(lowest.get(day) ?? NO_SLOT, e.slotId, NO_SLOT));
  }
  const nextSlotId = (practiceId: number, date: string): number => {
    const day = JSON.stringify([practiceId, date]);
    const next = (lowest.get(day) ?? NO_SLOT) - 1;
    lowest.set(day, next);
    return next;
  };
  const extras = extraSlotIds(before, after, practices, nextSlotId);

  const others: EntryRow[] = [];
  for (const item of after.values()) {
    const practiceId = practices.get(item.key.practice);
    if (practiceId === undefined) continue;
    const entry = item.content !== null && item.content.type === 'entry' ? item.content : null;
    if (entry === null || (item.key.kind === 'EXTRA' && entry.value != null)) continue;
    const slotId = slotIdOf(item, slots, extras);
    if (slotId === null) continue;
    others.push(entryRowOf(entry, practiceId, slotId));
  }

  const wanted = new Map<string, EntryRow>();
  for (const row of [...malaRows(after, practices, rows, nextSlotId), ...others]) wanted.set(placeOf(row), row);
  for (const [place, row] of stored) {
    if (!wanted.has(place)) await deleteEntry(exec, row.practiceId, row.date, row.slotId);
  }
  for (const [place, row] of wanted) {
    if (!sameRow(stored.get(place), row)) await upsertEntry(exec, row);
  }
  return extras;
};

const placeOf = (e: EntryRow): string => JSON.stringify([e.practiceId, e.date, e.slotId]);

/** The slot id of an item's entry: that of its reminder time, or the one of an extra. */
const slotIdOf = (item: SyncItem, slots: Map<string, LocalRow>, extras: Map<string, LocalRow>): number | null => {
  if (item.key.kind !== 'ANSWER') return extras.get(keyId(item.key))?.id ?? null;
  const uid = answeredSlotOf(item.key);
  if (uid === NO_SLOT_UID) return NO_SLOT;
  return slots.get(keyId({ kind: 'SLOT', practice: item.key.practice, uid }))?.id ?? null;
};

/** An extra keeps its slot id; a new one gets the next free one of its day, as in `nextExtraSlotId`. */
const extraSlotIds = (
  before: Journal,
  after: SyncState,
  practices: Map<string, number>,
  next: (practiceId: number, date: string) => number,
): Map<string, LocalRow> => {
  const kept = new Map<string, LocalRow>();
  for (const row of before.localIds.values()) {
    if (row.key.kind !== 'EXTRA' || !isLive(after, row.key)) continue;
    const beforePractice = before.localIds.get(keyId(practiceKey(row.key.practice)))?.id;
    if (beforePractice === practices.get(row.key.practice)) kept.set(keyId(row.key), row);
  }
  const added = ofKind(after, 'EXTRA')
    .filter((it) => it.content !== null && !(it.content.type === 'entry' && it.content.value != null) && !kept.has(keyId(it.key)))
    .sort((a, b) => compareNullable(entryOf(a)?.answeredAt, entryOf(b)?.answeredAt));
  for (const item of added) {
    const practiceId = practices.get(item.key.practice) ?? 0;
    kept.set(keyId(item.key), { key: item.key, id: next(practiceId, entryOf(item)?.date ?? '') });
  }
  return kept;
};

const entryOf = (item: SyncItem): EntryContent | null => (item.content !== null && item.content.type === 'entry' ? item.content : null);

/** Sorts nulls first, as `sortedBy` does with nullable text. */
const compareNullable = (a: string | undefined, b: string | undefined): number => {
  if (a === b) return 0;
  if (a === undefined) return -1;
  if (b === undefined) return 1;
  return a < b ? -1 : 1;
};

/** One row for the malas of each day, as in `addMalas`. */
const malaRows = (
  after: SyncState,
  practices: Map<string, number>,
  rows: TableRows,
  next: (practiceId: number, date: string) => number,
): EntryRow[] => {
  const kept = new Map<string, number>();
  for (const e of rows.entries) if (isMalaDayRow(e)) kept.set(JSON.stringify([e.practiceId, e.date]), e.slotId);
  const result: EntryRow[] = [];
  for (const [id, malas] of malaDays(after)) {
    if (malas <= 0) continue;
    const [practice, date] = JSON.parse(id) as [string, string];
    const practiceId = practices.get(practice);
    if (practiceId === undefined) continue;
    const content: EntryContent = {
      type: 'entry',
      date,
      status: COMPLETED,
      value: malas,
      answeredAt: malaTime(date),
      source: SOURCE_IN_APP,
      minutes: null,
      minuteOfDay: null,
      note: null,
    };
    const slotId = kept.get(JSON.stringify([practiceId, date])) ?? next(practiceId, date);
    result.push(entryRowOf(content, practiceId, slotId));
  }
  return result;
};

