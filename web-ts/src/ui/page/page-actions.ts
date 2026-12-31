// The changes the page of a practice makes, one database write each. A change that moves malas also notes the record of
// them in the mala log (MalaLog.kt), so that the records card of the page shows it.
import { write } from '../../data/app-db.svelte';
import { change } from '../change';
import {
  addExtra,
  addMantraMalas,
  addToDay,
  answerInApp,
  clearAnswer,
  correctSittingMinutes,
  countMantra,
  deleteSittings,
  resetLooseMantras,
  setDayMalas,
  setSittingNotes,
  setTimesOfDay,
  type Noted,
} from '../../data/entries';
import { setPracticeTimer } from '../../data/practices';
import { entriesOfDay } from '../../data/queries';
import { NO_SLOT } from '../../data/rows';
import type { LocalDate, PracticeType } from '../../domain/model';
import type { TodaySlot } from '../../domain/today';
import { env } from '../env';

/** The length of the sittings of a timed practice, as the page sets it. */
export const saveTimerLength = (practiceId: number, minutes: number): Promise<void> =>
  write((db) => setPracticeTimer(db, practiceId, minutes));

/** One mala more, today. */
export const addOneMala = (practiceId: number, date: LocalDate): Promise<void> =>
  change((db) => addMantraMalas(db, env, practiceId, date, 1));

/** One mantra counted; the mala is recorded for [date] when it fills. */
export const countOneMantra = (practiceId: number, date: LocalDate): Promise<void> =>
  change((db) => countMantra(db, env, practiceId, date));

/** Starts the current mala again from nought. */
export const resetMala = (practiceId: number): Promise<void> => write((db) => resetLooseMantras(db, practiceId));

/** Makes the malas of a day [malas]. */
export const setMalasOfDay = (practiceId: number, date: LocalDate, malas: number): Promise<void> =>
  change((db) => setDayMalas(db, env, practiceId, date, malas));

/** Writes the notes of the sittings of a day, by their slot ids; an empty note is none. */
export const saveSittingNotes = (practiceId: number, date: LocalDate, notes: Map<number, string>): Promise<void> =>
  write((db) => setSittingNotes(db, practiceId, date, notes));

/** The lengths of the sittings of a day, by their slot ids. */
export const saveSittingMinutes = (practiceId: number, date: LocalDate, minutes: Map<number, number>): Promise<void> =>
  write((db) => correctSittingMinutes(db, practiceId, date, minutes));

/** Deletes sittings of a day by their slot ids. */
export const removeSittings = (practiceId: number, date: LocalDate, slotIds: number[]): Promise<void> =>
  change((db) => deleteSittings(db, env, practiceId, date, slotIds));

/** Makes the times of a practice that is not timed [times] on a day. */
export const setTimesOf = (practiceId: number, date: LocalDate, times: number): Promise<void> =>
  write((db) => setTimesOfDay(db, env, practiceId, date, times));

/** Adds the minutes, malas or times of a practice to a day, with a note. */
export const addToDayOf = (
  practice: { id: number; practiceType: PracticeType },
  date: LocalDate,
  amount: number,
  note: string,
): Promise<void> => change((db) => addToDay(db, env, practice, date, amount, note));

/**
 * Done once more today: the open time of the day is answered, or else one more time is counted beyond the times.
 * Returns the slot of the time, for its note (`NO_SLOT` for none).
 */
export const finishToday = (practiceId: number, date: LocalDate, open: TodaySlot | undefined): Promise<number> =>
  change(async (db): Promise<Noted<number>> => {
    if (open) {
      const noted = await answerInApp(db, env, {
        practiceId,
        date,
        slotId: open.slotId,
        status: 'COMPLETED',
        occurrenceId: open.occurrenceId,
      });
      return { value: open.slotId ?? NO_SLOT, record: noted.record };
    }
    return addExtra(db, env, practiceId, date);
  });

/**
 * Takes back the last "done" of a day: first one beyond the reminder times (the lowest slot id), else the last answer of
 * a reminder time.
 */
export const takeBackToday = (practiceId: number, date: LocalDate, slots: TodaySlot[]): Promise<void> =>
  change(async (db): Promise<Noted<void>> => {
    const times = new Set(slots.map((s) => s.slotId ?? NO_SLOT));
    const extra = (await entriesOfDay(db.exec, practiceId, date))
      .filter((e) => e.status === 'COMPLETED' && !times.has(e.slotId))
      .sort((a, b) => a.slotId - b.slotId)[0];
    if (extra) return clearAnswer(db, env, practiceId, date, extra.slotId);
    const slot = [...slots].reverse().find((s) => s.status === 'COMPLETED');
    if (!slot) return { value: undefined, record: null };
    return clearAnswer(db, env, practiceId, date, slot.slotId, slot.occurrenceId);
  });

/** The note of a time just done. */
export const saveNoteOfSlot = (practiceId: number, date: LocalDate, slotId: number, text: string): Promise<void> =>
  write((db) => setSittingNotes(db, practiceId, date, new Map([[slotId, text]])));
