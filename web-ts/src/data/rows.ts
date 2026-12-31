// The rows of the database, column for column as in Entities.kt. Nullable columns are `null`, never missing.
import type { Entry, EntryStatus, LocalDate, PracticeType } from '../domain/model';

/** `slotId` of an entry that belongs to no reminder time. */
export const NO_SLOT = 0;

export interface PracticeRow {
  id: number;
  name: string;
  colorArgb: number;
  notes: string | null;
  archived: boolean;
  archivedAt: LocalDate | null;
  /** ISO instant, as text. */
  createdAt: string;
  timerMinutes: number;
  practiceType: PracticeType;
  dailyGoal: number;
  malaOffset: number;
  mantraOrder: number | null;
  looseMantras: number;
  mantraGoal: number | null;
  weeklyGoal: number | null;
}

export interface SlotRow {
  id: number;
  practiceId: number;
  minuteOfDay: number;
  enabled: boolean;
  /** The length of a sitting begun at this time, when it has one of its own; `null` or missing is none. */
  timerMinutes?: number | null;
}

export interface EntryRow {
  practiceId: number;
  date: LocalDate;
  slotId: number;
  status: EntryStatus;
  value: number | null;
  answeredAt: string;
  source: string;
  minutes: number | null;
  minuteOfDay: number | null;
  note: string | null;
}

/** All that a backup carries of the database. */
export interface Data {
  practices: PracticeRow[];
  slots: SlotRow[];
  entries: EntryRow[];
}

/** An entry row as the domain sees it: no slot is `null`, not `NO_SLOT`. */
export const entryOfRow = (e: EntryRow): Entry => ({
  practiceId: e.practiceId,
  date: e.date,
  slotId: e.slotId === NO_SLOT ? null : e.slotId,
  status: e.status,
  value: e.value,
  minutes: e.minutes,
});
