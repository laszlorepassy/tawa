// Port of EntryWriter.kt, MalaLog.kt, DayTimes.kt, MantraCounter.kt, MalaCount.kt, and the logic of DayAddition.kt and
// DayCorrection.kt. A change that writes more than one row is one transaction (`noting` or `db.transaction`).
//
// The Kotlin MalaLog kept the records in DataStore, which the web does not have. The mutations here therefore return
// the record of the malas they changed (`Noted.record`), and the screen keeps those records where it keeps its data.
import type { EntryStatus, LocalDate, PracticeType } from '../domain/model';
import { MANTRAS_PER_MALA } from '../domain/stats';
import type { Db, Exec } from './db';
import { OCCURRENCE, type Env, isoInstant } from './planner';
import {
  addMalas,
  correctMinutes,
  deleteEntry,
  entriesOfDay,
  findLooseMantras,
  findOccurrence,
  isMalaRow,
  malaTime,
  nextExtraSlotId,
  setLooseMantras,
  setMalasOfDay,
  setNote,
  slotTime,
  upsertEntry,
  upsertOccurrence,
  type OccurrenceRow,
} from './queries';
import { NO_SLOT, type EntryRow } from './rows';

/** The most minutes of one sitting that can be added by hand. */
export const MAX_SITTING_MINUTES = 1440;
/** The most times a practice that is not timed can be done in a day, when set by hand. */
export const MAX_TIMES = 99;
/** The most malas that can be typed in one answer. */
export const MAX_MALAS_PER_ANSWER = 9999;

/** Malas recorded at one moment, or taken away if negative. `date` is the day they were recorded for. */
export interface MalaRecord {
  practiceId: number;
  atEpochMs: number;
  date: LocalDate | null;
  malas: number;
  isFromSync: boolean;
}

/** The result of a change, and the record of the malas it changed (`null` when none changed). */
export interface Noted<T = void> {
  value: T;
  record: MalaRecord | null;
}

export type NotificationStatus = 'COMPLETED' | 'MISSED';
export type InAppStatus = 'COMPLETED' | 'MISSED' | 'SKIPPED';

/** What is written for a slot: `value` is the mala count of a counted practice, `minutes` the length of a timed sitting. */
interface Answer {
  status: EntryStatus;
  source: 'NOTIFICATION' | 'IN_APP';
  value?: number | null;
  minutes?: number | null;
}

/** An answer given in the app, for a day and a reminder time (`null` for none). */
export interface InAppAnswer {
  practiceId: number;
  date: LocalDate;
  slotId: number | null;
  status: InAppStatus;
  /** The open occurrence of this time, if any: it is closed with the answer. */
  occurrenceId?: number | null;
  value?: number | null;
  minutes?: number | null;
}

/** The malas an entry counts: its value, when it is a "Yes" of a counted practice. */
const malasOf = (entries: EntryRow[]): number =>
  entries.reduce((sum, e) => sum + (e.status === 'COMPLETED' && e.value !== null ? e.value : 0), 0);

/**
 * Runs [block] as one change, and notes what became of the malas of [date] by it. The block uses only the `exec` it
 * is given.
 */
export const noting = async <T>(
  db: Db,
  env: Env,
  practiceId: number,
  date: LocalDate,
  block: (exec: Exec) => Promise<T>,
): Promise<Noted<T>> => {
  let delta = 0;
  const value = await db.transaction(async (exec) => {
    const before = malasOf(await entriesOfDay(exec, practiceId, date));
    const result = await block(exec);
    delta = malasOf(await entriesOfDay(exec, practiceId, date)) - before;
    return result;
  });
  const record: MalaRecord | null =
    delta === 0 ? null : { practiceId, atEpochMs: env.now(), date, malas: delta, isFromSync: false };
  return { value, record };
};

/**
 * The records of what another device brought, one for each practice whose malas changed between [before] and
 * [after] (the entries of this device before and after the sync).
 */
export const receivedMalas = (before: EntryRow[], after: EntryRow[], atEpochMs: number): MalaRecord[] => {
  const perPractice = (rows: EntryRow[]): Map<number, Map<LocalDate, number>> => {
    const result = new Map<number, Map<LocalDate, number>>();
    for (const e of rows) {
      const days = result.get(e.practiceId) ?? new Map<LocalDate, number>();
      days.set(e.date, (days.get(e.date) ?? 0) + (e.status === 'COMPLETED' && e.value !== null ? e.value : 0));
      result.set(e.practiceId, days);
    }
    return result;
  };
  const old = perPractice(before);
  const current = perPractice(after);
  const records: MalaRecord[] = [];
  for (const practiceId of new Set([...old.keys(), ...current.keys()])) {
    const was = old.get(practiceId) ?? new Map<LocalDate, number>();
    const isNow = current.get(practiceId) ?? new Map<LocalDate, number>();
    const changes = new Map<LocalDate, number>();
    for (const date of new Set([...was.keys(), ...isNow.keys()])) {
      const diff = (isNow.get(date) ?? 0) - (was.get(date) ?? 0);
      if (diff !== 0) changes.set(date, diff);
    }
    const malas = [...changes.values()].reduce((sum, v) => sum + v, 0);
    if (malas !== 0) {
      const dates = [...changes.keys()];
      records.push({
        practiceId,
        atEpochMs,
        date: dates.length === 1 ? (dates[0] ?? null) : null,
        malas,
        isFromSync: true,
      });
    }
  }
  return records;
};

// ---- EntryWriter

/** Writes the entry of a slot (or of no slot) for a day. Keeps the note and the length of a sitting already there. */
const writeEntry = async (
  exec: Exec,
  env: Env,
  practiceId: number,
  date: LocalDate,
  slotId: number | null,
  answer: Answer,
): Promise<void> => {
  const storedSlot = slotId ?? NO_SLOT;
  const known = (await entriesOfDay(exec, practiceId, date)).find((e) => e.slotId === storedSlot);
  const bothDone = known?.status === 'COMPLETED' && answer.status === 'COMPLETED';
  const base: EntryRow = {
    practiceId,
    date,
    slotId: storedSlot,
    status: answer.status,
    value: answer.value ?? null,
    answeredAt: isoInstant(env.now()),
    source: answer.source,
    minutes: answer.minutes ?? (bothDone ? (known?.minutes ?? null) : null),
    minuteOfDay: null,
    note: known?.note ?? null,
  };
  if (answer.value != null) {
    await upsertEntry(exec, { ...base, answeredAt: malaTime(date) });
  } else {
    const time = known?.minuteOfDay ?? (slotId !== null ? await slotTime(exec, slotId) : null);
    await upsertEntry(exec, { ...base, minuteOfDay: time });
  }
};

/** Adds an entry that answers no reminder time, inside a transaction; returns its slot id. */
const writeExtra = async (
  exec: Exec,
  env: Env,
  practiceId: number,
  date: LocalDate,
  answer: Answer,
): Promise<number> => {
  const slotId = await nextExtraSlotId(exec, practiceId, date);
  await writeEntry(exec, env, practiceId, date, slotId, answer);
  return slotId;
};

/** Closes an occurrence with an answer: the entry is written, the occurrence is resolved, its alarm goes. */
const resolveAndWrite = async (db: Db, env: Env, occ: OccurrenceRow, answer: Answer): Promise<Noted<void>> => {
  const slotId = occ.slotId === NO_SLOT ? null : occ.slotId;
  const result = await noting(db, env, occ.practiceId, occ.scheduledDate, async (exec) => {
    await writeEntry(exec, env, occ.practiceId, occ.scheduledDate, slotId, answer);
    await upsertOccurrence(exec, { ...occ, state: OCCURRENCE.RESOLVED });
  });
  await env.alarms.cancel(occ.id);
  return result;
};

/** An answer given on a notification. Does nothing if the occurrence is gone. */
export const answerOccurrence = async (
  db: Db,
  env: Env,
  occurrenceId: number,
  status: NotificationStatus,
  value: number | null = null,
): Promise<Noted<void>> => {
  const occ = await findOccurrence(db.exec, occurrenceId);
  if (!occ) return { value: undefined, record: null };
  return resolveAndWrite(db, env, occ, { status, source: 'NOTIFICATION', value });
};

/**
 * An answer given in the app. An open occurrence of the time is closed with it, as a notification's answer closes it.
 */
export const answerInApp = async (db: Db, env: Env, a: InAppAnswer): Promise<Noted<void>> => {
  const answer: Answer = { status: a.status, source: 'IN_APP', value: a.value ?? null, minutes: a.minutes ?? null };
  const occ = a.occurrenceId != null ? await findOccurrence(db.exec, a.occurrenceId) : null;
  if (occ) return resolveAndWrite(db, env, occ, answer);
  return noting(db, env, a.practiceId, a.date, (exec) => writeEntry(exec, env, a.practiceId, a.date, a.slotId, answer));
};

/** Takes an answer back: the entry is deleted; an open occurrence of the time is reopened instead. */
export const clearAnswer = async (
  db: Db,
  env: Env,
  practiceId: number,
  date: LocalDate,
  slotId: number | null,
  occurrenceId: number | null = null,
): Promise<Noted<void>> => {
  const occ = occurrenceId != null ? await findOccurrence(db.exec, occurrenceId) : null;
  if (occ) return reopenAndClear(db, env, occ);
  return noting(db, env, practiceId, date, (exec) => deleteEntry(exec, practiceId, date, slotId ?? NO_SLOT));
};

const reopenAndClear = (db: Db, env: Env, occ: OccurrenceRow): Promise<Noted<void>> => {
  const slotId = occ.slotId === NO_SLOT ? null : occ.slotId;
  return noting(db, env, occ.practiceId, occ.scheduledDate, async (exec) => {
    await deleteEntry(exec, occ.practiceId, occ.scheduledDate, slotId ?? NO_SLOT);
    await upsertOccurrence(exec, { ...occ, state: OCCURRENCE.FIRED });
  });
};

/**
 * Records a sitting that answers no reminder time: beyond the day's slots, or added on its own. It has a negative slot
 * id, unique within the day, so it counts towards the goal while every slot keeps its own answer.
 */
export const addExtra = (
  db: Db,
  env: Env,
  practiceId: number,
  date: LocalDate,
  minutes: number | null = null,
): Promise<Noted<number>> =>
  noting(db, env, practiceId, date, (exec) =>
    writeExtra(exec, env, practiceId, date, { status: 'COMPLETED', source: 'IN_APP', minutes }));

/** Keeps the [minutes] of a sitting stopped early: the goal and every reminder time stay as they were. */
export const addInterrupted = (
  db: Db,
  env: Env,
  practiceId: number,
  date: LocalDate,
  minutes: number,
): Promise<Noted<number>> =>
  noting(db, env, practiceId, date, (exec) =>
    writeExtra(exec, env, practiceId, date, { status: 'SKIPPED', source: 'IN_APP', minutes }));

// ---- DayTimes, and the day's corrections (DayCorrection.kt, StatisticsViewModel.kt)

/**
 * Makes the times of a day that is not timed [times]. More have no reminder time. Of fewer, those without a note go
 * first, the last recorded before the others; a note goes only with the last of them.
 */
export const setTimesOfDay = (db: Db, env: Env, practiceId: number, date: LocalDate, times: number): Promise<void> =>
  db.transaction(async (exec) => {
    const done = (await entriesOfDay(exec, practiceId, date)).filter((e) => e.status === 'COMPLETED');
    for (let i = 0; i < times - done.length; i++) {
      await writeExtra(exec, env, practiceId, date, { status: 'COMPLETED', source: 'IN_APP' });
    }
    // Entries come in the order of their ids, so the position is the id's order.
    const newestFirst = done
      .map((entry, index) => ({ entry, index }))
      .sort((a, b) => Number(a.entry.note !== null) - Number(b.entry.note !== null) || b.index - a.index);
    const gone = newestFirst.slice(0, Math.max(done.length - times, 0)).map((g) => g.entry);
    for (const entry of gone) await deleteEntry(exec, practiceId, date, entry.slotId);
    const notes = gone.map((e) => e.note).filter((n): n is string => n !== null);
    const goneSlots = new Set(gone.map((e) => e.slotId));
    const heir = done.filter((e) => !goneSlots.has(e.slotId)).at(-1);
    if (heir && notes.length > 0) {
      const all = [heir.note, ...notes].filter((n): n is string => n !== null).join('\n');
      await setNote(exec, practiceId, date, heir.slotId, all);
    }
  });

/** The amount typed for a practice on a day: minutes, malas or times. `null` where it is not one that can be saved. */
export const amountFromText = (type: PracticeType, text: string): number | null => {
  const whole = /^[+-]?\d+$/.test(text.trim()) ? Number(text.trim()) : null;
  switch (type) {
    case 'TIMED':
      return whole !== null && whole >= 1 && whole <= MAX_SITTING_MINUTES ? whole : null;
    case 'COUNT':
      return parseMalaCount(text);
    case 'UNTIMED':
      return whole;
  }
};

/**
 * Adds the [amount] of a practice to what a day has: minutes of one sitting, malas or times, with a [note] (kept with
 * the answer it goes to).
 */
export const addToDay = (
  db: Db,
  env: Env,
  practice: { id: number; practiceType: PracticeType },
  date: LocalDate,
  amount: number,
  note: string,
): Promise<Noted<void>> =>
  noting(db, env, practice.id, date, async (exec) => {
    let slotId: number | null = null;
    switch (practice.practiceType) {
      case 'TIMED':
        slotId = await writeExtra(exec, env, practice.id, date, { status: 'COMPLETED', source: 'IN_APP', minutes: amount });
        break;
      case 'UNTIMED':
        for (let i = 0; i < amount; i++) {
          slotId = await writeExtra(exec, env, practice.id, date, { status: 'COMPLETED', source: 'IN_APP' });
        }
        break;
      case 'COUNT':
        await addMalas(exec, practice.id, date, amount);
        slotId = (await entriesOfDay(exec, practice.id, date)).find(isMalaRow)?.slotId ?? null;
        break;
    }
    const text = note.trim();
    if (slotId !== null && text.length > 0) {
      // The malas of a day are one entry, which may have a note already.
      const known = (await entriesOfDay(exec, practice.id, date)).find((e) => e.slotId === slotId)?.note ?? null;
      const joined = [known, text].filter((n): n is string => n !== null).join('\n');
      await setNote(exec, practice.id, date, slotId, joined);
    }
  });

/** Deletes sittings of a day by their slot ids. */
export const deleteSittings = (
  db: Db,
  env: Env,
  practiceId: number,
  date: LocalDate,
  slotIds: number[],
): Promise<Noted<void>> =>
  noting(db, env, practiceId, date, async (exec) => {
    for (const slotId of slotIds) await deleteEntry(exec, practiceId, date, slotId);
  });

/** The length of the sittings of a day, by their slot ids, as the owner gives it afterwards. */
export const correctSittingMinutes = (
  db: Db,
  practiceId: number,
  date: LocalDate,
  minutesBySlot: Map<number, number>,
): Promise<void> =>
  db.transaction(async (exec) => {
    for (const [slotId, minutes] of minutesBySlot) await correctMinutes(exec, practiceId, date, slotId, minutes);
  });

/** The notes of the sittings of a day, by their slot ids; an empty note is none. */
export const setSittingNotes = (
  db: Db,
  practiceId: number,
  date: LocalDate,
  notesBySlot: Map<number, string>,
): Promise<void> =>
  db.transaction(async (exec) => {
    for (const [slotId, text] of notesBySlot) {
      await setNote(exec, practiceId, date, slotId, text.trim() === '' ? null : text.trim());
    }
  });

/**
 * Writes the one note of a day, for the dialogs that show a day rather than its sittings: it goes with the last thing
 * done, and the other notes of what was done are taken away, as [text] holds them all. Nothing done, nothing written.
 */
export const setDayNote = (db: Db, practiceId: number, date: LocalDate, text: string): Promise<void> =>
  db.transaction(async (exec) => {
    const done = (await entriesOfDay(exec, practiceId, date)).filter((e) => e.status === 'COMPLETED');
    const heir = done.at(-1);
    if (!heir) return;
    for (const entry of done) {
      if (entry !== heir && entry.note !== null) await setNote(exec, practiceId, date, entry.slotId, null);
    }
    await setNote(exec, practiceId, date, heir.slotId, text.trim() === '' ? null : text.trim());
  });

/** The malas of a day can be changed for a counted practice that is not archived, which has a mantra total. */
export const canChangeMalas = (practice: { practiceId: number; type: PracticeType }, countedIds: ReadonlySet<number>): boolean =>
  practice.type !== 'COUNT' || countedIds.has(practice.practiceId);

// ---- MantraCounter

/** The mantra that fills a mala records it for [date]; a mantra below a full mala waits as a loose one. */
export const countMantra = (db: Db, env: Env, practiceId: number, date: LocalDate): Promise<Noted<void>> =>
  noting(db, env, practiceId, date, async (exec) => {
    const loose = await findLooseMantras(exec, practiceId);
    if (loose === null) return;
    const counted = loose + 1;
    await setLooseMantras(exec, practiceId, counted % MANTRAS_PER_MALA);
    if (counted === MANTRAS_PER_MALA) await addMalas(exec, practiceId, date, 1);
  });

/** Takes one mantra back: from the loose ones, or else from the malas of [date] said without a reminder. */
export const stepBackMantra = (db: Db, env: Env, practiceId: number, date: LocalDate): Promise<Noted<void>> =>
  noting(db, env, practiceId, date, async (exec) => {
    const loose = await findLooseMantras(exec, practiceId);
    if (loose === null) return;
    if (loose > 0) {
      await setLooseMantras(exec, practiceId, loose - 1);
      return;
    }
    if (!(await entriesOfDay(exec, practiceId, date)).some(isMalaRow)) return;
    await addMalas(exec, practiceId, date, -1);
    await setLooseMantras(exec, practiceId, MANTRAS_PER_MALA - 1);
  });

/** Forgets the mantras of the mala that is not full yet; the recorded malas stay. */
export const resetLooseMantras = (db: Db, practiceId: number): Promise<void> =>
  db.transaction((exec) => setLooseMantras(exec, practiceId, 0));

/** Adds [malas] to those of [date], or takes them away if negative. */
export const addMantraMalas = (db: Db, env: Env, practiceId: number, date: LocalDate, malas: number): Promise<Noted<void>> =>
  noting(db, env, practiceId, date, (exec) => addMalas(exec, practiceId, date, malas));

/** Makes the malas of [date] [total]. */
export const setDayMalas = (db: Db, env: Env, practiceId: number, date: LocalDate, total: number): Promise<Noted<void>> =>
  noting(db, env, practiceId, date, (exec) => setMalasOfDay(exec, practiceId, date, total));

// ---- MalaCount

/** The digits of [typed], as many as the largest number of malas has. */
export const malaDigits = (typed: string): string =>
  typed.replace(/\D/g, '').slice(0, String(MAX_MALAS_PER_ANSWER).length);

/** The number of malas typed, or `null` while it is not a number that can be saved (1 to 9999). */
export const parseMalaCount = (text: string): number | null => {
  const trimmed = text.trim();
  if (!/^[+-]?\d+$/.test(trimmed)) return null;
  const value = Number(trimmed);
  return value >= 1 && value <= MAX_MALAS_PER_ANSWER ? value : null;
};
