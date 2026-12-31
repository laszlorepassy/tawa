// Port of MantraStats.kt, PracticeDays.kt, PracticePeriod.kt and NoteSearch.kt: what the Statistics and Mantras
// screens show, computed from rows that were read from the database.
import type { DoneRow, MalaDay, MalaPractice } from '../data/queries';
import { addDays, startOfWeek } from './dates';
import type { LocalDate, PracticeType } from './model';

/** Mantras on one mala. */
export const MANTRAS_PER_MALA = 108;
export const MANTRA_STATS_DAYS = 7;

export interface MantraDay {
  date: LocalDate;
  malas: number;
}

/**
 * One counted practice on the Mantras screen: `total` whole malas and `looseMantras` of the next one. `days` is the last
 * week, oldest first, today last; `todayExtras` of today's malas were said without a reminder. `history` is the last
 * week and every earlier day with malas, newest first. `balance` is the total before zero is made of a negative one.
 */
export interface MantraStats {
  practiceId: number;
  name: string;
  colorArgb: number;
  total: number;
  days: MantraDay[];
  looseMantras: number;
  todayExtras: number;
  history: MantraDay[];
  balance: number;
  mantraGoal: number | null;
}

/** The total is every recorded mala plus what the owner had before the app; the days are recorded ones only. */
export const mantraStats = (practices: MalaPractice[], recorded: MalaDay[], today: LocalDate): MantraStats[] =>
  practices.map((practice) => {
    const malas = new Map<LocalDate, MalaDay>();
    for (const day of recorded) if (day.practiceId === practice.id) malas.set(day.date, day);
    const days: MantraDay[] = [];
    for (let back = MANTRA_STATS_DAYS - 1; back >= 0; back--) {
      const date = addDays(today, -back);
      days.push({ date, malas: malas.get(date)?.malas ?? 0 });
    }
    const first = days[0]?.date ?? today;
    const earlier = [...malas.values()]
      .filter((d) => d.malas > 0 && d.date < first)
      .sort((a, b) => (a.date < b.date ? 1 : a.date > b.date ? -1 : 0))
      .map((d) => ({ date: d.date, malas: d.malas }));
    const balance = practice.malaOffset + [...malas.values()].reduce((sum, d) => sum + d.malas, 0);
    return {
      practiceId: practice.id,
      name: practice.name,
      colorArgb: practice.colorArgb,
      total: Math.max(balance, 0),
      days,
      looseMantras: practice.looseMantras,
      todayExtras: malas.get(today)?.extras ?? 0,
      history: [...[...days].reverse(), ...earlier],
      balance,
      mantraGoal: practice.mantraGoal,
    };
  });

/** The mantras of a practice: whole malas and the loose ones. */
export const mantrasOf = (stats: MantraStats): number => stats.total * MANTRAS_PER_MALA + stats.looseMantras;

/** The malas recorded on [date] (0 when none). */
export const malasOnDay = (stats: MantraStats, date: LocalDate): number =>
  stats.history.find((d) => d.date === date)?.malas ?? 0;

/** What the total becomes when [date] has [malas]. */
export const totalWith = (stats: MantraStats, date: LocalDate, malas: number): number =>
  Math.max(stats.balance - malasOnDay(stats, date) + malas, 0);

// ---- Practices of the days (PracticeDays.kt)

/** One timed sitting, or one that is not timed, of a day. `slotId` is that of its entry; a negative one is an extra. */
export interface DoneSitting {
  minuteOfDay: number | null;
  extra: boolean;
  minutes: number | null;
  interrupted: boolean;
  note: string | null;
  slotId: number;
}

/** One practice on one day: its sittings, or its malas. */
export interface PracticeOfDay {
  practiceId: number;
  name: string;
  colorArgb: number;
  type: PracticeType;
  sittings: DoneSitting[];
  malas: number;
}

export interface PracticeDay {
  date: LocalDate;
  practices: PracticeOfDay[];
}

/** What was done from [first] to [last], a week or a month. */
export interface PracticePeriod {
  first: LocalDate;
  last: LocalDate;
  practices: PracticeOfDay[];
}

/** The sittings sat to the end. */
export const completedOf = (p: PracticeOfDay): number => p.sittings.filter((s) => !s.interrupted).length;

/** The minutes of the sittings whose length is known, those stopped early too; `null` when none is. */
export const minutesOf = (p: PracticeOfDay): number | null => {
  const known = p.sittings.map((s) => s.minutes).filter((m): m is number => m !== null);
  return known.length > 0 ? known.reduce((sum, m) => sum + m, 0) : null;
};

const practiceOfDay = (rows: DoneRow[]): PracticeOfDay => {
  const first = rows[0];
  if (!first) throw new Error('A practice of a day has at least one row');
  return {
    practiceId: first.practiceId,
    name: first.name,
    colorArgb: first.colorArgb,
    type: first.practiceType,
    sittings: rows.map((r) => ({
      minuteOfDay: r.minuteOfDay,
      extra: r.slotId < 0,
      minutes: r.minutes,
      interrupted: r.interrupted,
      note: r.note,
      slotId: r.slotId,
    })),
    malas: rows.reduce((sum, r) => sum + (r.value ?? 0), 0),
  };
};

/** Groups the done rows (newest day first) by day and practice, in the order they come. */
export const practiceDays = (rows: DoneRow[]): PracticeDay[] => {
  const byDate = groupBy(rows, (r) => r.date);
  return [...byDate].map(([date, ofDay]) => ({
    date,
    practices: [...groupBy(ofDay, (r) => r.practiceId).values()].map(practiceOfDay),
  }));
};

/** Every practice that was done, once, as on its latest day. */
export const practicesOf = (days: PracticeDay[]): PracticeOfDay[] => {
  const seen = new Map<number, PracticeOfDay>();
  for (const day of days) for (const p of day.practices) if (!seen.has(p.practiceId)) seen.set(p.practiceId, p);
  return [...seen.values()];
};

/** The days with only these practices, without the days that had none of them. */
export const onlyOf = (days: PracticeDay[], practiceIds: ReadonlySet<number>): PracticeDay[] =>
  days
    .map((day) => ({ ...day, practices: day.practices.filter((p) => practiceIds.has(p.practiceId)) }))
    .filter((day) => day.practices.length > 0);

const totalsOf = (days: PracticeDay[]): PracticeOfDay[] => {
  const byPractice = groupBy(
    days.flatMap((d) => d.practices),
    (p) => p.practiceId,
  );
  return [...byPractice.entries()]
    .sort(([a], [b]) => a - b)
    .map(([, ofPractice]) => ({
      ...(ofPractice[0] as PracticeOfDay),
      sittings: ofPractice.flatMap((p) => p.sittings),
      malas: ofPractice.reduce((sum, p) => sum + p.malas, 0),
    }));
};

/** The weeks with something done, in the order of [days]; a week begins on the ISO day number [firstDay] (1 is Monday). */
export const practiceWeeks = (days: PracticeDay[], firstDay: number): PracticePeriod[] =>
  [...groupBy(days, (d) => startOfWeek(d.date, firstDay))].map(([first, ofWeek]) => ({
    first,
    last: addDays(first, 6),
    practices: totalsOf(ofWeek),
  }));

/** The months with something done, in the order of [days]. */
export const practiceMonths = (days: PracticeDay[]): PracticePeriod[] =>
  [...groupBy(days, (d) => d.date.slice(0, 7))].map(([month, ofMonth]) => {
    const [year = 0, mon = 1] = month.split('-').map(Number);
    const last = `${month}-${String(new Date(Date.UTC(year, mon, 0)).getUTCDate()).padStart(2, '0')}`;
    return { first: `${month}-01`, last, practices: totalsOf(ofMonth) };
  });

/**
 * The rows of a month's calendar: whole weeks from the ISO day number [firstDay]; `null` where a day belongs to
 * another month.
 */
export const calendarWeeks = (year: number, month: number, firstDay: number): (LocalDate | null)[][] => {
  const ym = `${year}-${String(month).padStart(2, '0')}`;
  const lastDay = `${ym}-${String(new Date(Date.UTC(year, month, 0)).getUTCDate()).padStart(2, '0')}`;
  const rows: (LocalDate | null)[][] = [];
  for (let week = startOfWeek(`${ym}-01`, firstDay); week <= lastDay; week = addDays(week, 7)) {
    rows.push(
      Array.from({ length: 7 }, (_, i) => {
        const day = addDays(week, i);
        return day.slice(0, 7) === ym ? day : null;
      }),
    );
  }
  return rows;
};

// ---- Note search (NoteSearch.kt)

/** The letters of Hungarian and of the usual transliterations, each with its plain one below it. */
const ACCENTED = 'áàâäāéèêëēíìîïīóòôöőōúùûüűūñṅṇṃḥśṣṭḍṛ';
const PLAIN = 'aaaaaeeeeeiiiiioooooouuuuuunnnmhsstdr';

const plain = (letter: string): string => {
  const at = ACCENTED.indexOf(letter);
  return at < 0 ? letter : (PLAIN[at] ?? letter);
};

/** So that what is typed without accents, or in small letters, is found too. */
const folded = (text: string): string => [...text.toLowerCase()].map(plain).join('');

/** What was written about one sitting, with its day and practice. */
export interface SittingNote {
  date: LocalDate;
  practice: PracticeOfDay;
  slotId: number;
  text: string;
}

/**
 * The notes in the order of the days (newest first). Only those are kept whose text or practice name has [query] in
 * it, with or without accents, in small or capital letters; a blank [query] keeps all of them.
 */
export const sittingNotes = (days: PracticeDay[], query = ''): SittingNote[] => {
  const sought = folded(query.trim());
  const all: SittingNote[] = [];
  for (const day of days) {
    for (const practice of day.practices) {
      for (const sitting of practice.sittings) {
        if (sitting.note !== null && sitting.note.trim() !== '') {
          all.push({ date: day.date, practice, slotId: sitting.slotId, text: sitting.note });
        }
      }
    }
  }
  return all.filter((n) => folded(n.text).includes(sought) || folded(n.practice.name).includes(sought));
};

const groupBy = <T, K>(items: T[], key: (item: T) => K): Map<K, T[]> => {
  const groups = new Map<K, T[]>();
  for (const item of items) {
    const k = key(item);
    const group = groups.get(k);
    if (group) group.push(item);
    else groups.set(k, [item]);
  }
  return groups;
};
