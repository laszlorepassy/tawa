import { describe, expect, it } from 'vitest';
import { addDays } from './dates';
import { resolveOccurrenceInstant, pushTimes, answerSlot } from './reminders';
import type { Entry, LocalDate } from './model';

// The zone of the Kotlin test (TimeZone.of("Europe/Madrid")). Set before any Date is made in this file.
declare const process: { env: Record<string, string | undefined> };
process.env.TZ = 'Europe/Madrid';

const MINUTE_02_30 = 150;
const MINUTE_08_00 = 480;

const instantOf = (iso: string): number => Date.parse(iso);

describe('InstantResolver daylight saving (Europe/Madrid)', () => {
  it('spring forward shifts a gap local time forward by the gap length, one calendar day unaffected', () => {
    // 2026-03-29: clocks jump from 02:00 to 03:00, so 02:30 does not exist and rings at 03:30.
    const instant = resolveOccurrenceInstant('2026-03-29', MINUTE_02_30);

    expect(instant).toBe(instantOf('2026-03-29T01:30:00Z'));
  });

  it('fall back resolves the ambiguous local time to the earlier offset and fires exactly once', () => {
    // 2026-10-25: clocks fall back from 03:00 to 02:00, so 02:30 comes twice and rings at the first.
    const instant = resolveOccurrenceInstant('2026-10-25', MINUTE_02_30);

    const earlierOccurrence = instantOf('2026-10-25T00:30:00Z');
    const laterOccurrence = instantOf('2026-10-25T01:30:00Z');
    expect(instant).toBe(earlierOccurrence);
    expect(instant).not.toBe(laterOccurrence);
  });

  it('transition-week guard around spring forward never throws and stays within one day of expectation', () => {
    assertNoThrowAcrossWeek('2026-03-26');
  });

  it('transition-week guard around fall back never throws and stays within one day of expectation', () => {
    assertNoThrowAcrossWeek('2026-10-22');
  });

  /** Every day resolves, 24 hours after the day before, give or take the one hour of the change. */
  function assertNoThrowAcrossWeek(weekStart: LocalDate): void {
    const oneDay = 24 * 60 * 60 * 1000;
    const oneHour = 60 * 60 * 1000;
    let previous: number | null = null;
    let date = weekStart;
    for (let i = 0; i < 7; i++) {
      const instant = resolveOccurrenceInstant(date, MINUTE_08_00);
      if (previous !== null) {
        const delta = instant - previous;
        const valid = delta === oneDay || delta === oneDay + oneHour || delta === oneDay - oneHour;
        expect(valid, `unexpected delta ${delta} ms on ${date}`).toBe(true);
      }
      previous = instant;
      date = addDays(date, 1);
    }
  }
});

describe('pushTimes and answerSlot (no Kotlin test; behaviour as in the Kotlin code)', () => {
  it('pushes once per group of reminders within five minutes, at the last of the group', () => {
    const t = (min: number) => min * 60_000;
    expect(pushTimes([t(0), t(3), t(5), t(20), t(30)])).toEqual([t(5), t(20), t(30)]);
    expect(pushTimes([])).toEqual([]);
  });

  it('is settled by a completed or skipped entry under its slot or with no slot, not by a missed one', () => {
    const e = (slotId: number | null, status: Entry['status']): Entry => ({ practiceId: 1, date: '2026-12-21', slotId, status });
    expect(answerSlot([e(2, 'MISSED')], 2)).toBe(false);
    expect(answerSlot([e(2, 'COMPLETED')], 2)).toBe(true);
    expect(answerSlot([e(null, 'SKIPPED')], 2)).toBe(true);
    expect(answerSlot([e(3, 'COMPLETED')], 2)).toBe(false);
  });
});
