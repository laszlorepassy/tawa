// The changes the Today screen makes, one database write each. The mala records that they return are not kept here.
import { write } from '../../data/app-db.svelte';
import { addExtra, answerInApp, clearAnswer, setSittingNotes } from '../../data/entries';
import { NO_SLOT } from '../../data/rows';
import type { LocalDate, PracticeType } from '../../domain/model';
import type { TodaySlot } from '../../domain/today';
import { env } from '../env';

/** A time of the day, as the screen opened it: the answers are written to this practice, this day and this slot. */
export interface Target {
  practiceId: number;
  practiceName: string;
  type: PracticeType;
  /** The length of a timed sitting when it is only ticked. */
  timerMinutes: number;
  date: LocalDate;
  slot: TodaySlot;
}

export type InAppStatus = 'COMPLETED' | 'MISSED' | 'SKIPPED';

/** The length a "Done" on a timed time carries: the one it had, else the practice's timer. */
const lengthOf = (target: Target, status: InAppStatus): number | null =>
  status === 'COMPLETED' && target.type === 'TIMED' ? (target.slot.minutes ?? target.timerMinutes) : null;

/** Writes an answer for a time. An open occurrence of the time is closed with it. */
export const answerTime = async (target: Target, status: InAppStatus): Promise<void> => {
  await write((db) =>
    answerInApp(db, env, {
      practiceId: target.practiceId,
      date: target.date,
      slotId: target.slot.slotId,
      status,
      occurrenceId: target.slot.occurrenceId,
      minutes: lengthOf(target, status),
    }),
  );
};

/** Takes the answer of a time back; an open occurrence of it is reopened. */
export const clearTime = async (target: Target): Promise<void> => {
  await write((db) => clearAnswer(db, env, target.practiceId, target.date, target.slot.slotId, target.slot.occurrenceId));
};

/** A "Yes" on a practice that counts malas: the number, and then the note, in one change of the screen. */
export const saveMalas = async (target: Target, malas: number, note: string): Promise<void> => {
  await write((db) =>
    answerInApp(db, env, {
      practiceId: target.practiceId,
      date: target.date,
      slotId: target.slot.slotId,
      status: 'COMPLETED',
      occurrenceId: target.slot.occurrenceId,
      value: malas,
    }),
  );
  await saveNote(target.practiceId, target.date, target.slot.slotId ?? NO_SLOT, note);
};

/** The length of a sitting, as the owner gives it; [minutes] is checked by the dialog first. */
export const saveMinutes = async (target: Target, minutes: number): Promise<void> => {
  await write((db) =>
    answerInApp(db, env, {
      practiceId: target.practiceId,
      date: target.date,
      slotId: target.slot.slotId,
      status: 'COMPLETED',
      occurrenceId: target.slot.occurrenceId,
      minutes,
    }),
  );
};

/** Writes the note of a time; an empty one is none. */
export const saveNote = async (practiceId: number, date: LocalDate, slotId: number, text: string): Promise<void> => {
  await write((db) => setSittingNotes(db, practiceId, date, new Map([[slotId, text]])));
};

/** A "Done" for a practice that asks more times than it has: one more time today, with no reminder. Returns its slot. */
export const addUntimedTime = (practiceId: number, date: LocalDate): Promise<number> =>
  write((db) => addExtra(db, env, practiceId, date)).then((noted) => noted.value);
