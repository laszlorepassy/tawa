import { daysBetween } from './dates';
import { Entry, LocalDate, PRACTICE_TYPES, PracticeType, interrupted } from './model';

export const MARKDOWN_TICK = '\u2713';
export const MARKDOWN_SEPARATOR = ' \u00b7 ';

/** Every word and date of [rangeMarkdown]; the app passes them in, in the language it is shown in. */
export interface MarkdownTexts {
  nothingRecorded: string;
  dayColumn: string;
  totalLabel: string;
  sittingsHeading: string;
  malasHeading: string;
  untimedHeading: string;
  /** The heading of the days [from]..[to], both included. */
  title(from: LocalDate, to: LocalDate): string;
  /** One day as a row's label; [withYear] when the table spans more than one year. */
  day(date: LocalDate, withYear: boolean): string;
  sittings(count: number): string;
  /** The length of sittings, as short as a table cell needs it. */
  minutes(count: number): string;
  malas(count: number): string;
  /** How many times something was done. */
  times(count: number): string;
  practisedOn(days: number, of: number): string;
}

/** One practice of an export; [entries] are those of the exported days. */
export interface RangePractice {
  name: string;
  type: PracticeType;
  entries: Entry[];
}

/** A Markdown table. A `|` in a practice's name must not start a new cell. */
export const markdownTable = (header: string[], rows: string[][]): string =>
  [header, header.map(() => '---'), ...rows]
    .map((cells) => `| ${cells.map((c) => c.replace(/\|/g, '\\|')).join(' | ')} |`)
    .join('\n');

/** A practice can become an untimed one later: then the length of its former sittings is no longer told. */
const shown = (type: PracticeType, entry: Entry): Entry | null => {
  if (entry.status === 'COMPLETED') return type === 'UNTIMED' ? { ...entry, minutes: null } : entry;
  if (interrupted(entry) && type !== 'UNTIMED') return entry;
  return null;
};

const amount = (type: PracticeType, entries: Entry[]): number => {
  if (type === 'COUNT') return entries.reduce((sum, e) => sum + (e.value ?? 0), 0);
  return entries.filter((e) => !interrupted(e)).length;
};

const minutesNote = (entries: Entry[], texts: MarkdownTexts): string => {
  const known = entries.map((e) => e.minutes).filter((m): m is number => m != null);
  if (known.length === 0) return '';
  return ` (${texts.minutes(known.reduce((sum, m) => sum + m, 0))})`;
};

/** A mantra answered without a number still shows that it was done. */
const cell = (type: PracticeType, entries: Entry[], texts: MarkdownTexts): string => {
  if (entries.length === 0) return '';
  const a = amount(type, entries);
  if (a === 0 && type === 'TIMED') return texts.minutes(entries.reduce((sum, e) => sum + (e.minutes ?? 0), 0));
  if (a === 0) return MARKDOWN_TICK;
  return `${a}${minutesNote(entries, texts)}`;
};

const section = (
  type: PracticeType,
  practices: RangePractice[],
  from: LocalDate,
  to: LocalDate,
  texts: MarkdownTexts,
): string => {
  const days = [...new Set(practices.flatMap((p) => p.entries.map((e) => e.date)))].sort();
  const severalPractices = practices.length > 1;
  const row = (label: string, entriesOf: (p: RangePractice) => Entry[]): string[] => {
    const perPractice = practices.map(entriesOf);
    const totals = severalPractices ? [perPractice.flat()] : [];
    return [
      label,
      ...perPractice.map((es) => cell(type, es, texts)),
      ...totals.map((es) => `${amount(type, es)}${minutesNote(es, texts)}`),
    ];
  };

  const header = [
    texts.dayColumn,
    ...practices.map((p) => p.name),
    ...(severalPractices ? [texts.totalLabel] : []),
  ];
  const withYear = from.slice(0, 4) !== to.slice(0, 4);
  const rows = days.map((day) =>
    row(texts.day(day, withYear), (p) => p.entries.filter((e) => e.date === day)),
  );
  const totalRow = row(texts.totalLabel, (p) => p.entries).map((c) => `**${c}**`);

  const all = practices.flatMap((p) => p.entries);
  const total = amount(type, all);
  const [heading, amountText] =
    type === 'TIMED' ? [texts.sittingsHeading, texts.sittings(total)]
    : type === 'COUNT' ? [texts.malasHeading, texts.malas(total)]
    : [texts.untimedHeading, texts.times(total)];
  const length = daysBetween(from, to) + 1;
  return (
    `### ${heading}\n\n${markdownTable(header, [...rows, totalRow])}\n\n` +
    `**${texts.totalLabel}:** ${amountText}${minutesNote(all, texts)}${MARKDOWN_SEPARATOR}` +
    texts.practisedOn(days.length, length)
  );
};

/** A free range of days as Markdown: one table per practice type, with the days as rows and the practices as columns. */
export const rangeMarkdown = (
  from: LocalDate,
  to: LocalDate,
  practices: RangePractice[],
  texts: MarkdownTexts,
): string => {
  const done = practices
    .map((p) => ({
      ...p,
      entries: p.entries.flatMap((e) => {
        const kept = shown(p.type, e);
        return kept ? [kept] : [];
      }),
    }))
    .filter((p) => p.entries.length > 0);
  const sections = PRACTICE_TYPES.flatMap((type) => {
    const ofType = done.filter((p) => p.type === type);
    return ofType.length > 0 ? [section(type, ofType, from, to, texts)] : [];
  });
  const body = sections.length > 0 ? sections : [texts.nothingRecorded];
  return [`## ${texts.title(from, to)}`, ...body].join('\n\n') + '\n';
};
