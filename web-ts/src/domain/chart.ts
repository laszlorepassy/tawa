// Port of the bars of PracticeChart.kt (`chartBars`, `measuresOf`): the last days, weeks or months of one practice, as
// the numbers of each bar.
import { addDays, startOfWeek } from './dates';
import type { LocalDate, PracticeType } from './model';
import { completedOf, minutesOf, type PracticeDay, type PracticeOfDay } from './stats';

export type ChartStep = 'DAY' | 'WEEK' | 'MONTH';
export type ChartMeasure = 'MINUTES' | 'MALAS' | 'TIMES';

/** How many bars a step shows: as many as fit a phone's width, most of them. */
export const CHART_BARS: Record<ChartStep, number> = { DAY: 14, WEEK: 8, MONTH: 6 };

/** What was done in one day, week or month, from [first] on. */
export interface ChartBar {
  first: LocalDate;
  minutes: number;
  malas: number;
  times: number;
}

/** The first day of the month of [date], moved by [months]. */
const monthStart = (date: LocalDate, months: number): LocalDate => {
  const [year = 1970, month = 1] = date.split('-').map(Number);
  return new Date(Date.UTC(year, month - 1 + months, 1)).toISOString().slice(0, 10);
};

const startOf = (date: LocalDate, step: ChartStep, firstDay: number): LocalDate =>
  step === 'DAY' ? date : step === 'WEEK' ? startOfWeek(date, firstDay) : `${date.slice(0, 7)}-01`;

/** The last [count] bars up to [today], oldest first; those without anything done are bars too. */
export const chartBars = (
  days: PracticeDay[],
  step: ChartStep,
  today: LocalDate,
  firstDay: number,
  count: number,
): ChartBar[] => {
  const done = new Map<LocalDate, PracticeOfDay[]>();
  for (const day of days) {
    const key = startOf(day.date, step, firstDay);
    done.set(key, [...(done.get(key) ?? []), ...day.practices]);
  }
  const bars: ChartBar[] = [];
  for (let back = count - 1; back >= 0; back--) {
    const first =
      step === 'DAY'
        ? addDays(today, -back)
        : step === 'WEEK'
          ? addDays(startOfWeek(today, firstDay), -7 * back)
          : monthStart(today, -back);
    const practices = done.get(first) ?? [];
    bars.push({
      first,
      minutes: practices.reduce((sum, p) => sum + (minutesOf(p) ?? 0), 0),
      malas: practices.reduce((sum, p) => sum + p.malas, 0),
      times: practices.reduce((sum, p) => sum + completedOf(p), 0),
    });
  }
  return bars;
};

export const amountOf = (bar: ChartBar, measure: ChartMeasure): number =>
  measure === 'MINUTES' ? bar.minutes : measure === 'MALAS' ? bar.malas : bar.times;

/**
 * What the chart of a practice can count, the first shown at first. A timed practice counts its sittings, and its
 * minutes where they were measured; a counted one its malas; the others their times.
 */
export const measuresOf = (type: PracticeType, days: PracticeDay[]): ChartMeasure[] => {
  if (type === 'COUNT') return ['MALAS'];
  if (type === 'UNTIMED') return ['TIMES'];
  const measured = days.some((d) => d.practices.some((p) => minutesOf(p) !== null));
  return measured ? ['TIMES', 'MINUTES'] : ['TIMES'];
};
