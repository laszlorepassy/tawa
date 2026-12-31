// The queries of the Kotlin DAOs (`dao/*.kt`, `Daos.kt`, `MalaDays.kt`), with the same SQL and the same conflict
// behaviour. Room's Flows become plain reads: the caller asks again when it needs the data again.
import type { EntryStatus, LocalDate, PracticeType } from '../domain/model';
import type { Exec, SqlRow, SqlValue } from './db';
import { type EntryRow, NO_SLOT, type PracticeRow, type SlotRow } from './rows';

// ---- Rows that are not in rows.ts

export interface OccurrenceRow {
  id: number;
  practiceId: number;
  slotId: number;
  scheduledDate: LocalDate;
  scheduledAtEpochMs: number;
  /** One of `OccurrenceState`. */
  state: string;
  exact: boolean;
  notifiedAtEpochMs: number | null;
  resolveDeadlineMs: number;
}

export interface SyncItemRow {
  kind: string;
  practice: string;
  uid: string;
  atEpochMs: number;
  content: string | null;
  aliasOf: string | null;
  localId: number | null;
}

/** A counted practice, as the Mantras screen shows it. */
export interface MalaPractice {
  id: number;
  name: string;
  colorArgb: number;
  malaOffset: number;
  looseMantras: number;
  mantraGoal: number | null;
}

/** The malas recorded for one practice on one day; `extras` of them answer no reminder. */
export interface MalaDay {
  practiceId: number;
  date: LocalDate;
  malas: number;
  extras: number;
}

/** One completed entry, or a sitting stopped early (`interrupted`), with what the Statistics screen says of it. */
export interface DoneRow {
  practiceId: number;
  name: string;
  colorArgb: number;
  practiceType: PracticeType;
  date: LocalDate;
  slotId: number;
  minuteOfDay: number | null;
  value: number | null;
  minutes: number | null;
  interrupted: boolean;
  note: string | null;
}

// ---- Reading rows

/** SQLite has no booleans: 0 is false. */
const flag = (v: SqlValue | undefined): boolean => Number(v) !== 0;

const PRACTICE_COLUMNS =
  'id, name, colorArgb, notes, archived, archivedAt, createdAt, timerMinutes, practiceType, dailyGoal, malaOffset, ' +
  'mantraOrder, looseMantras, mantraGoal, weeklyGoal';
const SLOT_COLUMNS = 'id, practiceId, minuteOfDay, enabled, timerMinutes';
const ENTRY_COLUMNS = 'practiceId, date, slotId, status, value, answeredAt, source, minutes, minuteOfDay, note';
const OCCURRENCE_COLUMNS =
  'id, practiceId, slotId, scheduledDate, scheduledAtEpochMs, state, exact, notifiedAtEpochMs, resolveDeadlineMs';

const practiceOf = (r: SqlRow): PracticeRow => ({
  id: r.id as number,
  name: r.name as string,
  colorArgb: r.colorArgb as number,
  notes: r.notes as string | null,
  archived: flag(r.archived),
  archivedAt: r.archivedAt as string | null,
  createdAt: r.createdAt as string,
  timerMinutes: r.timerMinutes as number,
  practiceType: r.practiceType as PracticeType,
  dailyGoal: r.dailyGoal as number,
  malaOffset: r.malaOffset as number,
  mantraOrder: r.mantraOrder as number | null,
  looseMantras: r.looseMantras as number,
  mantraGoal: r.mantraGoal as number | null,
  weeklyGoal: r.weeklyGoal as number | null,
});

const slotOf = (r: SqlRow): SlotRow => ({
  id: r.id as number,
  practiceId: r.practiceId as number,
  minuteOfDay: r.minuteOfDay as number,
  enabled: flag(r.enabled),
  timerMinutes: (r.timerMinutes as number | null) ?? null,
});

const entryOf = (r: SqlRow): EntryRow => ({
  practiceId: r.practiceId as number,
  date: r.date as string,
  slotId: r.slotId as number,
  status: r.status as EntryStatus,
  value: r.value as number | null,
  answeredAt: r.answeredAt as string,
  source: r.source as string,
  minutes: r.minutes as number | null,
  minuteOfDay: r.minuteOfDay as number | null,
  note: r.note as string | null,
});

const occurrenceOf = (r: SqlRow): OccurrenceRow => ({
  id: r.id as number,
  practiceId: r.practiceId as number,
  slotId: r.slotId as number,
  scheduledDate: r.scheduledDate as string,
  scheduledAtEpochMs: r.scheduledAtEpochMs as number,
  state: r.state as string,
  exact: flag(r.exact),
  notifiedAtEpochMs: r.notifiedAtEpochMs as number | null,
  resolveDeadlineMs: r.resolveDeadlineMs as number,
});

const syncOf = (r: SqlRow): SyncItemRow => ({
  kind: r.kind as string,
  practice: r.practice as string,
  uid: r.uid as string,
  atEpochMs: r.atEpochMs as number,
  content: r.content as string | null,
  aliasOf: r.aliasOf as string | null,
  localId: r.localId as number | null,
});

/** `0` means "not known yet": SQLite gives the new id for a NULL, Room's autoGenerate does the same for 0. */
const autoId = (id: number): number | null => (id === 0 ? null : id);

// ---- PracticeDao

/** `id` 0 gets a new id. Returns the id of the row. */
export const insertPractice = async (exec: Exec, p: PracticeRow): Promise<number> => {
  const [row] = await exec(
    'INSERT INTO practices (id, name, colorArgb, notes, archived, archivedAt, createdAt, timerMinutes, practiceType, ' +
      'dailyGoal, malaOffset, mantraOrder, looseMantras, mantraGoal, weeklyGoal) ' +
      'VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id',
    [autoId(p.id), p.name, p.colorArgb, p.notes, Number(p.archived), p.archivedAt, p.createdAt, p.timerMinutes,
      p.practiceType, p.dailyGoal, p.malaOffset, p.mantraOrder, p.looseMantras, p.mantraGoal, p.weeklyGoal],
  );
  return row?.id as number;
};

export const updatePractice = async (exec: Exec, p: PracticeRow): Promise<void> => {
  await exec(
    'UPDATE practices SET name = ?, colorArgb = ?, notes = ?, archived = ?, archivedAt = ?, createdAt = ?, ' +
      'timerMinutes = ?, practiceType = ?, dailyGoal = ?, malaOffset = ?, mantraOrder = ?, looseMantras = ?, ' +
      'mantraGoal = ?, weeklyGoal = ? WHERE id = ?',
    [p.name, p.colorArgb, p.notes, Number(p.archived), p.archivedAt, p.createdAt, p.timerMinutes, p.practiceType,
      p.dailyGoal, p.malaOffset, p.mantraOrder, p.looseMantras, p.mantraGoal, p.weeklyGoal, p.id],
  );
};

export const findPractice = async (exec: Exec, id: number): Promise<PracticeRow | null> => {
  const [row] = await exec(`SELECT ${PRACTICE_COLUMNS} FROM practices WHERE id = ?`, [id]);
  return row ? practiceOf(row) : null;
};

/** Every practice, by id. Room's `observeAll` and `findAllSnapshot` are this, read once. */
export const allPractices = async (exec: Exec): Promise<PracticeRow[]> =>
  (await exec(`SELECT ${PRACTICE_COLUMNS} FROM practices ORDER BY id`)).map(practiceOf);

export const setTimerMinutes = async (exec: Exec, id: number, minutes: number): Promise<void> => {
  await exec('UPDATE practices SET timerMinutes = ? WHERE id = ?', [minutes, id]);
};

/** Cascades to the reminder times, entries and occurrences of the practice. Needs foreign keys on (`openSchema`). */
export const deletePractice = async (exec: Exec, id: number): Promise<void> => {
  await exec('DELETE FROM practices WHERE id = ?', [id]);
};

/** Cascades as [deletePractice] does, to all of them. */
export const deleteAllPractices = async (exec: Exec): Promise<void> => {
  await exec('DELETE FROM practices');
};

// ---- ReminderSlotDao

export const insertSlot = async (exec: Exec, s: SlotRow): Promise<number> => {
  const [row] = await exec(
    'INSERT INTO reminder_slots (id, practiceId, minuteOfDay, enabled, timerMinutes) VALUES (?, ?, ?, ?, ?) RETURNING id',
    [autoId(s.id), s.practiceId, s.minuteOfDay, bit(s.enabled), s.timerMinutes ?? null],
  );
  return row?.id as number;
};

export const updateSlot = async (exec: Exec, s: SlotRow): Promise<void> => {
  await exec('UPDATE reminder_slots SET practiceId = ?, minuteOfDay = ?, enabled = ?, timerMinutes = ? WHERE id = ?', [
    s.practiceId, s.minuteOfDay, bit(s.enabled), s.timerMinutes ?? null, s.id,
  ]);
};

export const slotsOfPractice = async (exec: Exec, practiceId: number): Promise<SlotRow[]> =>
  (await exec(`SELECT ${SLOT_COLUMNS} FROM reminder_slots WHERE practiceId = ?`, [practiceId])).map(slotOf);

export const allSlots = async (exec: Exec): Promise<SlotRow[]> =>
  (await exec(`SELECT ${SLOT_COLUMNS} FROM reminder_slots`)).map(slotOf);

export const deleteSlot = async (exec: Exec, id: number): Promise<void> => {
  await exec('DELETE FROM reminder_slots WHERE id = ?', [id]);
};

// ---- EntryDao

/**
 * Room's `@Upsert` replaces the row with the same `(practiceId, date, slotId)`; here the row is updated in place, so
 * its id stays and no cascade fires. Returns the id of the row.
 */
export const upsertEntry = async (exec: Exec, e: EntryRow): Promise<number> => {
  const [row] = await exec(
    `INSERT INTO entries (${ENTRY_COLUMNS}) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ` +
      'ON CONFLICT(practiceId, date, slotId) DO UPDATE SET status = excluded.status, value = excluded.value, ' +
      'answeredAt = excluded.answeredAt, source = excluded.source, minutes = excluded.minutes, ' +
      'minuteOfDay = excluded.minuteOfDay, note = excluded.note RETURNING id',
    entryValues(e),
  );
  return row?.id as number;
};

/** A plain insert: a row that is already there is an error. */
export const insertEntry = async (exec: Exec, e: EntryRow): Promise<number> => {
  const [row] = await exec(
    `INSERT INTO entries (${ENTRY_COLUMNS}) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id`,
    entryValues(e),
  );
  return row?.id as number;
};

const entryValues = (e: EntryRow): SqlValue[] => [
  e.practiceId, e.date, e.slotId, e.status, e.value, e.answeredAt, e.source, e.minutes, e.minuteOfDay, e.note,
];

export const entriesOfDay = async (exec: Exec, practiceId: number, date: LocalDate): Promise<EntryRow[]> =>
  (await exec(`SELECT ${ENTRY_COLUMNS} FROM entries WHERE practiceId = ? AND date = ? ORDER BY id`, [practiceId, date]))
    .map(entryOf);

export const entriesOfPractice = async (exec: Exec, practiceId: number): Promise<EntryRow[]> =>
  (await exec(`SELECT ${ENTRY_COLUMNS} FROM entries WHERE practiceId = ? ORDER BY id`, [practiceId])).map(entryOf);

/** ISO dates sort in the order of the days, so `BETWEEN` works on them. */
export const entriesOfPracticeBetween = async (
  exec: Exec, practiceId: number, from: LocalDate, to: LocalDate,
): Promise<EntryRow[]> =>
  (await exec(
    `SELECT ${ENTRY_COLUMNS} FROM entries WHERE practiceId = ? AND date BETWEEN ? AND ? ORDER BY id`,
    [practiceId, from, to],
  )).map(entryOf);

/** Every practice's rows of one date (the Today screen). */
export const entriesOnDate = async (exec: Exec, date: LocalDate): Promise<EntryRow[]> =>
  (await exec(`SELECT ${ENTRY_COLUMNS} FROM entries WHERE date = ? ORDER BY id`, [date])).map(entryOf);

/** Every practice's rows of some days (the weekly goals). */
export const entriesBetween = async (exec: Exec, from: LocalDate, to: LocalDate): Promise<EntryRow[]> =>
  (await exec(`SELECT ${ENTRY_COLUMNS} FROM entries WHERE date BETWEEN ? AND ? ORDER BY id`, [from, to])).map(entryOf);

export const allEntries = async (exec: Exec): Promise<EntryRow[]> =>
  (await exec(`SELECT ${ENTRY_COLUMNS} FROM entries ORDER BY id`)).map(entryOf);

export const entriesOfSlot = async (exec: Exec, practiceId: number, slotId: number): Promise<EntryRow[]> =>
  (await exec(`SELECT ${ENTRY_COLUMNS} FROM entries WHERE practiceId = ? AND slotId = ? ORDER BY id`, [practiceId, slotId]))
    .map(entryOf);

/** The length of the sitting behind a "Yes" that was recorded when the sitting began; an answer changed since has none. */
export const setMinutes = async (
  exec: Exec, practiceId: number, date: LocalDate, slotId: number, minutes: number,
): Promise<void> => {
  await exec(
    "UPDATE entries SET minutes = ? WHERE practiceId = ? AND date = ? AND slotId = ? AND status = 'COMPLETED'",
    [minutes, practiceId, date, slotId],
  );
};

/** The length of a sitting as the owner gives it afterwards, of one stopped early too. */
export const correctMinutes = async (
  exec: Exec, practiceId: number, date: LocalDate, slotId: number, minutes: number,
): Promise<void> => {
  await exec(
    "UPDATE entries SET minutes = ? WHERE practiceId = ? AND date = ? AND slotId = ? " +
      "AND (status = 'COMPLETED' OR (status = 'SKIPPED' AND slotId < 0))",
    [minutes, practiceId, date, slotId],
  );
};

export const setNote = async (
  exec: Exec, practiceId: number, date: LocalDate, slotId: number, note: string | null,
): Promise<void> => {
  await exec('UPDATE entries SET note = ? WHERE practiceId = ? AND date = ? AND slotId = ?', [
    note, practiceId, date, slotId,
  ]);
};

/** The reminder time of a slot, `null` when there is no such slot. */
export const slotTime = async (exec: Exec, slotId: number): Promise<number | null> => {
  const [row] = await exec('SELECT minuteOfDay FROM reminder_slots WHERE id = ?', [slotId]);
  return (row?.minuteOfDay as number | undefined) ?? null;
};

export const deleteEntriesOfSlot = async (exec: Exec, practiceId: number, slotId: number): Promise<void> => {
  await exec('DELETE FROM entries WHERE practiceId = ? AND slotId = ?', [practiceId, slotId]);
};

export const deleteEntry = async (exec: Exec, practiceId: number, date: LocalDate, slotId: number): Promise<void> => {
  await exec('DELETE FROM entries WHERE practiceId = ? AND date = ? AND slotId = ?', [practiceId, date, slotId]);
};

/** The last day anything was done: a sitting, one stopped early without a reminder too, or malas. */
export const lastDoneDate = async (exec: Exec): Promise<LocalDate | null> => {
  const [row] = await exec("SELECT MAX(date) AS date FROM entries WHERE status = 'COMPLETED' OR slotId < 0");
  return (row?.date as string | null | undefined) ?? null;
};

/** How many entries each practice has. A practice without any is absent. */
export const entryCountsByPractice = async (exec: Exec): Promise<{ practiceId: number; count: number }[]> =>
  (await exec('SELECT practiceId, COUNT(*) AS count FROM entries GROUP BY practiceId')).map((r) => ({
    practiceId: r.practiceId as number,
    count: r.count as number,
  }));

// ---- ReminderOccurrenceDao

const CLOSED_STATES = "('RESOLVED', 'ABANDONED', 'SUPPRESSED')";

/**
 * `id` is also the notification id. A row with the same id, or with the same `(practiceId, slotId, scheduledDate)`,
 * is updated in place (its id stays), as Room's REPLACE would replace it.
 */
export const upsertOccurrence = async (exec: Exec, o: OccurrenceRow): Promise<number> => {
  const [row] = await exec(
    `INSERT INTO reminder_occurrences (${OCCURRENCE_COLUMNS}) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) ` +
      'ON CONFLICT(id) DO UPDATE SET practiceId = excluded.practiceId, slotId = excluded.slotId, ' +
      'scheduledDate = excluded.scheduledDate, scheduledAtEpochMs = excluded.scheduledAtEpochMs, ' +
      'state = excluded.state, exact = excluded.exact, notifiedAtEpochMs = excluded.notifiedAtEpochMs, ' +
      'resolveDeadlineMs = excluded.resolveDeadlineMs ' +
      'ON CONFLICT(practiceId, slotId, scheduledDate) DO UPDATE SET ' +
      'scheduledAtEpochMs = excluded.scheduledAtEpochMs, state = excluded.state, exact = excluded.exact, ' +
      'notifiedAtEpochMs = excluded.notifiedAtEpochMs, resolveDeadlineMs = excluded.resolveDeadlineMs ' +
      'RETURNING id',
    [autoId(o.id), o.practiceId, o.slotId, o.scheduledDate, o.scheduledAtEpochMs, o.state, bit(o.exact),
      o.notifiedAtEpochMs, o.resolveDeadlineMs],
  );
  return row?.id as number;
};

export const findOccurrence = async (exec: Exec, id: number): Promise<OccurrenceRow | null> => {
  const [row] = await exec(`SELECT ${OCCURRENCE_COLUMNS} FROM reminder_occurrences WHERE id = ?`, [id]);
  return row ? occurrenceOf(row) : null;
};

export const findOccurrenceBySlotDate = async (
  exec: Exec, practiceId: number, slotId: number, scheduledDate: LocalDate,
): Promise<OccurrenceRow | null> => {
  const [row] = await exec(
    `SELECT ${OCCURRENCE_COLUMNS} FROM reminder_occurrences WHERE practiceId = ? AND slotId = ? AND scheduledDate = ?`,
    [practiceId, slotId, scheduledDate],
  );
  return row ? occurrenceOf(row) : null;
};

export const occurrencesOfPractice = async (exec: Exec, practiceId: number): Promise<OccurrenceRow[]> =>
  (await exec(`SELECT ${OCCURRENCE_COLUMNS} FROM reminder_occurrences WHERE practiceId = ?`, [practiceId]))
    .map(occurrenceOf);

export const allOccurrences = async (exec: Exec): Promise<OccurrenceRow[]> =>
  (await exec(`SELECT ${OCCURRENCE_COLUMNS} FROM reminder_occurrences`)).map(occurrenceOf);

/** Those not in a final state. Room's `observeUnresolved` is this, read again when needed. */
export const unresolvedOccurrences = async (exec: Exec): Promise<OccurrenceRow[]> =>
  (await exec(`SELECT ${OCCURRENCE_COLUMNS} FROM reminder_occurrences WHERE state NOT IN ${CLOSED_STATES}`))
    .map(occurrenceOf);

export const setOccurrenceExact = async (exec: Exec, id: number, exact: boolean): Promise<void> => {
  await exec('UPDATE reminder_occurrences SET exact = ? WHERE id = ?', [bit(exact), id]);
};

export const deleteOccurrence = async (exec: Exec, id: number): Promise<void> => {
  await exec('DELETE FROM reminder_occurrences WHERE id = ?', [id]);
};

/** Closed occurrences of the days before [date]. */
export const deleteClosedOccurrencesBefore = async (exec: Exec, date: LocalDate): Promise<void> => {
  await exec(
    `DELETE FROM reminder_occurrences WHERE scheduledDate < ? AND state IN ${CLOSED_STATES}`,
    [date],
  );
};

export const deleteOccurrencesOfPractice = async (exec: Exec, practiceId: number): Promise<void> => {
  await exec('DELETE FROM reminder_occurrences WHERE practiceId = ?', [practiceId]);
};

// ---- MantraDao

export const malaPractices = async (exec: Exec): Promise<MalaPractice[]> =>
  (await exec(
    "SELECT id, name, colorArgb, malaOffset, looseMantras, mantraGoal FROM practices " +
      "WHERE archived = 0 AND practiceType = 'COUNT' ORDER BY id",
  )).map((r) => ({
    id: r.id as number,
    name: r.name as string,
    colorArgb: r.colorArgb as number,
    malaOffset: r.malaOffset as number,
    looseMantras: r.looseMantras as number,
    mantraGoal: r.mantraGoal as number | null,
  }));

export const malaDays = async (exec: Exec): Promise<MalaDay[]> =>
  (await exec(
    'SELECT practiceId, date, SUM(value) AS malas, ' +
      "SUM(CASE WHEN slotId < 0 THEN value ELSE 0 END) AS extras FROM entries " +
      "WHERE status = 'COMPLETED' AND value IS NOT NULL GROUP BY practiceId, date",
  )).map((r) => ({
    practiceId: r.practiceId as number,
    date: r.date as string,
    malas: r.malas as number,
    extras: r.extras as number,
  }));

/** All the malas of a practice, an archived one too; `null` for no such practice. */
export const malaTotal = async (exec: Exec, practiceId: number): Promise<number | null> => {
  const [row] = await exec(
    "SELECT malaOffset + (SELECT COALESCE(SUM(value), 0) FROM entries " +
      "WHERE practiceId = ? AND status = 'COMPLETED') AS total FROM practices WHERE id = ?",
    [practiceId, practiceId],
  );
  return (row?.total as number | null | undefined) ?? null;
};

export const practicePlaces = async (exec: Exec): Promise<{ id: number; place: number }[]> =>
  (await exec('SELECT id, mantraOrder AS place FROM practices WHERE mantraOrder IS NOT NULL')).map((r) => ({
    id: r.id as number,
    place: r.place as number,
  }));

export const findLooseMantras = async (exec: Exec, practiceId: number): Promise<number | null> => {
  const [row] = await exec('SELECT looseMantras FROM practices WHERE id = ?', [practiceId]);
  return (row?.looseMantras as number | undefined) ?? null;
};

export const setLooseMantras = async (exec: Exec, practiceId: number, mantras: number): Promise<void> => {
  await exec('UPDATE practices SET looseMantras = ? WHERE id = ?', [mantras, practiceId]);
};

export const setPracticeOrder = async (exec: Exec, practiceId: number, place: number): Promise<void> => {
  await exec('UPDATE practices SET mantraOrder = ? WHERE id = ?', [place, practiceId]);
};

// ---- StatisticsDao

/** Newest day first, archived practices included; within a day by practice and time, extras last. */
export const doneRows = async (exec: Exec): Promise<DoneRow[]> =>
  (await exec(
    'SELECT entries.practiceId, practices.name, practices.colorArgb, practices.practiceType, entries.date, ' +
      'entries.slotId, COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay) AS minuteOfDay, ' +
      'entries.value, entries.minutes, entries.note, ' +
      "entries.status = 'SKIPPED' AS interrupted FROM entries " +
      'JOIN practices ON practices.id = entries.practiceId ' +
      'LEFT JOIN reminder_slots ON reminder_slots.id = entries.slotId ' +
      "WHERE entries.status = 'COMPLETED' OR (entries.status = 'SKIPPED' AND entries.slotId < 0) " +
      'ORDER BY entries.date DESC, entries.practiceId, ' +
      'COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay) IS NULL, ' +
      'COALESCE(entries.minuteOfDay, reminder_slots.minuteOfDay), entries.id',
  )).map((r) => ({
    practiceId: r.practiceId as number,
    name: r.name as string,
    colorArgb: r.colorArgb as number,
    practiceType: r.practiceType as PracticeType,
    date: r.date as string,
    slotId: r.slotId as number,
    minuteOfDay: r.minuteOfDay as number | null,
    value: r.value as number | null,
    minutes: r.minutes as number | null,
    interrupted: flag(r.interrupted),
    note: r.note as string | null,
  }));

// ---- SyncDao

export const allSyncItems = async (exec: Exec): Promise<SyncItemRow[]> =>
  (await exec('SELECT kind, practice, uid, atEpochMs, content, aliasOf, localId FROM sync_items')).map(syncOf);

/** What is known of one practice; [practice] is its shared name. */
export const findPracticeSyncItem = async (exec: Exec, practice: string): Promise<SyncItemRow | null> => {
  const [row] = await exec(
    "SELECT kind, practice, uid, atEpochMs, content, aliasOf, localId FROM sync_items " +
      "WHERE kind = 'PRACTICE' AND practice = ?",
    [practice],
  );
  return row ? syncOf(row) : null;
};

/** Room's `@Insert(REPLACE)`: the same key replaces the row. Sync items have no rows that refer to them. */
export const saveSyncItems = async (exec: Exec, items: SyncItemRow[]): Promise<void> => {
  for (const item of items) {
    await exec(
      'INSERT OR REPLACE INTO sync_items (kind, practice, uid, atEpochMs, content, aliasOf, localId) ' +
        'VALUES (?, ?, ?, ?, ?, ?, ?)',
      [item.kind, item.practice, item.uid, item.atEpochMs, item.content, item.aliasOf, item.localId],
    );
  }
};

export const deleteSyncItems = async (exec: Exec, items: SyncItemRow[]): Promise<void> => {
  for (const item of items) {
    await exec('DELETE FROM sync_items WHERE kind = ? AND practice = ? AND uid = ?', [item.kind, item.practice, item.uid]);
  }
};

export const deleteAllSyncItems = async (exec: Exec): Promise<void> => {
  await exec('DELETE FROM sync_items');
};

// ---- MalaDays.kt: malas belong to a day. `answeredAt` of a day's malas is the start of the day.

/** `EntryRow.answeredAt` of the malas of [date]. */
export const malaTime = (date: LocalDate): string => `${date}T00:00:00Z`;

/** A row of the malas said without a reminder. A sitting without a reminder has no value. */
export const isMalaRow = (e: EntryRow): boolean => e.slotId < 0 && e.value !== null;

/** The slot id of the day's next entry without a reminder time: negative, so it can never be a real slot's. */
export const nextExtraSlotId = async (exec: Exec, practiceId: number, date: LocalDate): Promise<number> => {
  const rows = await entriesOfDay(exec, practiceId, date);
  const lowest = rows.reduce((low, e) => Math.min(low, e.slotId), NO_SLOT);
  return Math.min(lowest, NO_SLOT) - 1;
};

/** Adds [malas], or takes them away if negative, on top of what the reminders of the day were answered with. */
export const addMalas = async (exec: Exec, practiceId: number, date: LocalDate, malas: number): Promise<void> => {
  const rows = await entriesOfDay(exec, practiceId, date);
  const known = rows.filter(isMalaRow).reduce((sum, e) => sum + (e.value ?? 0), 0);
  await writeMalaDay(exec, practiceId, date, known + malas);
};

/** Makes the malas of [date] [total]. The answers to reminders are lowered only if they alone are more. */
export const setMalasOfDay = async (exec: Exec, practiceId: number, date: LocalDate, total: number): Promise<void> => {
  const rows = await entriesOfDay(exec, practiceId, date);
  const answers = rows.filter((e) => !isMalaRow(e) && e.status === 'COMPLETED' && e.value !== null);
  let surplus = answers.reduce((sum, e) => sum + (e.value ?? 0), 0) - total;
  await writeMalaDay(exec, practiceId, date, -surplus);
  for (const answer of [...answers].sort((a, b) => b.slotId - a.slotId)) {
    const malas = answer.value ?? 0;
    const taken = Math.min(Math.max(surplus, 0), malas);
    surplus -= taken;
    if (taken === 0) continue;
    if (taken === malas) {
      await deleteEntry(exec, practiceId, answer.date, answer.slotId);
    } else {
      await upsertEntry(exec, { ...answer, value: malas - taken });
    }
  }
};

const writeMalaDay = async (exec: Exec, practiceId: number, date: LocalDate, malas: number): Promise<void> => {
  const rows = await entriesOfDay(exec, practiceId, date);
  const day = rows.find(isMalaRow);
  if (malas > 0) {
    const slotId = day ? day.slotId : await nextExtraSlotId(exec, practiceId, date);
    await upsertEntry(exec, {
      practiceId,
      date,
      slotId,
      status: 'COMPLETED',
      value: malas,
      answeredAt: malaTime(date),
      source: 'IN_APP',
      minutes: null,
      minuteOfDay: null,
      note: day?.note ?? null,
    });
  } else if (day) {
    await deleteEntry(exec, practiceId, day.date, day.slotId);
  }
};

const bit = (b: boolean): number => (b ? 1 : 0);
