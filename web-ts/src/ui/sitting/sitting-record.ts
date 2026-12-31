// Writes a sitting into the database through the entry writers (port of SittingRecorder.kt's record, countIn, keepNote and
// addOvertime). A sitting that ran out answers the reminder time it began from, or else the nearest pending one of its
// day; with none left it is an extra of its day. A stopped one is kept as the minutes it had.
import { write } from '../../data/app-db.svelte';
import type { Db } from '../../data/db';
import {
  addExtra,
  addInterrupted,
  answerInApp,
  correctSittingMinutes,
  deleteSittings,
  setSittingNotes,
  type Noted,
} from '../../data/entries';
import { findPractice } from '../../data/queries';
import type { PracticeRow } from '../../data/rows';
import { NO_SLOT } from '../../data/rows';
import { readToday } from '../today/today-data';
import { change } from '../change';
import { env } from '../env';
import type { LocalDate } from '../../domain/model';
import { nearestPendingSlot } from './timing';
import type { Sitting } from './sitting-types';

/** Records [sitting] of [practiceId] on its day. Returns the slot of its entry: negative for an extra, `NO_SLOT` for none. */
export const recordSitting = async (db: Db, sitting: Sitting, practiceId: number): Promise<Noted<number>> => {
  if (sitting.interrupted) return addInterrupted(db, env, practiceId, sitting.date, sitting.minutes);
  const data = await readToday(db, sitting.date);
  const row = data.rows.find((r) => r.practiceId === practiceId);
  const target = !row
    ? undefined
    : sitting.slot && sitting.slot.practiceId === practiceId
      ? row.slots.find((s) => s.slotId === sitting.slot?.slotId)
      : nearestPendingSlot(row, sitting.startMinute);
  if (!target) return addExtra(db, env, practiceId, sitting.date, sitting.minutes);
  const noted = await answerInApp(db, env, {
    practiceId,
    date: sitting.date,
    slotId: target.slotId,
    status: 'COMPLETED',
    occurrenceId: target.occurrenceId,
    minutes: sitting.minutes,
  });
  return { value: target.slotId ?? NO_SLOT, record: noted.record };
};

/** Records a sitting that ran out or was stopped, as one change of the data. */
export const recordEnded = (sitting: Sitting, practiceId: number): Promise<number> =>
  change((db) => recordSitting(db, sitting, practiceId));

/**
 * Counts a stopped sitting towards the goal: it is recorded as one that ran out, and the stopped entry is taken away.
 * A note of the stopped entry is kept with it.
 */
export const countInStopped = (
  sitting: Sitting,
  practiceId: number,
  stoppedSlot: number,
  note: string | null,
): Promise<number> =>
  change(async (db) => {
    const noted = await recordSitting(db, { ...sitting, interrupted: false }, practiceId);
    const slotId = noted.value;
    await deleteSittings(db, env, practiceId, sitting.date, [stoppedSlot]);
    if (note !== null) await setSittingNotes(db, practiceId, sitting.date, new Map([[slotId, note]]));
    return { value: slotId, record: noted.record };
  });

/** Reads a practice, as it is now; `null` when it is gone. */
export const readPractice = (practiceId: number): Promise<PracticeRow | null> =>
  write((db) => findPractice(db.exec, practiceId));

/** Writes the note of a sitting's entry; an empty note takes it away. */
export const writeNote = (practiceId: number, date: LocalDate, slotId: number, text: string): Promise<void> =>
  write((db) => setSittingNotes(db, practiceId, date, new Map([[slotId, text]])));

/** Makes the minutes of a sitting's entry [minutes], as the owner adds the time sat after its end. */
export const writeMinutes = (practiceId: number, date: LocalDate, slotId: number, minutes: number): Promise<void> =>
  write((db) => correctSittingMinutes(db, practiceId, date, new Map([[slotId, minutes]])));
