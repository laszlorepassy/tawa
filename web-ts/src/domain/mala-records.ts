// Port of MalaRecordsCard.kt (`shownOn`): which of the records of a practice the page shows, and how they are said.
import type { MalaRecord } from '../data/entries';
import { localClock } from './dates';
import type { LocalDate } from './model';

/** How many records are shown when none is from today. */
export const EARLIER_RECORDS = 3;
/** How many are shown when the card is opened, before "show all". */
export const RECORDS_AT_FIRST = 5;

/** A record as the page shows it: `recordedOn` only if it is not from today, `day` only if it was for another day. */
export interface ShownMalaRecord {
  atDate: LocalDate;
  minuteOfDay: number;
  recordedOn: LocalDate | null;
  day: LocalDate | null;
  malas: number;
  isFromSync: boolean;
}

/** The newest first: those recorded [today], or else the last few. */
export const shownMalaRecords = (
  records: MalaRecord[],
  today: LocalDate,
  clock: (atEpochMs: number) => { date: LocalDate; minuteOfDay: number } = localClock,
): ShownMalaRecord[] => {
  const shown = [...records].reverse().map((record): ShownMalaRecord => {
    const at = clock(record.atEpochMs);
    return {
      atDate: at.date,
      minuteOfDay: at.minuteOfDay,
      recordedOn: at.date === today ? null : at.date,
      day: record.date !== null && record.date !== at.date ? record.date : null,
      malas: record.malas,
      isFromSync: record.isFromSync,
    };
  });
  const fromToday = shown.filter((s) => s.recordedOn === null);
  return fromToday.length > 0 ? fromToday : shown.slice(0, EARLIER_RECORDS);
};
