import { describe, expect, it } from 'vitest';
import {
  COME_BACK_DEFAULT_MINUTE,
  MAX_TIMER_DELAY,
  comeBackDue,
  daysFrom,
  dueOccurrences,
  timerDelay,
  upcomingOccurrences,
  type ComeBackState,
} from './reminder-rules';

const NOW = 1_000_000;
const rows = [
  { id: 1, state: 'ARMED', scheduledAtEpochMs: NOW - 1 },
  { id: 2, state: 'ARMED', scheduledAtEpochMs: NOW },
  { id: 3, state: 'ARMED', scheduledAtEpochMs: NOW + 5 },
  { id: 4, state: 'FIRED', scheduledAtEpochMs: NOW - 10 },
];

describe('the occurrences due', () => {
  it('are the armed ones whose time has come', () => {
    expect(dueOccurrences(rows, NOW, false).map((r) => r.id)).toEqual([1, 2]);
  });

  it('are none while the reminders are paused', () => {
    expect(dueOccurrences(rows, NOW, true)).toEqual([]);
  });

  it('are the armed ones still to come, earliest first', () => {
    expect(upcomingOccurrences([rows[2]!, rows[0]!, { id: 5, state: 'ARMED', scheduledAtEpochMs: NOW + 1 }], NOW).map((r) => r.id)).toEqual([5, 3]);
  });
});

describe('the timer delay', () => {
  it('is none for a time past, and the time to go otherwise', () => {
    expect(timerDelay(NOW - 5, NOW)).toBe(0);
    expect(timerDelay(NOW + 500, NOW)).toBe(500);
  });

  it('is capped at the longest a browser timer waits', () => {
    expect(timerDelay(NOW + 10 * MAX_TIMER_DELAY, NOW)).toBe(MAX_TIMER_DELAY);
  });
});

describe('the days', () => {
  it('counts the whole days from one date to another', () => {
    expect(daysFrom('2026-01-01', '2026-01-04')).toBe(3);
    expect(daysFrom('2026-02-27', '2026-03-01')).toBe(2);
  });
});

describe('the come-back reminder', () => {
  const off: ComeBackState = {
    afterDays: 3,
    lastDone: '2026-01-01',
    lastSounded: null,
    hasPractice: true,
    minute: COME_BACK_DEFAULT_MINUTE,
  };
  const at = (date: string, minuteOfDay: number) => ({ date, minuteOfDay });

  it('sounds once the days missed are reached, at its time', () => {
    // Last done on the 1st: the 2nd, 3rd and 4th are the three whole days missed, so it sounds on the 5th.
    expect(comeBackDue(off, at('2026-01-05', 600))).toBe(true);
    expect(comeBackDue(off, at('2026-01-05', 500))).toBe(false);
  });

  it('does not sound before the days missed are reached', () => {
    expect(comeBackDue(off, at('2026-01-03', 600))).toBe(false);
  });

  it('is off without a number of days, without a practice, or without anything done', () => {
    expect(comeBackDue({ ...off, afterDays: null }, at('2026-01-09', 600))).toBe(false);
    expect(comeBackDue({ ...off, hasPractice: false }, at('2026-01-09', 600))).toBe(false);
    expect(comeBackDue({ ...off, lastDone: null }, at('2026-01-09', 600))).toBe(false);
  });

  it('does not sound again until something is done after it sounded', () => {
    expect(comeBackDue({ ...off, lastSounded: '2026-01-05' }, at('2026-01-06', 600))).toBe(false);
    expect(comeBackDue({ ...off, lastSounded: '2026-01-01' }, at('2026-01-06', 600))).toBe(true);
  });

  it('waits for the next day from 21:00, unless its time is that late', () => {
    expect(comeBackDue(off, at('2026-01-05', 1300))).toBe(false);
    expect(comeBackDue({ ...off, minute: 1300 }, at('2026-01-05', 1310))).toBe(true);
  });
});
