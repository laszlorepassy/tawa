import type { Instant, LocalDate } from './model';

const MS_PER_DAY = 86_400_000;

/** The day as UTC midnight, so that daylight saving cannot shift it. */
const utcMs = (date: LocalDate): number => {
  const [y = 0, m = 1, d = 1] = date.split('-').map(Number);
  return Date.UTC(y, m - 1, d);
};

const fromUtcMs = (ms: number): LocalDate => new Date(ms).toISOString().slice(0, 10);

export const addDays = (date: LocalDate, days: number): LocalDate =>
  fromUtcMs(utcMs(date) + days * MS_PER_DAY);

/** Whole days from [from] to [to]; negative when [to] is earlier. */
export const daysBetween = (from: LocalDate, to: LocalDate): number =>
  Math.round((utcMs(to) - utcMs(from)) / MS_PER_DAY);

/** ISO day number: Monday is 1, Sunday is 7. */
export const isoDayNumber = (date: LocalDate): number => {
  const weekday = new Date(utcMs(date)).getUTCDay();
  return weekday === 0 ? 7 : weekday;
};

/** The first day of the week of [date], which begins on the ISO day number [firstDay]. */
export const startOfWeek = (date: LocalDate, firstDay: number): LocalDate =>
  addDays(date, -((((isoDayNumber(date) - firstDay) % 7) + 7) % 7));

/** The local date and minute of the day the browser's clock shows at [instant]. */
export const localClock = (instant: Instant): { date: LocalDate; minuteOfDay: number } => {
  const d = new Date(instant);
  const pad = (n: number) => String(n).padStart(2, '0');
  return {
    date: `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`,
    minuteOfDay: d.getHours() * 60 + d.getMinutes(),
  };
};
