import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { gongOn, remindersPaused, setGongOn, setRemindersPaused } from './reminder-settings';

// A browser's localStorage, for the test: the settings are kept there as the Kotlin web app keeps them.
const store = new Map<string, string>();
const fakeStorage = {
  getItem: (key: string) => store.get(key) ?? null,
  setItem: (key: string, value: string) => void store.set(key, value),
  removeItem: (key: string) => void store.delete(key),
};

beforeEach(() => {
  store.clear();
  (globalThis as { localStorage?: unknown }).localStorage = fakeStorage;
});

afterEach(() => {
  delete (globalThis as { localStorage?: unknown }).localStorage;
});

describe('the switches of the reminders', () => {
  it('are not paused and ring with the gong until turned off', () => {
    expect(remindersPaused()).toBe(false);
    expect(gongOn()).toBe(true);
  });

  it('are kept as the switches of the page: paused until resumed, and the gong off', () => {
    setRemindersPaused(true);
    setGongOn(false);
    expect(remindersPaused()).toBe(true);
    expect(gongOn()).toBe(false);
    setRemindersPaused(false);
    expect(remindersPaused()).toBe(false);
  });
});
