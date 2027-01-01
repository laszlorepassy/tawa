// The sentences of the page of a practice: what was done on a day, its sittings, the malas and the mantras. Ports of the
// texts of PracticeDayList.kt, PracticeChart.kt, MantraTexts.kt and PracticeFacts in PracticePage.kt.
import { language, plural, t } from '../i18n.svelte';
import { weekdayName } from '../weekday';
import { malasText, numberText, clockText } from '../practice/practice-texts';
import { addDays } from '../../domain/dates';
import type { LocalDate, PracticeType } from '../../domain/model';
import { MANTRAS_PER_MALA, completedOf, malasOnDay, mantrasOf, minutesOf, type DoneSitting, type MantraStats, type PracticeDay, type PracticeOfDay } from '../../domain/stats';
import type { ChartMeasure, ChartStep } from '../../domain/chart';

const SEPARATOR = ' · ';

/** A day as a whole: "Thursday, December 31, 2026". */
export const dayTitle = (date: LocalDate): string =>
  new Intl.DateTimeFormat(language(), { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' }).format(
    new Date(`${date}T12:00:00`),
  );

/** A day in a short form: "Dec 31". */
export const shortDay = (date: LocalDate): string =>
  new Intl.DateTimeFormat(language(), { month: 'short', day: 'numeric' }).format(new Date(`${date}T12:00:00`));

/** The first day of a week or a month to its last: "Dec 28 – Jan 3". */
export const rangeText = (first: LocalDate, last: LocalDate): string => `${shortDay(first)} – ${shortDay(last)}`;

/** A month by its name and year: "December 2026". */
export const monthTitle = (first: LocalDate): string =>
  new Intl.DateTimeFormat(language(), { year: 'numeric', month: 'long' }).format(new Date(`${first}T12:00:00`));

/** The label of a bar: a day number, a short date for a week, or a short month name. */
export const barLabel = (first: LocalDate, step: ChartStep): string => {
  const date = new Date(`${first}T12:00:00`);
  const lang = language();
  if (step === 'DAY') return new Intl.DateTimeFormat(lang, { day: 'numeric' }).format(date);
  if (step === 'WEEK') return shortDay(first);
  return new Intl.DateTimeFormat(lang, { month: 'short' }).format(date);
};

/** The weekday of a day in its narrowest form, for the bars of a day. */
export const weekdayLabel = (date: LocalDate): string =>
  weekdayName(new Date(`${date}T12:00:00`), language(), { weekday: 'narrow' });

/** What the chart's measure is called. */
export const measureLabel = (measure: ChartMeasure): string =>
  t(measure === 'MINUTES' ? 'stats_chart_minutes' : measure === 'MALAS' ? 'stats_chart_malas' : 'stats_chart_times');

/** What the bars of a measure amount to, for the one who cannot see them: "Dec 31: 10 min". */
export const barAmountText = (amount: number, measure: ChartMeasure): string => {
  if (measure === 'MINUTES') return t('minutes_value', amount);
  if (measure === 'MALAS') return malasText(amount);
  return plural('markdown_times', amount, amount);
};

/** What was done of a practice on a day, in a line: "3 sittings · 25 min", "5 malas", "2 times", or "Done". */
export const amountText = (p: PracticeOfDay): string | null => {
  if (p.type === 'TIMED') {
    const completed = completedOf(p);
    const minutes = minutesOf(p);
    const parts = [
      completed > 0 ? plural('markdown_sittings', completed, completed) : null,
      minutes !== null ? t('minutes_value', minutes) : null,
    ].filter((part): part is string => part !== null);
    return parts.join(SEPARATOR);
  }
  if (p.type === 'UNTIMED') {
    const completed = completedOf(p);
    if (completed === 0) return t('stats_interrupted');
    // It is listed because it was done.
    if (completed === 1) return null;
    return plural('markdown_times', completed, completed);
  }
  if (p.malas > 0) return malasText(p.malas);
  return t('stats_done');
};

/** What tells a sitting from the others of its day; `null` for one without a reminder time. */
export const sittingName = (s: DoneSitting): string | null => {
  if (s.interrupted) return t('stats_interrupted');
  if (s.minuteOfDay !== null) return clockText(s.minuteOfDay);
  if (s.extra) return t('stats_extra');
  return null;
};

/** "7:00 (10 min) · 12:00 · without a reminder (15 min)"; the lengths only for a timed practice. */
export const sittingsText = (p: PracticeOfDay): string | null => {
  if (p.type === 'COUNT') return null;
  const timed = p.type === 'TIMED';
  const texts = p.sittings
    .filter((s) => timed || !s.interrupted)
    .map((s) => {
      const which = sittingName(s);
      const length = timed && s.minutes !== null ? t('minutes_value', s.minutes) : null;
      if (which !== null && length !== null) return `${which} (${length})`;
      return which ?? length;
    })
    .filter((text): text is string => text !== null);
  return texts.length > 0 ? texts.join(SEPARATOR) : null;
};

/** The word on the pencil of a day: what can be changed of a practice. */
export const changeLabelOf = (type: PracticeType): string =>
  t(type === 'TIMED' ? 'stats_change_minutes' : type === 'COUNT' ? 'mantras_change' : 'stats_change_times');

/** "2 times · 150 min" over the last week of a practice, or "2 times" without a known length. */
export const weekText = (days: PracticeDay[], today: LocalDate): string => {
  const since = addDays(today, -7);
  const week = days.filter((d) => d.date > since).flatMap((d) => d.practices);
  const done = week.reduce((sum, p) => sum + completedOf(p), 0);
  const minutes = week.reduce((sum, p) => sum + (minutesOf(p) ?? 0), 0);
  const times = plural('practice_times', done, done);
  return minutes === 0 ? times : `${times}${SEPARATOR}${t('minutes_value', minutes)}`;
};

/** What there is of the sittings of today against the daily goal, in a sentence. */
export const sittingsTodaySentence = (done: number, goal: number): string => {
  if (goal <= 1 && done === 0) return t('sittings_today_none');
  if (goal <= 1) return plural('sittings_today', done, done);
  if (done === 0) return t('sittings_today_none_of_goal', goal);
  if (done < goal) return t('sittings_today_of_goal', done, goal);
  if (done === goal) return t('sittings_today_goal', goal);
  return t('sittings_today_over_goal', done, goal);
};

/** "3 / 12 malas", or without a goal "3 malas". */
export const malasOfGoalText = (malas: number, goal: number | null): string =>
  goal === null ? malasText(malas) : t('mantras_malas_of_goal', malas, goal);

/** Today and in all, of a counted practice: "Today: 3 malas. In all: 10 malas (1,080 mantras)". */
export const mantraSummary = (mantra: MantraStats, dailyGoal: number | null, today: LocalDate): string => {
  const count = numberText(mantrasOf(mantra));
  const ofGoal = mantra.mantraGoal === null ? count : `${count} / ${numberText(mantra.mantraGoal)}`;
  return `${t('mantra_today', malasOfGoalText(malasOnDay(mantra, today), dailyGoal))}. ${t('mantra_total', malasText(mantra.total), ofGoal)}`;
};

/** When a counted practice with a total goal is expected to reach it: "At this pace the goal is reached around December 2026." */
export const goalEstimateText = (date: LocalDate): string => t('mantra_goal_estimate', monthTitle(date));

/** The count of the mala being counted, in a sentence. */
export const looseSentence = (loose: number): string => {
  const goal = MANTRAS_PER_MALA;
  if (loose === 0) return t('count_total_none_of_goal', outOf(goal));
  if (loose < goal) return t('count_total_of_goal', numberText(loose), outOf(goal));
  if (loose === goal) return t('count_total_goal', withArticle(goal));
  return t('count_total_over_goal', numberText(loose), numberText(goal));
};

/** The number with the ending its language puts after "out of": in Hungarian it follows the last vowel. */
const outOf = (number: number): string => t(endsWithBackVowel(number) ? 'number_out_of_back' : 'number_out_of', numberText(number));

/** Whether the Hungarian name of a [number] above zero ends like "három", "húsz", "száz" or "millió", not like "öt". */
export const endsWithBackVowel = (number: number): boolean => {
  const digits = String(number);
  const zeros = digits.length - digits.replace(/0+$/, '').length;
  const last = digits.charAt(digits.length - 1 - zeros);
  switch (zeros) {
    case 0:
      return '368'.includes(last);
    case 1:
      return '2368'.includes(last);
    case 2:
      return true;
    default:
      // "ezer", then "millió" and "milliárd".
      return zeros >= 6;
  }
};

/** The number with the article its language puts before it: "az" before those beginning with "öt", "egy" or "ezer". */
const withArticle = (number: number): string => {
  const digits = String(number);
  const first = digits.charAt(0);
  const beginsWithVowel = first === '5' || (first === '1' && digits.length % 3 === 1);
  return t(beginsWithVowel ? 'number_the_vowel' : 'number_the', numberText(number));
};

