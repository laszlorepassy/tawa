// Port of TodayModel.kt, TodayProgress.kt and ReminderSegments.kt: the rows of the Today screen, their order, and the
// line under each practice's name. The reading of a day is `readTodaySnapshot`; the screen builds the rows with
// `buildTodayPracticeRow` and orders them with `orderTodayRows`.
import type { Db } from '../data/db';
import { entriesBetween, entriesOnDate, unresolvedOccurrences, type OccurrenceRow } from '../data/queries';
import { NO_SLOT, type EntryRow, type PracticeRow, type SlotRow } from '../data/rows';
import { localClock } from './dates';
import { type DailyGoal, type DayStatus, type Entry, type EntryStatus, type LocalDate, type PracticeType } from './model';
import { goalWeek, progressOn, rollupDay, weekProgressOn, type WeekProgress } from './progress';
import { resolveOccurrenceInstant } from './reminders';

const MINUTES_PER_DAY = 24 * 60;
const MIN_DAILY_GOAL = 1;

/** One reminder time of a practice on the Today screen, or the single untimed slot of a practice without times. */
export interface TodaySlot {
  /** `null` for a practice without any reminder time. */
  slotId: number | null;
  minuteOfDay: number | null;
  status: EntryStatus;
  /** The open occurrence of this time, if any: an answer closes it. */
  occurrenceId: number | null;
  /** The malas recorded, the length of the sitting if known, and what the owner says of it. */
  value?: number | null;
  minutes?: number | null;
  note?: string | null;
}

/** One practice of the Today screen. */
export interface TodayPracticeRow {
  practiceId: number;
  practiceName: string;
  dayStatus: DayStatus;
  colorArgb: number;
  slots: TodaySlot[];
  goal: DailyGoal;
  done: number;
  /** Of a practice with a weekly goal only. */
  week: WeekProgress | null;
}

/** The day's data of all practices, for [buildTodayPracticeRow]. */
export interface TodaySnapshot {
  entriesToday: EntryRow[];
  unresolvedOccurrences: OccurrenceRow[];
  today: LocalDate;
  /** Those of the week of [today], itself included; only the weekly goals look at them. */
  entriesWeek?: EntryRow[];
}

/** The goal of a practice: its daily one, or one a day with a weekly goal. */
export const goalOfPractice = (p: Pick<PracticeRow, 'dailyGoal' | 'weeklyGoal' | 'practiceType'>): DailyGoal => ({
  target: p.weeklyGoal === null ? p.dailyGoal : MIN_DAILY_GOAL,
  type: p.practiceType,
});

/** The goal is met for the day, or the week of a weekly goal. */
export const isGoalMet = (row: TodayPracticeRow): boolean =>
  row.dayStatus === 'ALL_COMPLETED' || row.week?.met === true;

/** Nothing more can be done for today itself: done, or every time is answered. */
export const isSettledToday = (row: TodayPracticeRow): boolean => {
  if (row.dayStatus === 'ALL_COMPLETED') return true;
  // A practice without a timer may be wanted more times a day than it has reminder times.
  const asksBeyondSlots = row.goal.type === 'UNTIMED' && row.goal.target > row.slots.length;
  return row.slots.every((s) => s.status !== 'UNKNOWN') && !asksBeyondSlots;
};

/** Nothing more is asked of this practice today: a met week asks nothing either. */
export const isSettled = (row: TodayPracticeRow): boolean => row.week?.met === true || isSettledToday(row);

/**
 * Whether "Begin" is offered for this time: an open time of a timed practice, of today. Whether a reminder occurrence
 * is open does not matter: without one the sitting answers the time directly.
 */
export const canBeginSitting = (slot: TodaySlot, type: PracticeType, isPastDay: boolean): boolean =>
  type === 'TIMED' && !isPastDay && slot.status === 'UNKNOWN';

/** The entry of the Today screen as the domain rollups read it. */
const domainEntry = (e: EntryRow): Entry => ({
  practiceId: e.practiceId,
  date: e.date,
  slotId: e.slotId,
  status: e.status,
  value: e.value,
  minutes: e.minutes,
});

const toTodaySlot = (
  slotId: number | null,
  minuteOfDay: number | null,
  entries: EntryRow[],
  occurrences: OccurrenceRow[],
): TodaySlot => {
  const stored = slotId ?? NO_SLOT;
  const entry = entries.find((e) => e.slotId === stored);
  const occurrence = occurrences.find((o) => o.slotId === stored);
  return {
    slotId,
    minuteOfDay,
    status: entry?.status ?? 'UNKNOWN',
    occurrenceId: occurrence?.id ?? null,
    value: entry?.value ?? null,
    minutes: entry?.minutes ?? null,
    note: entry?.note ?? null,
  };
};

/** One practice of Today: its day as `rollupDay` sees it, and each reminder time with its own answer. */
export const buildTodayPracticeRow = (
  practice: PracticeRow,
  slots: SlotRow[],
  snapshot: TodaySnapshot,
): TodayPracticeRow => {
  const goal = goalOfPractice(practice);
  const enabledSlots = slots.filter((s) => s.enabled);
  const entries = snapshot.entriesToday.filter((e) => e.practiceId === practice.id);
  const domainEntries = entries.map(domainEntry);
  const today = snapshot.today;
  const occurrences = snapshot.unresolvedOccurrences.filter(
    (o) => o.practiceId === practice.id && o.scheduledDate === today,
  );
  const slotRows =
    enabledSlots.length === 0
      ? [toTodaySlot(null, null, entries, occurrences)]
      : enabledSlots.map((slot) => toTodaySlot(slot.id, slot.minuteOfDay, entries, occurrences));
  return {
    practiceId: practice.id,
    practiceName: practice.name,
    dayStatus: rollupDay(today, goal, domainEntries),
    colorArgb: practice.colorArgb,
    slots: slotRows,
    goal,
    done: progressOn(goal, today, domainEntries).done,
    week:
      practice.weeklyGoal === null
        ? null
        : weekProgressOn(
            goal,
            today,
            practice.weeklyGoal,
            (snapshot.entriesWeek ?? snapshot.entriesToday)
              .filter((e) => e.practiceId === practice.id)
              .map(domainEntry),
          ),
  };
};

/** Where a row stands in the order of Today. */
type Placement =
  | { kind: 'now'; minuteOfDay: number | null }
  | { kind: 'later'; at: number }
  | { kind: 'done'; minuteOfDay: number | null };

/** The moment a reminder time of [today] rings, in the browser's zone; `null` without a time. */
const actionableAt = (slot: TodaySlot, today: LocalDate): number | null =>
  slot.minuteOfDay === null ? null : resolveOccurrenceInstant(today, slot.minuteOfDay);

const placementOf = (row: TodayPracticeRow, today: LocalDate, now: number): Placement => {
  const unanswered = row.slots.filter((s) => s.status === 'UNKNOWN');
  if (isSettled(row)) {
    return { kind: 'done', minuteOfDay: minimum(row.slots.map((s) => s.minuteOfDay)) };
  }
  const withTime = unanswered.map((slot) => ({ slot, at: actionableAt(slot, today) }));
  const overdueOrUntimed = withTime.filter(({ at }) => at === null || at <= now);
  // Every time answered and still more wanted: that may be done now, at no particular time.
  if (unanswered.length === 0 || overdueOrUntimed.length > 0) {
    const untimed =
      unanswered.length === 0 || overdueOrUntimed.some(({ slot }) => slot.minuteOfDay === null);
    const minute = minimum(overdueOrUntimed.map(({ slot }) => slot.minuteOfDay));
    return { kind: 'now', minuteOfDay: untimed ? null : minute };
  }
  // Whatever has no time was put under "now" above, so there is always one here.
  return { kind: 'later', at: Math.min(...withTime.flatMap(({ at }) => (at === null ? [] : [at]))) };
};

const minimum = (values: (number | null)[]): number | null => {
  const known = values.filter((v): v is number => v !== null);
  return known.length > 0 ? Math.min(...known) : null;
};

/**
 * What waits for an answer now comes first, then what does so later today, and last what is settled. Within each,
 * the rows are in the order of their times; those without a time come first.
 */
export const orderTodayRows = (rows: TodayPracticeRow[], today: LocalDate, now: number): TodayPracticeRow[] => {
  const placed = rows.map((row) => ({ row, placement: placementOf(row, today, now) }));
  const byMinute = (a: number | null, b: number | null): number =>
    a === null ? (b === null ? 0 : -1) : b === null ? 1 : a - b;
  const nowRows = placed
    .flatMap(({ row, placement }) => (placement.kind === 'now' ? [{ row, key: placement.minuteOfDay }] : []))
    .sort((a, b) => byMinute(a.key, b.key))
    .map((x) => x.row);
  const laterRows = placed
    .flatMap(({ row, placement }) => (placement.kind === 'later' ? [{ row, key: placement.at }] : []))
    .sort((a, b) => a.key - b.key)
    .map((x) => x.row);
  const doneRows = placed
    .flatMap(({ row, placement }) => (placement.kind === 'done' ? [{ row, key: placement.minuteOfDay }] : []))
    .sort((a, b) => byMinute(a.key, b.key))
    .map((x) => x.row);
  return [...nowRows, ...laterRows, ...doneRows];
};

/** The entries of a day and of its week, and the open occurrences, as the rows are built from. */
export const readTodaySnapshot = (db: Db, today: LocalDate): Promise<TodaySnapshot> =>
  db.transaction(async (exec) => {
    const week = goalWeek(today);
    return {
      entriesToday: await entriesOnDate(exec, today),
      unresolvedOccurrences: await unresolvedOccurrences(exec),
      today,
      entriesWeek: await entriesBetween(exec, week.from, week.to),
    };
  });

// ---- TodayProgress.kt

/** A practice's own line: `done` of its daily goal `target`, and the earliest unanswered reminder time still ahead. */
export interface ReminderProgress {
  done: number;
  target: number;
  /** `null` once the goal is met, or none is left (or the unanswered ones have no time). */
  nextMinuteOfDay: number | null;
}

/** How much of [date] is over, in minutes: all of a past day, none of a later one. */
export const minuteReached = (date: LocalDate, now: number): number => {
  const local = localClock(now);
  if (date < local.date) return MINUTES_PER_DAY;
  if (date > local.date) return 0;
  return local.minuteOfDay;
};

/**
 * Drives the "4 done · goal: 6 · next HH:MM" line under a practice's name. A reminder time is still next in its own
 * minute.
 */
export const reminderProgress = (row: TodayPracticeRow, minuteNow: number): ReminderProgress => {
  const next = row.slots
    .filter((s) => s.status === 'UNKNOWN')
    .map((s) => s.minuteOfDay)
    .filter((m): m is number => m !== null && m >= minuteNow);
  return {
    done: row.done,
    target: row.goal.target,
    nextMinuteOfDay: isGoalMet(row) ? null : minimum(next),
  };
};

// ---- ReminderSegments.kt

/** One segment per reminder of the day: lit once it is done. */
export const reminderSegmentsOf = (slots: TodaySlot[]): boolean[] => slots.map((s) => s.status === 'COMPLETED');
