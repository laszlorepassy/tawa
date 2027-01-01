// The sentences of the Today screen: the goal line of a practice, its reminder summary, the name of a day and the words
// of an answer. Ports of the texts of TodayPracticeRows.kt, TodaySlotStatusText.kt and TodayHeader.kt.
import type { EntryStatus, LocalDate } from '../../domain/model';
import { reminderProgress, type TodayPracticeRow, type TodaySlot } from '../../domain/today';
import { clockText } from '../practice/practice-texts';
import { language, t } from '../i18n.svelte';

/** "2 done · goal: 6", malas for a counted practice, or "2 / 3 this week" with a weekly goal. */
export const goalText = (row: TodayPracticeRow): string => {
  if (row.week) return t('week_progress', row.week.done, row.week.target);
  return row.goal.type === 'COUNT'
    ? t('today_goal_progress_malas', row.done, row.goal.target)
    : t('today_goal_progress', row.done, row.goal.target);
};

/** The goal, with the next open time of the day after it, if any. */
export const summaryText = (row: TodayPracticeRow, minuteNow: number): string => {
  const progress = reminderProgress(row, minuteNow);
  const goal = goalText(row);
  return progress.nextMinuteOfDay === null ? goal : t('today_goal_progress_next', goal, clockText(progress.nextMinuteOfDay));
};

/** The line under the name of a practice with one reminder time: its goal where it says more, and the open time. */
export const singleSlotLine = (row: TodayPracticeRow, slot: TodaySlot): string => {
  const parts: string[] = [];
  if (row.week !== null || row.goal.type === 'COUNT' || row.goal.target > 1) parts.push(goalText(row));
  if (slot.status === 'UNKNOWN' && slot.minuteOfDay !== null) parts.push(clockText(slot.minuteOfDay));
  return parts.join(' · ');
};

/** The time of a reminder, or the words for a time that has none. */
export const timeText = (minuteOfDay: number | null): string =>
  minuteOfDay === null ? t('web_today_no_time') : clockText(minuteOfDay);

/** What an answer is called. */
export const statusText = (status: EntryStatus): string => {
  switch (status) {
    case 'COMPLETED':
      return t('today_slot_completed');
    case 'MISSED':
      return t('today_slot_declined');
    case 'SKIPPED':
      return t('today_slot_skipped');
    case 'UNKNOWN':
      return t('today_slot_pending');
  }
};

/** The mark at the end of a row: a tick once the goal is met, a dash where every time is a "No" or a skip. */
export const markOf = (row: TodayPracticeRow): EntryStatus | null => {
  if (row.dayStatus === 'ALL_COMPLETED' || row.week?.met === true) return 'COMPLETED';
  const last = row.slots.at(-1);
  if (last && row.slots.every((s) => s.status === 'MISSED' || s.status === 'SKIPPED')) return last.status;
  return null;
};

/** The day as the header shows it, in the language of the page, e.g. "Friday, January 1" or "január 1., péntek". */
export const dayLabel = (date: LocalDate): string =>
  new Intl.DateTimeFormat(language(), { weekday: 'long', month: 'long', day: 'numeric' }).format(
    new Date(`${date}T12:00:00`),
  );
