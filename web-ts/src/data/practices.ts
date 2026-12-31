// Port of PracticeRepository.kt and PracticeOrder.kt: creates, edits, archives and deletes practices with their
// reminder times, and keeps the order of the list. Every change is one transaction; the `...In` functions take the
// `exec` of a transaction the caller already has.
import { localClock } from '../domain/dates';
import { MAX_TIMER_MINUTES, MIN_TIMER_MINUTES, type PracticeType } from '../domain/model';
import type { Db, Exec } from './db';
import { type Env, isoInstant, replanIn } from './planner';
import {
  addMalas,
  deleteEntriesOfSlot,
  deleteOccurrence,
  deleteSlot,
  entriesOfSlot,
  findPractice,
  insertEntry,
  insertPractice,
  insertSlot,
  nextExtraSlotId,
  occurrencesOfPractice,
  deletePractice as deletePracticeRow,
  setPracticeOrder,
  setTimerMinutes as setTimerMinutesRow,
  slotsOfPractice,
  slotTime,
  updatePractice as updatePracticeRow,
  updateSlot,
} from './queries';
import type { PracticeRow } from './rows';

/** What the editor gives of a new practice. The creation time is the clock's. */
export interface NewPractice {
  name: string;
  colorArgb: number;
  notes: string | null;
  timerMinutes: number;
  practiceType: PracticeType;
  dailyGoal: number;
  mantraGoal: number | null;
  weeklyGoal: number | null;
}

/** What the editor may change of a practice. Its archive, creation date, order, malas and sitting length stay. */
export type PracticeEdit = Omit<NewPractice, 'timerMinutes'> & { id: number };

/** A reminder time as the editor gives it. `id` 0 is a new one. */
export interface SlotInput {
  id: number;
  minuteOfDay: number;
  enabled: boolean;
}

/** Inside a transaction: inserts a practice with its reminder times, and plans them. Returns its id. */
export const insertPracticeIn = async (
  exec: Exec,
  env: Env,
  p: NewPractice,
  slots: SlotInput[] = [],
  earlierMalas: number | null = null,
): Promise<number> => {
  const id = await insertPractice(exec, {
    id: 0,
    name: p.name,
    colorArgb: p.colorArgb,
    notes: p.notes,
    archived: false,
    archivedAt: null,
    createdAt: isoInstant(env.now()),
    timerMinutes: p.timerMinutes,
    practiceType: p.practiceType,
    dailyGoal: p.dailyGoal,
    malaOffset: earlierMalas ?? 0,
    mantraOrder: null,
    looseMantras: 0,
    mantraGoal: p.mantraGoal,
    weeklyGoal: p.weeklyGoal,
  });
  await syncSlotsIn(exec, env, id, slots);
  await replanIn(exec, env);
  return id;
};

/** Creates a practice with its reminder times. [earlierMalas] is given only when the owner set it. */
export const createPractice = (
  db: Db,
  env: Env,
  p: NewPractice,
  slots: SlotInput[] = [],
  earlierMalas: number | null = null,
): Promise<number> => db.transaction((exec) => insertPracticeIn(exec, env, p, slots, earlierMalas));

/**
 * Saves the edited practice and its reminder times. What the editor does not know is kept. [earlierMalas] is `null`
 * unless it was changed: another device may have changed it since the form was opened.
 */
export const editPractice = (
  db: Db,
  env: Env,
  edit: PracticeEdit,
  slots: SlotInput[] = [],
  earlierMalas: number | null = null,
): Promise<void> =>
  db.transaction(async (exec) => {
    const stored = await findPractice(exec, edit.id);
    if (stored) {
      await updatePracticeRow(exec, {
        ...stored,
        name: edit.name,
        colorArgb: edit.colorArgb,
        notes: edit.notes,
        practiceType: edit.practiceType,
        dailyGoal: edit.dailyGoal,
        mantraGoal: edit.mantraGoal,
        weeklyGoal: edit.weeklyGoal,
        malaOffset: earlierMalas ?? stored.malaOffset,
      });
    }
    await syncSlotsIn(exec, env, edit.id, slots);
    await replanIn(exec, env);
  });

/** Archives or un-archives a practice. The days spent archived are not filled in afterwards. */
export const setArchived = (db: Db, env: Env, practiceId: number, archived: boolean): Promise<void> =>
  db.transaction(async (exec) => {
    const existing = await findPractice(exec, practiceId);
    if (!existing) throw new Error(`Practice ${practiceId} not found`);
    await updatePracticeRow(exec, {
      ...existing,
      archived,
      archivedAt: archived ? localClock(env.now()).date : null,
    });
    await replanIn(exec, env);
  });

/** Sets how long the sittings of a practice are, within the limits; the owner's choice on its page. */
export const setPracticeTimer = (db: Db, practiceId: number, minutes: number): Promise<void> =>
  setTimerMinutesRow(db.exec, practiceId, Math.min(Math.max(minutes, MIN_TIMER_MINUTES), MAX_TIMER_MINUTES));

/** The malas from before the app: fewer than none, which former versions could leave, count as none. */
export const findEarlierMalas = async (db: Db, practiceId: number): Promise<number> => {
  const practice = await findPractice(db.exec, practiceId);
  return Math.max(practice?.malaOffset ?? 0, 0);
};

/**
 * Removes a reminder time. What was done at it stays, as extra sittings or malas of its days with the time it had;
 * only its "No" and "Skip" answers go.
 */
export const deleteReminderSlot = (db: Db, env: Env, practiceId: number, slotId: number): Promise<void> =>
  db.transaction((exec) => removeSlot(exec, env, practiceId, slotId));

const removeSlot = async (exec: Exec, env: Env, practiceId: number, slotId: number): Promise<void> => {
  const time = await slotTime(exec, slotId);
  for (const entry of await entriesOfSlot(exec, practiceId, slotId)) {
    if (entry.status !== 'COMPLETED') continue;
    if (entry.value !== null) {
      await addMalas(exec, practiceId, entry.date, entry.value);
      continue;
    }
    const extraId = await nextExtraSlotId(exec, practiceId, entry.date);
    await insertEntry(exec, { ...entry, slotId: extraId, minuteOfDay: entry.minuteOfDay ?? time });
  }
  await deleteEntriesOfSlot(exec, practiceId, slotId);
  for (const occ of (await occurrencesOfPractice(exec, practiceId)).filter((o) => o.slotId === slotId)) {
    await env.alarms.cancel(occ.id);
    await deleteOccurrence(exec, occ.id);
  }
  await deleteSlot(exec, slotId);
};

/**
 * Deletes the practice with its reminder times, entries and occurrences (the cascade). Its alarms are cancelled after
 * the deletion, from the occurrences listed before it.
 */
export const deletePractice = async (db: Db, env: Env, practiceId: number): Promise<void> => {
  const armedIds = (await occurrencesOfPractice(db.exec, practiceId)).map((o) => o.id);
  await db.transaction((exec) => deletePracticeRow(exec, practiceId));
  for (const id of armedIds) await env.alarms.cancel(id);
};

/** Makes the reminder times of a practice the given ones, inside a transaction. */
const syncSlotsIn = async (exec: Exec, env: Env, practiceId: number, slots: SlotInput[]): Promise<void> => {
  const stored = new Map((await slotsOfPractice(exec, practiceId)).map((s) => [s.id, s]));
  const kept = new Set(slots.map((s) => s.id));
  for (const id of stored.keys()) {
    if (!kept.has(id)) await removeSlot(exec, env, practiceId, id);
  }
  // Two reminders may trade times, and no two rows may have the same one even for a moment.
  for (const slot of slots) {
    const old = stored.get(slot.id);
    if (old && old.minuteOfDay !== slot.minuteOfDay) await updateSlot(exec, { ...old, minuteOfDay: -old.id });
  }
  for (const slot of slots) {
    const row = { id: slot.id, practiceId, minuteOfDay: slot.minuteOfDay, enabled: slot.enabled };
    if (slot.id === 0) await insertSlot(exec, row);
    else await updateSlot(exec, row);
  }
};

/** Lists the practices in the order of [practiceIds]; a practice not listed keeps its place among the others. */
export const arrangePractices = (db: Db, practiceIds: number[]): Promise<void> =>
  db.transaction(async (exec) => {
    for (const [place, practiceId] of practiceIds.entries()) await setPracticeOrder(exec, practiceId, place);
  });
