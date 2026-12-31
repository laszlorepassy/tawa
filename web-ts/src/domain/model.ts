/** `YYYY-MM-DD`, as it is stored; such texts compare in date order with `<`. */
export type LocalDate = string;
/** Milliseconds since 1970. */
export type Instant = number;

export const DEFAULT_TIMER_MINUTES = 5;
export const MIN_TIMER_MINUTES = 1;
export const MAX_TIMER_MINUTES = 180;
export const MIN_DAILY_GOAL = 1;
export const MAX_DAILY_GOAL = 108;
export const MAX_SUGGESTED_DAILY_GOAL = 6;
export const MIN_WEEKLY_GOAL = 1;
export const MAX_WEEKLY_GOAL = 7;
export const MAX_MANTRA_GOAL = 99_999_999;

export type PracticeType = 'TIMED' | 'COUNT' | 'UNTIMED';
export const PRACTICE_TYPES: readonly PracticeType[] = ['TIMED', 'COUNT', 'UNTIMED'];
export type EntryStatus = 'COMPLETED' | 'MISSED' | 'SKIPPED' | 'UNKNOWN';
export type DayStatus = 'ALL_COMPLETED' | 'PARTIAL' | 'ALL_SKIPPED' | 'PENDING';

export interface DailyGoal {
  target: number;
  type: PracticeType;
}

export interface Practice {
  id: number;
  name: string;
  colorArgb: number;
  notes: string | null;
  archived: boolean;
  archivedAt: LocalDate | null;
  createdAt: Instant;
  timerMinutes: number;
  practiceType: PracticeType;
  dailyGoal: number;
  mantraGoal: number | null;
  weeklyGoal: number | null;
}

export interface ReminderSlot {
  id: number;
  practiceId: number;
  minuteOfDay: number;
  enabled: boolean;
}

export interface Entry {
  practiceId: number;
  date: LocalDate;
  slotId: number | null;
  status: EntryStatus;
  value?: number | null;
  answeredAt?: Instant | null;
  minutes?: number | null;
}

/** A sitting stopped before its end: its minutes count, but it is no sitting done. */
export const interrupted = (e: Entry): boolean => e.status === 'SKIPPED' && e.slotId != null && e.slotId < 0;

export const goalOf = (p: Pick<Practice, 'weeklyGoal' | 'dailyGoal' | 'practiceType'>): DailyGoal => ({
  target: p.weeklyGoal == null ? p.dailyGoal : MIN_DAILY_GOAL,
  type: p.practiceType,
});

export const suggestedDailyGoal = (reminderCount: number): number =>
  Math.min(Math.max(reminderCount, MIN_DAILY_GOAL), MAX_SUGGESTED_DAILY_GOAL);
