// Port of SyncTables.kt: the tables of this device, as the state the others can be told, and the other way round.
import type { Db, Exec } from '../data/db';
import { NO_SLOT } from '../data/rows';
import type { EntryRow } from '../data/rows';
import {
  allEntries,
  allOccurrences,
  allPractices,
  allSlots,
  allSyncItems,
  deleteOccurrence,
  deleteSyncItems,
  saveSyncItems,
  upsertOccurrence,
  type OccurrenceRow,
  type SyncItemRow,
} from '../data/queries';
import { OCCURRENCE, answersSlot, replanAll, type Env } from '../data/planner';
import { receivedMalas, type MalaRecord } from '../data/entries';
import { type SyncKey, type SyncState, keyId } from './items';
import { current, get, merge, type FindPreset } from './merge';
import { settleMalas } from './mala-counts';
import { withoutSharedMantras } from './former-counts';
import { itemOfRow, keyOfRow, rowOfItem, sameRow } from './item-rows';
import { type Journal, type TableRows, sameItem, scanJournal } from './journal';
import { writeTables } from './table-writer';
import { forgetItems } from './default-practice';
import { moveSetup, prayersOf, readPrayers, writePrayers, type PrayerStorage } from './prayers';
import { setupKeyOf } from './instants';

/** What the tables need from outside: the database, the writes the page makes, the planner, the settings and the log. */
export interface SyncTablesDeps {
  db: Db;
  /** Runs a change of the database as the page's own writes do, so that the page is told of it. */
  write<T>(work: (db: Db) => Promise<T>): Promise<T>;
  env: Env;
  findPreset: FindPreset;
  prayers: PrayerStorage;
  /** The mala records of what other devices brought. */
  malaLog: { add(records: MalaRecord[], practiceIds: Set<number>): void };
  /** The journal's clock: milliseconds since 1970. */
  now(): number;
}

const OPEN_STATES: readonly string[] = [OCCURRENCE.ARMED, OCCURRENCE.FIRED];

/** Two states are the same when they know the same items. */
export const sameState = (a: SyncState, b: SyncState): boolean => {
  if (a.size !== b.size) return false;
  for (const [id, item] of a) {
    const other = b.get(id);
    if (other === undefined || !sameItem(item, other)) return false;
  }
  return true;
};

export class SyncTables {
  constructor(private readonly deps: SyncTablesDeps) {}

  /** What this device knows now. */
  read(device: string): Promise<SyncState> {
    return this.deps.db.transaction(async (exec) => (await this.scan(exec, device, await this.readRows(exec))).items);
  }

  /** Takes over what [theirs] has and this device has not. Returns what all of them should know from now on. */
  async receive(theirs: SyncState, device: string): Promise<SyncState> {
    let isChanged = false as boolean;
    const closed: number[] = [];
    let before: EntryRow[] = [];
    let after: EntryRow[] = [];
    const result = await this.deps.write((db) =>
      db.transaction(async (exec) => {
        const rows = await this.readRows(exec);
        const journal = await this.scan(exec, device, rows);
        const merged = settleMalas(merge(journal.items, theirs, this.deps.findPreset));
        isChanged = !sameState(merged, journal.items);
        if (isChanged) {
          const occurrences = await allOccurrences(exec);
          const localIds = await writeTables(exec, journal, merged, rows);
          await this.save(exec, journal, { items: merged, localIds });
          this.follow(journal, merged, rows);
          const written = await this.readRows(exec);
          closed.push(...(await closeOccurrences(exec, occurrences, rows, written)));
          before = rows.entries;
          after = written.entries;
        }
        return merged;
      }),
    );
    for (const id of closed) await this.deps.env.alarms.cancel(id);
    const practiceIds = new Set((await allPractices(this.deps.db.exec)).map((p) => p.id));
    this.deps.malaLog.add(receivedMalas(before, after, this.deps.now()), practiceIds);
    if (isChanged) await replanAll(this.deps.db, this.deps.env);
    return result;
  }

  /** Whoever begins to sync has no past: it brings everything it has. */
  forget(): Promise<void> {
    return this.deps.db.transaction((exec) => forgetItems(exec));
  }

  private async readRows(exec: Exec): Promise<TableRows> {
    return {
      practices: await allPractices(exec),
      slots: await allSlots(exec),
      entries: await allEntries(exec),
      prayers: readPrayers(this.deps.prayers),
    };
  }

  private async scan(exec: Exec, device: string, rows: TableRows): Promise<Journal> {
    const stored = await this.storedItems(exec);
    const items: SyncState = new Map(stored.map((row) => [keyId(keyOfRow(row)), itemOfRow(row)]));
    const localIds = new Map<string, { key: SyncKey; id: number }>();
    for (const row of stored) {
      if (row.localId !== null) localIds.set(keyId(keyOfRow(row)), { key: keyOfRow(row), id: row.localId });
    }
    const before: Journal = { items, localIds };
    const after = scanJournal(before, rows, device, this.deps.now());
    await this.save(exec, before, after);
    return after;
  }

  /** The journal as stored. A version that kept the single mantras is changed into this one's, once. */
  private async storedItems(exec: Exec): Promise<SyncItemRow[]> {
    const stored = await allSyncItems(exec);
    const kept = withoutSharedMantras(stored);
    const same = kept.length === stored.length && kept.every((row, i) => sameRow(row, stored[i]));
    if (!same) {
      const isStored = (row: SyncItemRow) => kept.some((other) => sameRow(other, row));
      const isCurrent = (row: SyncItemRow) => stored.some((other) => sameRow(other, row));
      await deleteSyncItems(exec, stored.filter((row) => !isStored(row)));
      await saveSyncItems(exec, kept.filter((row) => !isCurrent(row)));
    }
    return kept;
  }

  /** Writes what changed between [before] and [after] to the journal. */
  private async save(exec: Exec, before: Journal, after: Journal): Promise<void> {
    const oldRows = rowsOf(before);
    const newRows = rowsOf(after);
    const gone = [...oldRows].filter(([id]) => !newRows.has(id)).map(([, row]) => row);
    const changed = [...newRows].filter(([id, row]) => !sameRow(oldRows.get(id), row)).map(([, row]) => row);
    await deleteSyncItems(exec, gone);
    await saveSyncItems(exec, changed);
  }

  /**
   * A practice that became another keeps the prayers of its creation: the setups are moved to the time of the one it
   * is now. Then the prayers are made what [merged] says.
   */
  private follow(before: Journal, merged: SyncState, rows: TableRows): void {
    const created = new Map(rows.practices.map((p) => [p.id, p.createdAt]));
    for (const { key, id } of before.localIds.values()) {
      if (key.kind !== 'PRACTICE') continue;
      const old = created.get(id);
      if (old === undefined) continue;
      const row = get(merged, current(merged, key))?.content;
      if (!row || row.type !== 'practice') continue;
      if (old !== row.createdAt) moveSetup(this.deps.prayers, setupKeyOf(old), setupKeyOf(row.createdAt));
    }
    writePrayers(this.deps.prayers, prayersOf(merged));
  }
}

/** The rows of a journal, by [keyId], with the row of this device each has. */
const rowsOf = (journal: Journal): Map<string, SyncItemRow> =>
  new Map([...journal.items].map(([id, item]) => [id, rowOfItem(item, journal.localIds.get(id)?.id ?? null)]));

/**
 * A reminder answered on another device is closed here too, and one whose answer was taken back there is open again.
 * Returns the ids whose alarm and notification have to go.
 */
const closeOccurrences = async (
  exec: Exec,
  occurrences: OccurrenceRow[],
  before: TableRows,
  after: TableRows,
): Promise<number[]> => {
  const practices = new Set(after.practices.map((p) => p.id));
  const slots = new Set(after.slots.map((s) => `${s.id}|${s.practiceId}`));
  const byDay = (rows: EntryRow[]): Map<string, EntryRow[]> => {
    const groups = new Map<string, EntryRow[]>();
    for (const e of rows) {
      const day = JSON.stringify([e.practiceId, e.date]);
      groups.set(day, [...(groups.get(day) ?? []), e]);
    }
    return groups;
  };
  const answeredBefore = byDay(before.entries);
  const answeredAfter = byDay(after.entries);
  const answers = (groups: Map<string, EntryRow[]>, o: OccurrenceRow): boolean => {
    const entries = groups.get(JSON.stringify([o.practiceId, o.scheduledDate])) ?? [];
    return entries.some((e) => e.slotId === o.slotId) || answersSlot(entries, o.slotId);
  };
  const ids: number[] = [];
  for (const occurrence of occurrences) {
    const isGone =
      !practices.has(occurrence.practiceId) ||
      (occurrence.slotId !== NO_SLOT && !slots.has(`${occurrence.slotId}|${occurrence.practiceId}`));
    const isAnswered = answers(answeredAfter, occurrence);
    const isOpen = OPEN_STATES.includes(occurrence.state);
    if (isGone) {
      await deleteOccurrence(exec, occurrence.id);
    } else if (isAnswered && isOpen) {
      await upsertOccurrence(exec, { ...occurrence, state: OCCURRENCE.RESOLVED });
    } else if (!isAnswered && occurrence.state === OCCURRENCE.RESOLVED && answers(answeredBefore, occurrence)) {
      await upsertOccurrence(exec, { ...occurrence, state: OCCURRENCE.FIRED });
    }
    if (isGone || (isAnswered && isOpen)) ids.push(occurrence.id);
  }
  return ids;
};

