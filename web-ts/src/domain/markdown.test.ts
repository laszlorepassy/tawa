import { describe, expect, it } from 'vitest';
import { isoDayNumber } from './dates';
import { MARKDOWN_TICK, MarkdownTexts, RangePractice, rangeMarkdown } from './markdown';
import { Entry, EntryStatus, LocalDate } from './model';

const DAY_NAMES = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
const MONTH_NAMES = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** The English texts of the Kotlin test (EnglishMarkdownTexts). */
const englishTexts: MarkdownTexts = {
  nothingRecorded: 'Nothing recorded.',
  dayColumn: 'Day',
  totalLabel: 'Total',
  sittingsHeading: 'Timed sittings',
  malasHeading: 'Malas',
  untimedHeading: 'Done or not',
  title: (from, to) => `Practice, ${from} to ${to}`,
  day: (date, withYear) => {
    const [y = 0, m = 1, d = 1] = date.split('-').map(Number);
    const abbreviated = `${DAY_NAMES[isoDayNumber(date) - 1]} ${d} ${MONTH_NAMES[m - 1]}`;
    return withYear ? `${abbreviated} ${y}` : abbreviated;
  },
  sittings: (count) => (count === 1 ? '1 sitting' : `${count} sittings`),
  minutes: (count) => `${count} min`,
  malas: (count) => (count === 1 ? '1 mala' : `${count} malas`),
  times: (count) => (count === 1 ? '1 time' : `${count} times`),
  practisedOn: (days, of) => `practised on ${days} of ${of} days`,
};

const from: LocalDate = '2026-12-01';
const to: LocalDate = '2026-12-10';

const entry = (
  day: LocalDate,
  slotId: number | null,
  value: number | null = null,
  status: EntryStatus = 'COMPLETED',
): Entry => ({ practiceId: 1, date: day, slotId, status, value });

const format = (practices: RangePractice[], until: LocalDate = to): string =>
  rangeMarkdown(from, until, practices, englishTexts);

describe('RangeMarkdown', () => {
  it('sittings and malas have their own table, with totals both ways', () => {
    const tawa: RangePractice = {
      name: 'TAWA',
      type: 'TIMED',
      // An extra sitting has a negative slot id and counts like any other; a "No" does not.
      entries: [
        entry('2026-12-02', 1),
        entry('2026-12-02', -1),
        entry('2026-12-04', 2),
        entry('2026-12-05', 1, null, 'MISSED'),
      ],
    };
    const first: RangePractice = {
      name: 'Mantra',
      type: 'COUNT',
      entries: [entry('2026-12-02', 3, 5), entry('2026-12-02', -1, 2)],
    };
    const second: RangePractice = {
      name: 'Refuge',
      type: 'COUNT',
      entries: [entry('2026-12-03', 4, 10)],
    };

    expect(format([tawa, first, second])).toBe(
      [
        '## Practice, 2026-12-01 to 2026-12-10',
        '',
        '### Timed sittings',
        '',
        '| Day | TAWA |',
        '| --- | --- |',
        '| Wed 2 Dec | 2 |',
        '| Fri 4 Dec | 1 |',
        '| **Total** | **3** |',
        '',
        '**Total:** 3 sittings · practised on 2 of 10 days',
        '',
        '### Malas',
        '',
        '| Day | Mantra | Refuge | Total |',
        '| --- | --- | --- | --- |',
        '| Wed 2 Dec | 7 |  | 7 |',
        '| Thu 3 Dec |  | 10 | 10 |',
        '| **Total** | **7** | **10** | **17** |',
        '',
        '**Total:** 17 malas · practised on 2 of 10 days',
        '',
      ].join('\n'),
    );
  });

  it('minutes are added up where they are known', () => {
    const tawa: RangePractice = {
      name: 'TAWA',
      type: 'TIMED',
      entries: [
        { ...entry('2026-12-02', 1), minutes: 10 },
        { ...entry('2026-12-02', -1), minutes: 15 },
        entry('2026-12-02', 2),
        entry('2026-12-04', 1),
      ],
    };
    const other: RangePractice = {
      name: 'Other',
      type: 'TIMED',
      entries: [{ ...entry('2026-12-04', 3), minutes: 5 }],
    };

    const lines = format([tawa, other]).split('\n');

    expect(lines).toContain('| Wed 2 Dec | 3 (25 min) |  | 3 (25 min) |');
    expect(lines).toContain('| Fri 4 Dec | 1 | 1 (5 min) | 2 (5 min) |');
    expect(lines).toContain('| **Total** | **4 (25 min)** | **1 (5 min)** | **5 (30 min)** |');
    expect(lines).toContain('**Total:** 5 sittings (30 min) · practised on 2 of 10 days');
  });

  it('nothing done says so instead of drawing an empty table', () => {
    const unanswered: RangePractice = {
      name: 'TAWA',
      type: 'TIMED',
      entries: [entry('2026-12-02', 1, null, 'MISSED')],
    };

    expect(format([unanswered])).toBe('## Practice, 2026-12-01 to 2026-12-10\n\nNothing recorded.\n');
  });

  it('a sitting stopped early adds its minutes but is not counted', () => {
    const stopped: Entry = { ...entry('2026-12-02', -1, null, 'SKIPPED'), minutes: 3 };
    const done: Entry = { ...entry('2026-12-03', 1), minutes: 10 };
    const next: Entry = { ...stopped, date: done.date };
    const skipped = entry('2026-12-04', 1, null, 'SKIPPED');

    const lines = format([{ name: 'TAWA', type: 'TIMED', entries: [stopped, done, next, skipped] }]).split('\n');

    expect(lines).toContain('| Wed 2 Dec | 3 min |');
    expect(lines).toContain('| Thu 3 Dec | 1 (13 min) |');
    expect(lines).toContain('| **Total** | **1 (16 min)** |');
    expect(lines.some((l) => l.includes('4 Dec'))).toBe(false);
  });

  it('what is only done or not has its own table, without any minutes', () => {
    // It was timed before, and one of its sittings was stopped early.
    const entries: Entry[] = [
      { ...entry('2026-12-02', 1), minutes: 10 },
      entry('2026-12-02', -1),
      entry('2026-12-03', -1),
      { ...entry('2026-12-04', -1, null, 'SKIPPED'), minutes: 3 },
    ];

    expect(format([{ name: 'Yoga', type: 'UNTIMED', entries }])).toBe(
      [
        '## Practice, 2026-12-01 to 2026-12-10',
        '',
        '### Done or not',
        '',
        '| Day | Yoga |',
        '| --- | --- |',
        '| Wed 2 Dec | 2 |',
        '| Thu 3 Dec | 1 |',
        '| **Total** | **3** |',
        '',
        '**Total:** 3 times · practised on 2 of 10 days',
        '',
      ].join('\n'),
    );
  });

  it('a range over New Year names the year of each day', () => {
    const tawa: RangePractice = { name: 'TAWA', type: 'TIMED', entries: [entry('2027-01-01', 1)] };

    expect(format([tawa], '2027-01-02').split('\n')).toContain('| Fri 1 Jan 2027 | 1 |');
  });

  it('a mantra without a number is ticked and a bar in a name does not split the cell', () => {
    const lines = format([{ name: 'Om | Ah', type: 'COUNT', entries: [entry('2026-12-02', 1)] }]).split('\n');

    expect(lines).toContain('| Day | Om \\| Ah |');
    expect(lines).toContain(`| Wed 2 Dec | ${MARKDOWN_TICK} |`);
    expect(lines.some((l) => l.includes('null'))).toBe(false);
  });
});
