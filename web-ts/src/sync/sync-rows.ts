// Port of Rows.kt: the rows of the tables as the sync contents, and back.
import type { EntryRow, PracticeRow, SlotRow } from '../data/rows';
import type { EntryContent, PracticeContent, SlotContent } from './items';
import { SYNC_KINDS } from './items';
import type { PracticeType, EntryStatus } from '../domain/model';

/** What `source` says of an answer given in the app. */
export const SOURCE_IN_APP = 'IN_APP';
export const COMPLETED = 'COMPLETED';

export const practiceContentOf = (row: PracticeRow): PracticeContent => ({
  type: 'practice',
  name: row.name,
  colorArgb: row.colorArgb,
  notes: row.notes,
  archived: row.archived,
  archivedAt: row.archivedAt,
  createdAt: row.createdAt,
  timerMinutes: row.timerMinutes,
  practiceType: row.practiceType,
  dailyGoal: row.dailyGoal,
  mantraOrder: row.mantraOrder,
  mantraGoal: row.mantraGoal,
  weeklyGoal: row.weeklyGoal,
});

export const practiceRowOf = (c: PracticeContent, id: number, malaOffset: number, looseMantras: number): PracticeRow => ({
  id,
  name: c.name,
  colorArgb: c.colorArgb,
  notes: c.notes,
  archived: c.archived,
  archivedAt: c.archivedAt,
  createdAt: c.createdAt,
  timerMinutes: c.timerMinutes,
  practiceType: c.practiceType as PracticeType,
  dailyGoal: c.dailyGoal,
  malaOffset,
  mantraOrder: c.mantraOrder,
  looseMantras,
  mantraGoal: c.mantraGoal,
  weeklyGoal: c.weeklyGoal,
});

export const slotContentOf = (row: SlotRow): SlotContent => ({
  type: 'slot',
  minuteOfDay: row.minuteOfDay,
  enabled: row.enabled,
  timerMinutes: row.timerMinutes ?? null,
});

export const slotRowOf = (c: SlotContent, id: number, practiceId: number): SlotRow => ({
  id,
  practiceId,
  minuteOfDay: c.minuteOfDay,
  enabled: c.enabled,
  timerMinutes: c.timerMinutes,
});

export const entryContentOf = (row: EntryRow): EntryContent => ({
  type: 'entry',
  date: row.date,
  status: row.status,
  value: row.value,
  answeredAt: row.answeredAt,
  source: row.source,
  minutes: row.minutes,
  minuteOfDay: row.minuteOfDay,
  note: row.note,
});

export const entryRowOf = (c: EntryContent, practiceId: number, slotId: number): EntryRow => ({
  practiceId,
  date: c.date,
  slotId,
  status: c.status as EntryStatus,
  value: c.value,
  answeredAt: c.answeredAt,
  source: c.source,
  minutes: c.minutes,
  minuteOfDay: c.minuteOfDay,
  note: c.note,
});

/** A row of the malas said without a reminder, or at one deleted since (`EntryEntity.isMalaDay`). */
export const isMalaDayRow = (row: EntryRow): boolean => row.slotId < 0 && row.value !== null;

/** The order of kinds, as the sync sorts by it. */
export const kindIndex = (kind: string): number => SYNC_KINDS.indexOf(kind as (typeof SYNC_KINDS)[number]);
