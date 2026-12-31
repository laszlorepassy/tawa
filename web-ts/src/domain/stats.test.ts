import { describe, expect, test } from 'vitest';
import type { DoneRow, MalaDay, MalaPractice } from '../data/queries';
import { addDays } from './dates';
import {
  calendarWeeks,
  completedOf,
  mantrasOf,
  mantraStats,
  minutesOf,
  malasOnDay,
  practiceDays,
  practiceMonths,
  practiceWeeks,
  sittingNotes,
  totalWith,
  type PracticeDay,
  type PracticeOfDay,
} from './stats';

const done = (date: string, practiceId: number, slotId = 0, minuteOfDay: number | null = null, minutes: number | null = null, extra: Partial<DoneRow> = {}): DoneRow => ({
  practiceId,
  name: `Practice ${practiceId}`,
  colorArgb: 0,
  practiceType: 'TIMED',
  date,
  slotId,
  minuteOfDay,
  value: null,
  minutes,
  interrupted: false,
  note: null,
  ...extra,
});

describe('the practices of the days', () => {
  test('sittings are gathered by day and practice, and only known minutes are added up', () => {
    const days = practiceDays([
      done('2026-12-02', 1, 5, 420, 10, { note: 'Calm' }),
      done('2026-12-02', 1, 6, 720),
      done('2026-12-02', 1, -1, null, 15),
      done('2026-12-02', 2),
      done('2026-12-01', 1, 5, 420),
    ]);

    expect(days.map((d) => d.date)).toEqual(['2026-12-02', '2026-12-01']);
    const [first, second] = days[0]?.practices ?? [];
    expect(first?.sittings).toEqual([
      { minuteOfDay: 420, extra: false, minutes: 10, interrupted: false, note: 'Calm', slotId: 5 },
      { minuteOfDay: 720, extra: false, minutes: null, interrupted: false, note: null, slotId: 6 },
      { minuteOfDay: null, extra: true, minutes: 15, interrupted: false, note: null, slotId: -1 },
    ]);
    expect(first && minutesOf(first)).toBe(25);
    expect(second && minutesOf(second)).toBeNull();
    expect(days[1]?.practices.length).toBe(1);
  });

  test('a sitting stopped early adds its minutes but is not counted', () => {
    const stopped = done('2026-12-02', 1, -1, null, 3, { interrupted: true });
    const practice = practiceDays([done('2026-12-02', 1, 0, null, 10), stopped])[0]?.practices[0] as PracticeOfDay;

    expect(completedOf(practice)).toBe(1);
    expect(minutesOf(practice)).toBe(13);
  });

  test('what is only done or not is counted by its times', () => {
    const yoga = done('2026-12-02', 4, 0, null, null, { practiceType: 'UNTIMED' });
    const practice = practiceDays([yoga, { ...yoga, slotId: -1 }])[0]?.practices[0] as PracticeOfDay;

    expect(practice.type).toBe('UNTIMED');
    expect(completedOf(practice)).toBe(2);
    expect(minutesOf(practice)).toBeNull();
  });

  test('malas of a day are one number', () => {
    const mantra = { ...done('2026-12-02', 3), practiceType: 'COUNT' as const };
    const day = practiceDays([{ ...mantra, value: 5 }, { ...mantra, value: 2 }, mantra])[0];

    expect(day?.practices[0]?.malas).toBe(7);
  });
});

describe('the weeks and months', () => {
  const sat = (id: number, ...sittings: { minutes: number | null; interrupted?: boolean }[]): PracticeOfDay => ({
    practiceId: id,
    name: `Practice ${id}`,
    colorArgb: 0,
    type: 'TIMED',
    sittings: sittings.map((s) => ({ minuteOfDay: null, extra: false, minutes: s.minutes, interrupted: s.interrupted ?? false, note: null, slotId: 0 })),
    malas: 0,
  });
  const counted = (id: number, malas: number): PracticeOfDay => ({
    practiceId: id, name: `Practice ${id}`, colorArgb: 0, type: 'COUNT',
    sittings: [{ minuteOfDay: null, extra: true, minutes: null, interrupted: false, note: null, slotId: -1 }], malas,
  });
  const day = (date: string, ...practices: PracticeOfDay[]): PracticeDay => ({ date, practices });
  // A Saturday, a Sunday and a Monday, over the end of a month.
  const days: PracticeDay[] = [
    day('2026-06-01', sat(1, { minutes: 10 }, { minutes: null }), counted(2, 3)),
    day('2026-05-31', counted(2, 4), sat(1, { minutes: 3, interrupted: true })),
    day('2026-05-30', sat(1, { minutes: 20 })),
  ];

  test('a week adds up its days, each practice by itself', () => {
    const [later, earlier] = practiceWeeks(days, 1);

    expect([later?.first, later?.last]).toEqual(['2026-06-01', '2026-06-07']);
    expect([earlier?.first, earlier?.last]).toEqual(['2026-05-25', '2026-05-31']);
    expect(earlier?.practices.map((p) => p.practiceId)).toEqual([1, 2]);
    const [sittingPractice, countedPractice] = earlier?.practices ?? [];
    // Stopped early: its minutes count, the sitting does not.
    expect(sittingPractice && completedOf(sittingPractice)).toBe(1);
    expect(sittingPractice && minutesOf(sittingPractice)).toBe(23);
    expect(countedPractice?.malas).toBe(4);
    expect(countedPractice && minutesOf(countedPractice)).toBeNull();
  });

  test('the first day of the week decides where a Sunday belongs', () => {
    const weeks = practiceWeeks(days, 7);

    expect(weeks.map((w) => w.first)).toEqual(['2026-05-31', '2026-05-24']);
    expect(weeks[0]?.practices.at(-1)?.malas).toBe(7);
  });

  test('a month adds up its days', () => {
    const [june, may] = practiceMonths(days);

    expect([june?.first, june?.last]).toEqual(['2026-06-01', '2026-06-30']);
    expect(june?.practices[0] && completedOf(june.practices[0])).toBe(2);
    expect(june?.practices[0] && minutesOf(june.practices[0])).toBe(10);
    expect(may?.practices[0] && minutesOf(may.practices[0])).toBe(23);
    expect(practiceMonths([])).toEqual([]);
  });

  test('the calendar has whole weeks with only the days of its month', () => {
    const may = calendarWeeks(2026, 5, 1);

    expect(may).toHaveLength(5);
    expect(may[0]?.map((d) => d?.slice(8) ?? null)).toEqual([null, null, null, null, '01', '02', '03']);
    expect(may.at(-1)?.map((d) => d?.slice(8))).toEqual(['25', '26', '27', '28', '29', '30', '31']);
    expect(calendarWeeks(2026, 5, 7)).toHaveLength(6);
    expect(may.flat().filter((d) => d !== null)).toHaveLength(31);
  });
});

describe('the note search', () => {
  const notes: PracticeDay[] = [
    { date: '2026-03-02', practices: [{ practiceId: 1, name: 'Yoga', colorArgb: 0, type: 'TIMED', malas: 0, sittings: [
      { minuteOfDay: null, extra: true, minutes: null, interrupted: false, note: 'Ádám came', slotId: -1 },
      { minuteOfDay: null, extra: true, minutes: null, interrupted: false, note: ' ', slotId: -2 },
    ] }] },
    { date: '2026-03-01', practices: [{ practiceId: 1, name: 'Meditation', colorArgb: 0, type: 'TIMED', malas: 0, sittings: [
      { minuteOfDay: null, extra: true, minutes: null, interrupted: false, note: 'Quiet morning', slotId: -1 },
    ] }] },
  ];
  const texts = (query: string) => sittingNotes(notes, query).map((n) => n.text);

  test('every written note is listed, newest first', () => {
    expect(texts('')).toEqual(['Ádám came', 'Quiet morning']);
  });

  test('the text and the practice name are searched, in small or capital letters, with or without accents', () => {
    expect(texts(' ádám ')).toEqual(['Ádám came']);
    expect(texts('adam')).toEqual(['Ádám came']);
    expect(texts('MEDIT')).toEqual(['Quiet morning']);
    expect(texts('evening')).toEqual([]);
  });
});

describe('the mantras', () => {
  const TODAY = '2026-09-10';
  const practice = (id: number, name: string, colorArgb: number, malaOffset: number, looseMantras = 0, mantraGoal: number | null = null): MalaPractice =>
    ({ id, name, colorArgb, malaOffset, looseMantras, mantraGoal });

  test('the total holds earlier malas, the days only recorded ones', () => {
    const stats = mantraStats(
      [practice(1, 'Vajrasattva', 0, 100, 8, 100_000)],
      [
        { practiceId: 1, date: '2026-09-10', malas: 2, extras: 1 },
        { practiceId: 1, date: '2026-09-04', malas: 3, extras: 0 },
        { practiceId: 1, date: '2026-09-03', malas: 5, extras: 0 },
        { practiceId: 2, date: '2026-09-10', malas: 7, extras: 0 },
      ] as MalaDay[],
      TODAY,
    )[0];

    expect(stats?.total).toBe(110);
    expect(stats && mantrasOf(stats)).toBe(11_888);
    expect(stats?.mantraGoal).toBe(100_000);
    expect(stats && malasOnDay(stats, TODAY)).toBe(2);
    expect(stats?.todayExtras).toBe(1);
    expect(stats?.days.map((d) => d.malas)).toEqual([3, 0, 0, 0, 0, 0, 2]);
    expect(stats?.days.at(-1)?.date).toBe(TODAY);
    expect(stats?.history.map((d) => d.malas)).toEqual([2, 0, 0, 0, 0, 0, 3, 5]);
    expect(stats?.history.at(-1)?.date).toBe('2026-09-03');
  });

  test('the total to be follows the new number of any day', () => {
    const stats = (offset: number) =>
      mantraStats([practice(1, 'Vajrasattva', 0, offset)], [
        { practiceId: 1, date: TODAY, malas: 2, extras: 0 },
        { practiceId: 1, date: '2026-08-01', malas: 5, extras: 0 },
      ] as MalaDay[], TODAY)[0] as NonNullable<ReturnType<typeof mantraStats>[number]>;

    const august = '2026-08-01';
    expect([TODAY, august, addDays(august, 1)].map((d) => malasOnDay(stats(100), d))).toEqual([2, 5, 0]);
    expect(totalWith(stats(100), TODAY, 3)).toBe(108);
    expect(totalWith(stats(100), august, 0)).toBe(102);
    expect(totalWith(stats(100), addDays(august, 1), 4)).toBe(111);
    // Ten malas are missing from the days: the first three new ones only fill that.
    expect(stats(-10).total).toBe(0);
    expect(totalWith(stats(-10), TODAY, 5)).toBe(0);
    expect(totalWith(stats(-10), TODAY, 6)).toBe(1);
  });

  test('a practice with nothing recorded stands at zero, and no practice gives no row', () => {
    const stats = mantraStats([practice(1, 'Bodhicitta', 0, 0)], [], TODAY)[0];

    expect(stats?.total).toBe(0);
    expect(stats?.days.map((d) => d.malas)).toEqual(Array(7).fill(0));
    expect(mantraStats([], [], TODAY)).toEqual([]);
  });
});
