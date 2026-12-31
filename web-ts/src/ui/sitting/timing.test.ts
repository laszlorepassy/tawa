// Ports of CountdownFractionTest, SittingGapTest and SittingMarksTest, and the pause and the timing rules added here.
import { describe, expect, it } from 'vitest';
import type { TodayPracticeRow, TodaySlot } from '../../domain/today';
import {
  SITTING_GAP_MILLIS,
  clockText,
  countdownFraction,
  countdownText,
  interruptedAt,
  isDedicationDue,
  isMarkTimely,
  isSittingOver,
  leftAt,
  marksDue,
  nearestPendingSlot,
  pauseSitting,
  resumeSitting,
  sittingAfterGap,
  sittingMarks,
} from './timing';
import { DEFAULT_SETUP, type Sitting } from './sitting-types';

const MINUTE = 60_000;
const START = 1_000_000_000;

const sitting = (overrides: Partial<Sitting> = {}): Sitting => {
  const minutes = overrides.minutes ?? 25;
  return {
    endAt: START + minutes * MINUTE,
    startAt: START,
    boot: 0,
    minutes,
    date: '2026-12-27',
    startMinute: 600,
    name: null,
    slot: null,
    interrupted: false,
    marks: [],
    practiceId: 1,
    setup: DEFAULT_SETUP,
    isFree: false,
    pausedAt: null,
    pausedLeft: null,
    ...overrides,
  };
};

describe('countdownFraction (CountdownFractionTest)', () => {
  it('the ring is full at the start and empties evenly', () => {
    expect(countdownFraction(300_000, 5)).toBe(1);
    expect(countdownFraction(150_000, 5)).toBe(0.5);
    expect(countdownFraction(0, 5)).toBe(0);
  });

  it('a clock that was set back does not overfill it', () => {
    expect(countdownFraction(400_000, 5)).toBe(1);
  });

  it('a sitting of unknown length has an empty ring', () => {
    expect(countdownFraction(1_000, 0)).toBe(0);
  });
});

describe('countdown texts (SittingMarksTest)', () => {
  it('from an hour on the hours are written too', () => {
    expect([1, 59 * MINUTE + 59_000, 60 * MINUTE, 180 * MINUTE].map(countdownText)).toEqual([
      '0:01',
      '59:59',
      '1:00:00',
      '3:00:00',
    ]);
  });

  it('rounds up, so the countdown never shows 0:00 while it runs', () => {
    expect(countdownText(1)).toBe('0:01');
    expect(countdownText(0)).toBe('0:00');
    expect(clockText(65)).toBe('1:05');
  });
});

describe('sittingMarks (SittingMarksTest)', () => {
  const minutesOf = (length: number, interval: Parameters<typeof sittingMarks>[2]) =>
    sittingMarks(START, length, interval).map((m) => (m - START) / MINUTE);

  it('the gong comes at each interval but not with the end', () => {
    expect(minutesOf(30, 'OFF')).toEqual([]);
    expect(minutesOf(25, 'HALFWAY')).toEqual([12.5]);
    expect(minutesOf(30, 'EVERY_10')).toEqual([10, 20]);
    expect(minutesOf(31, 'EVERY_10')).toEqual([10, 20, 30]);
    expect(minutesOf(10, 'EVERY_10')).toEqual([]);
  });

  it('marks due after one time and not later than another', () => {
    expect(marksDue([10, 20, 30], 10, 30)).toEqual([20, 30]);
    expect(marksDue([10, 20], 25, 40)).toEqual([]);
  });
});

describe('sittingAfterGap (SittingGapTest)', () => {
  it('a quick reopen continues the sitting', () => {
    const running = sitting();
    const lastSign = START + 10 * MINUTE;
    expect(sittingAfterGap(running, lastSign, lastSign + 30_000)).toEqual({ kind: 'resume' });
  });

  it('the grace ends exactly at its length and not after', () => {
    const running = sitting();
    const lastSign = START + 10 * MINUTE;
    expect(sittingAfterGap(running, lastSign, lastSign + SITTING_GAP_MILLIS)).toEqual({ kind: 'resume' });
    expect(sittingAfterGap(running, lastSign, lastSign + SITTING_GAP_MILLIS + 1).kind).toBe('endedAtLastSign');
  });

  it('a closed tab ends the sitting at its last sign, with the whole minutes sat', () => {
    const running = sitting({ minutes: 25 });
    // Ten minutes and a half were sat before the tab went away.
    const lastSign = START + 10 * MINUTE + 30_000;
    const outcome = sittingAfterGap(running, lastSign, lastSign + 10 * MINUTE);
    expect(outcome).toEqual({ kind: 'endedAtLastSign', kept: { ...running, minutes: 10, interrupted: true } });
  });

  it('a sitting that ended before the tab went away is left to its end', () => {
    const running = sitting({ minutes: 25 });
    const lastSign = running.endAt + 1_000;
    expect(sittingAfterGap(running, lastSign, lastSign + 3 * MINUTE * 60)).toEqual({ kind: 'resume' });
  });

  it('a sign from before this sitting began is not its last sign', () => {
    const running = sitting({ minutes: 25 });
    const staleSign = START - 5 * MINUTE;
    expect(sittingAfterGap(running, staleSign, staleSign + 10 * MINUTE)).toEqual({ kind: 'resume' });
  });

  it('a sign at the start of the sitting is its last sign, and nothing is recorded as sat', () => {
    const running = sitting({ minutes: 25 });
    expect(sittingAfterGap(running, START, START + 10 * MINUTE)).toEqual({ kind: 'endedAtLastSign', kept: null });
  });

  it('a free timer is ended but nothing is recorded', () => {
    const running = sitting({ isFree: true });
    const lastSign = START + 10 * MINUTE;
    expect(sittingAfterGap(running, lastSign, lastSign + 10 * MINUTE)).toEqual({ kind: 'endedAtLastSign', kept: null });
  });

  it('under a minute nothing is recorded', () => {
    const running = sitting();
    const lastSign = START + 30_000;
    expect(sittingAfterGap(running, lastSign, lastSign + 10 * MINUTE)).toEqual({ kind: 'endedAtLastSign', kept: null });
  });
});

describe('a stopped sitting', () => {
  it('keeps the whole minutes sat, and none under a minute', () => {
    const running = sitting({ minutes: 25 });
    expect(interruptedAt(running, START + 7 * MINUTE + 59_000)).toEqual({ ...running, minutes: 7, interrupted: true });
    expect(interruptedAt(running, START + 30_000)).toBeNull();
  });

  it('a free timer keeps nothing', () => {
    expect(interruptedAt(sitting({ isFree: true }), START + 10 * MINUTE)).toBeNull();
  });
});

describe('pausing', () => {
  it('keeps what is left while paused, and does not end', () => {
    const paused = pauseSitting(sitting({ minutes: 10 }), START + 5 * MINUTE);
    expect(leftAt(paused, START + 9 * MINUTE)).toBe(5 * MINUTE);
    expect(isSittingOver(paused, START + 60 * MINUTE)).toBe(false);
  });

  it('moves the end by the time paused, and the gongs due after the pause', () => {
    const running = sitting({ minutes: 10, marks: [START + 3 * MINUTE, START + 6 * MINUTE] });
    const resumed = resumeSitting(pauseSitting(running, START + 5 * MINUTE), START + 8 * MINUTE);
    expect(resumed.endAt).toBe(START + 13 * MINUTE);
    expect(resumed.marks).toEqual([START + 3 * MINUTE, START + 9 * MINUTE]);
    expect(resumed.pausedAt).toBeNull();
    expect(leftAt(resumed, START + 8 * MINUTE)).toBe(5 * MINUTE);
  });

  it('a pause that was resumed counts the sitting as sat without the pause', () => {
    const resumed = resumeSitting(pauseSitting(sitting({ minutes: 10 }), START + 5 * MINUTE), START + 8 * MINUTE);
    expect(interruptedAt(resumed, START + 9 * MINUTE)).toEqual({ ...resumed, minutes: 6, interrupted: true });
  });

  it('a paused sitting that was left records the minutes sat before the pause', () => {
    const paused = pauseSitting(sitting({ minutes: 10 }), START + 5 * MINUTE);
    expect(interruptedAt(paused, START + 40 * MINUTE)?.minutes).toBe(5);
  });

  it('resuming a sitting that is not paused changes nothing', () => {
    const running = sitting();
    expect(resumeSitting(running, START + MINUTE)).toBe(running);
  });

  it('a paused sitting gone from the page is recorded to its pause, not to its end', () => {
    const paused = pauseSitting(sitting({ minutes: 10 }), START + 4 * MINUTE);
    const outcome = sittingAfterGap(paused, START + 4 * MINUTE + 30_000, START + 30 * MINUTE);
    expect(outcome).toEqual({ kind: 'endedAtLastSign', kept: { ...paused, minutes: 4, interrupted: true } });
  });
});

describe('gong and dedication rules', () => {
  it('a late gong is not given', () => {
    expect(isMarkTimely(START, START + 59_000)).toBe(true);
    expect(isMarkTimely(START, START + 61_000)).toBe(false);
  });

  it('the dedication opens in the last minute, and never in a one-minute sitting', () => {
    expect(isDedicationDue(60_000, 10, true)).toBe(true);
    expect(isDedicationDue(60_001, 10, true)).toBe(false);
    expect(isDedicationDue(30_000, 1, true)).toBe(false);
    expect(isDedicationDue(30_000, 10, false)).toBe(false);
    expect(isDedicationDue(0, 10, true)).toBe(false);
  });
});

describe('nearestPendingSlot', () => {
  const slot = (slotId: number, minuteOfDay: number, status: TodaySlot['status'] = 'UNKNOWN'): TodaySlot => ({
    slotId,
    minuteOfDay,
    status,
    occurrenceId: null,
  });
  const row = (slots: TodaySlot[]) => ({ slots }) as unknown as TodayPracticeRow;

  it('takes the pending time nearest to the start, and earliest on a tie', () => {
    expect(nearestPendingSlot(row([slot(1, 600), slot(2, 660)]), 630)?.slotId).toBe(1);
    expect(nearestPendingSlot(row([slot(1, 600), slot(2, 660)]), 610)?.slotId).toBe(1);
  });

  it('skips the answered times', () => {
    expect(nearestPendingSlot(row([slot(1, 600, 'COMPLETED'), slot(2, 900)]), 600)?.slotId).toBe(2);
  });

  it('is none when every time is answered', () => {
    expect(nearestPendingSlot(row([slot(1, 600, 'MISSED')]), 600)).toBeUndefined();
  });
});
