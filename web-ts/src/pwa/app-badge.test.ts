import { describe, expect, test, vi } from 'vitest';
import type { TodayPracticeRow, TodaySlot } from '../domain/today';
import type { DayStatus, EntryStatus } from '../domain/model';
import { applyBadge, badgeFor, openReminderCount } from './app-badge';

const slot = (status: EntryStatus, slotId = 1): TodaySlot => ({
  slotId,
  minuteOfDay: 8 * 60,
  status,
  occurrenceId: null,
});

const row = (
  slots: TodaySlot[],
  overrides: Partial<TodayPracticeRow> = {},
): TodayPracticeRow => ({
  practiceId: 1,
  practiceName: 'Shiné',
  dayStatus: 'PENDING' as DayStatus,
  colorArgb: 7,
  slots,
  goal: { target: slots.length, type: 'TIMED' },
  done: 0,
  week: null,
  ...overrides,
});

describe('openReminderCount', () => {
  test('counts the unanswered times of the practices', () => {
    const rows = [row([slot('UNKNOWN', 1), slot('UNKNOWN', 2), slot('COMPLETED', 3)]), row([slot('UNKNOWN', 4)])];
    expect(openReminderCount(rows)).toBe(3);
  });

  test('zero without rows, and for answered times only', () => {
    expect(openReminderCount([])).toBe(0);
    expect(openReminderCount([row([slot('COMPLETED'), slot('SKIPPED', 2)])])).toBe(0);
  });

  test('leaves out a practice whose day is complete: it is in the done part of the screen', () => {
    const done = row([slot('UNKNOWN', 1), slot('UNKNOWN', 2)], { dayStatus: 'ALL_COMPLETED', done: 2 });
    expect(openReminderCount([done, row([slot('UNKNOWN', 3)])])).toBe(1);
  });

  test('leaves out a practice whose week is met', () => {
    const weekMet = row([slot('UNKNOWN', 1)], { week: { done: 3, target: 3, met: true } });
    expect(openReminderCount([weekMet])).toBe(0);
  });

  test('keeps a practice whose week is not yet met', () => {
    const weekOpen = row([slot('UNKNOWN', 1)], { week: { done: 1, target: 3, met: false } });
    expect(openReminderCount([weekOpen])).toBe(1);
  });
});

describe('badgeFor', () => {
  test('sets the count while reminders are on', () => {
    expect(badgeFor(4, false)).toEqual({ kind: 'set', count: 4 });
  });

  test('clears at zero', () => {
    expect(badgeFor(0, false)).toEqual({ kind: 'clear' });
  });

  test('clears while the reminders are paused', () => {
    expect(badgeFor(4, true)).toEqual({ kind: 'clear' });
  });
});

describe('applyBadge', () => {
  test('sets and clears through the Badging API', () => {
    const setAppBadge = vi.fn(() => Promise.resolve());
    const clearAppBadge = vi.fn(() => Promise.resolve());
    applyBadge({ kind: 'set', count: 2 }, { setAppBadge, clearAppBadge });
    expect(setAppBadge).toHaveBeenCalledWith(2);
    applyBadge({ kind: 'clear' }, { setAppBadge, clearAppBadge });
    expect(clearAppBadge).toHaveBeenCalledTimes(1);
  });

  test('does nothing where the browser has no badge', () => {
    expect(() => applyBadge({ kind: 'set', count: 2 }, {})).not.toThrow();
    expect(() => applyBadge({ kind: 'clear' }, undefined)).not.toThrow();
  });

  test('a refusal by the browser is not an error', async () => {
    const setAppBadge = vi.fn(() => Promise.reject(new Error('refused')));
    applyBadge({ kind: 'set', count: 1 }, { setAppBadge });
    await Promise.resolve();
    expect(setAppBadge).toHaveBeenCalledTimes(1);
  });
});
