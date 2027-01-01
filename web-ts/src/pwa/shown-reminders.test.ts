import { describe, expect, it } from 'vitest';
import { loadShown, pickShown, saveShown, SHOWN_KEY } from './shown-reminders';

/** A sessionStorage stand-in: it outlives a "reload" (a new read of the same store), as sessionStorage does. */
const store = () => {
  const data = new Map<string, string>();
  return {
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => void data.set(key, value),
    removeItem: (key: string) => void data.delete(key),
  };
};

type Notice = { occurrenceId: number; practiceName: string };

describe('the reminders shown by a notification', () => {
  // Bug: the map lived only in memory, so after the quiet update's reload a tap on the notification found nothing.
  it('is found again after the page is reloaded', () => {
    const storage = store();
    const shown = new Map<string, Notice>([['tawa-reminder-7', { occurrenceId: 7, practiceName: 'Mantra' }]]);
    saveShown(storage, shown);

    const afterReload = loadShown<Notice>(storage);
    expect(pickShown(afterReload, 'tawa-reminder-7')).toEqual({ occurrenceId: 7, practiceName: 'Mantra' });
  });

  it('keeps the tap on a closed-app push pointed at the latest reminder, also after a reload', () => {
    const storage = store();
    const shown = new Map<string, Notice>([
      ['tawa-reminder-1', { occurrenceId: 1, practiceName: 'A' }],
      ['tawa-reminder-2', { occurrenceId: 2, practiceName: 'B' }],
    ]);
    saveShown(storage, shown);
    expect(pickShown(loadShown<Notice>(storage), 'tawa-push')).toEqual({ occurrenceId: 2, practiceName: 'B' });
  });

  it('is empty when nothing was stored, or what is stored is not of the right shape', () => {
    expect(loadShown(store()).size).toBe(0);
    const storage = store();
    storage.setItem(SHOWN_KEY, '{"not":"a list"}');
    expect(loadShown(storage).size).toBe(0);
    storage.setItem(SHOWN_KEY, 'not json');
    expect(loadShown(storage).size).toBe(0);
  });

  it('is emptied by a tap that has been handled', () => {
    const storage = store();
    const shown = new Map<string, Notice>([['tawa-reminder-3', { occurrenceId: 3, practiceName: 'C' }]]);
    saveShown(storage, shown);
    shown.clear();
    saveShown(storage, shown);
    expect(loadShown(storage).size).toBe(0);
  });
});
