// The sentences of the practice screens, built from the same data as the screens: the line under a practice in the
// list, the detail of a template, and what a deletion takes with it. Ports of MantraTexts.kt, PracticeTemplates.kt
// and the texts of PracticeListScreen.kt and PracticeRemoval.kt.
import type { Db } from '../../data/db';
import { entryCountsByPractice, malaTotal } from '../../data/queries';
import type { PracticeRow } from '../../data/rows';
import { PRESETS, type PresetId, type PresetPractice } from '../../data/presets';
import { goalOfPractice, type TodayPracticeRow } from '../../domain/today';
import { malasOnDay, mantrasOf, type MantraStats } from '../../domain/stats';
import { language, plural, t } from '../i18n.svelte';

export const numberText = (n: number): string => new Intl.NumberFormat(language()).format(n);

/** A clock time in the language's own form. */
export const clockText = (minuteOfDay: number): string =>
  new Intl.DateTimeFormat(language(), { hour: 'numeric', minute: '2-digit' }).format(
    new Date(2000, 0, 1, Math.floor(minuteOfDay / 60), minuteOfDay % 60),
  );

/** "3 malas". */
export const malasText = (malas: number): string => plural('mantras_malas', malas, numberText(malas));

/** "3 / 12 malas" with a goal, else "3 malas". The goal is a daily one above one mala. */
const malasOfGoalText = (malas: number, goal: number | null): string =>
  goal === null ? malasText(malas) : t('mantras_malas_of_goal', malas, goal);

/** The goal of a practice as the counted ones show it: `null` when one mala a day is the whole of it. */
const malaGoalOf = (practice: PracticeRow): number | null => {
  const target = goalOfPractice(practice).target;
  return target > 1 ? target : null;
};

const doneText = (row: TodayPracticeRow | undefined): string => {
  if (row && row.goal.target > 1) return `${row.done} / ${row.goal.target}`;
  if (row && row.done > 0) return t('practice_done');
  return t('practice_not_done');
};

/** The one line under a practice in the list: its sittings or malas today, and the week if it has a weekly goal. */
export const practiceInfoText = (
  practice: PracticeRow,
  row: TodayPracticeRow | undefined,
  mantra: MantraStats | undefined,
  today: string,
): string => {
  const week = row?.week ? t('week_progress', row.week.done, row.week.target) : null;
  let line: string;
  if (practice.practiceType === 'TIMED') {
    line = week === null
      ? t('practice_list_timed', practice.timerMinutes, row?.done ?? 0, goalOfPractice(practice).target)
      : t('minutes_value', practice.timerMinutes);
  } else if (practice.practiceType === 'COUNT') {
    line = mantra ? mantraSummaryText(mantra, malaGoalOf(practice), today) : malasOfGoalText(row?.done ?? 0, malaGoalOf(practice));
  } else {
    line = t('practice_today', doneText(row));
  }
  return [line, week].filter((part): part is string => part !== null).join(' · ');
};

/** "Today: 3 / 12 malas. In all: 10 malas (1,080 mantras)", with a total goal the mantras show it too. */
const mantraSummaryText = (mantra: MantraStats, dailyGoal: number | null, today: string): string => {
  const todayMalas = malasOnDay(mantra, today);
  const count = numberText(mantrasOf(mantra));
  const ofGoal = mantra.mantraGoal === null ? count : `${count} / ${numberText(mantra.mantraGoal)}`;
  return `${t('mantra_today', malasOfGoalText(todayMalas, dailyGoal))}. ${t('mantra_total', malasText(mantra.total), ofGoal)}`;
};

/** What a deletion takes with the practice: all its malas, or else its records. Read from the database. */
export const deleteBodyOf = async (
  db: Db,
  practice: Pick<PracticeRow, 'id' | 'practiceType'>,
): Promise<string> => {
  if (practice.practiceType === 'COUNT') {
    const total = await malaTotal(db.exec, practice.id);
    if (total === null) throw new Error(`Practice ${practice.id} not found`);
    return t('mantras_delete_body', malasText(total));
  }
  const counts = await entryCountsByPractice(db.exec);
  const entries = counts.find((c) => c.practiceId === practice.id)?.count ?? 0;
  return plural('practice_delete_dialog_body', entries, entries);
};

/** The name of a template and what the form is filled with, read from the same data that fills it. */
export const presetDetailText = (id: PresetId): string => {
  const p: PresetPractice = PRESETS[id];
  const first = p.reminders[0] ?? 0;
  const last = p.reminders[p.reminders.length - 1] ?? first;
  if (p.type === 'TIMED' && p.reminders.length === 1) return t('presets_detail_timed_once', p.timerMinutes, clockText(first));
  if (p.type === 'TIMED' && p.reminders.length === 2) {
    return t('presets_detail_timed_twice', p.timerMinutes, clockText(first), clockText(last));
  }
  if (p.type === 'TIMED') {
    return t('presets_detail_timed', p.timerMinutes, p.reminders.length, clockText(first), clockText(last));
  }
  if (p.mantraGoal !== null) return t('presets_detail_ngondro', numberText(p.mantraGoal), clockText(first));
  if (p.type === 'UNTIMED') return t('presets_detail_untimed');
  return t('presets_detail_count', clockText(first));
};

