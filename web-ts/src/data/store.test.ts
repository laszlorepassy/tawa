import { expect, test } from 'vitest';
import { openNodeDb } from './node-db';
import { openSchema } from './schema';
import { loadData, replaceData } from './store';
import { insertEntry, insertPractice, insertSlot } from './queries';
import type { Data, EntryRow, PracticeRow } from './rows';

const practice = (name: string): PracticeRow => ({
  id: 0,
  name,
  colorArgb: 7,
  notes: 'a note',
  archived: name === 'Old',
  archivedAt: name === 'Old' ? '2026-06-01' : null,
  createdAt: '2026-01-01T00:00:00Z',
  timerMinutes: 5,
  practiceType: 'COUNT',
  dailyGoal: 2,
  malaOffset: 12,
  mantraOrder: 1,
  looseMantras: 3,
  mantraGoal: 1000,
  weeklyGoal: 4,
});

const seededDb = async () => {
  const db = openNodeDb();
  await openSchema(db);
  const first = await insertPractice(db.exec, practice('Meditate'));
  const second = await insertPractice(db.exec, practice('Old'));
  const slot = await insertSlot(db.exec, { id: 0, practiceId: first, minuteOfDay: 480, enabled: false });
  await insertSlot(db.exec, { id: 0, practiceId: second, minuteOfDay: 600, enabled: true });
  const row = (overrides: Partial<EntryRow>): EntryRow => ({
    practiceId: first, date: '2026-12-01', slotId: slot, status: 'COMPLETED', value: null,
    answeredAt: '2026-12-01T08:03:00Z', source: 'NOTIFICATION', minutes: 10, minuteOfDay: 480, note: 'ok', ...overrides,
  });
  await insertEntry(db.exec, row({}));
  await insertEntry(db.exec, row({ slotId: -1, value: 4, answeredAt: '2026-12-01T00:00:00Z', minutes: null, minuteOfDay: null, note: null, source: 'IN_APP' }));
  await insertEntry(db.exec, row({ practiceId: second, slotId: 0, status: 'MISSED', date: '2026-05-30', minuteOfDay: null, minutes: null, source: 'IN_APP', answeredAt: '2026-05-30T00:00:00Z' }));
  return db;
};

test('what is loaded and written back is the same, with new ids and the slot ids of the entries followed', async () => {
  const db = await seededDb();
  const before = await loadData(db);
  await replaceData(db, before);
  const after = await loadData(db);

  const practiceIds = new Map(before.practices.map((p, i) => [p.id, after.practices[i]?.id]));
  expect(after.practices.map((p) => p.id).every((id, i) => id > (before.practices[i]?.id ?? 0))).toBe(true);
  expect(after.practices.map(({ id: _id, ...p }) => p)).toEqual(before.practices.map(({ id: _id, ...p }) => p));

  const slotIds = new Map(before.slots.map((s, i) => [s.id, after.slots[i]?.id]));
  expect(after.slots).toEqual(before.slots.map((s) => ({
    ...s,
    id: slotIds.get(s.id),
    practiceId: practiceIds.get(s.practiceId),
  })));

  const expected: EntryRow[] = before.entries.map((e) => ({
    ...e,
    practiceId: practiceIds.get(e.practiceId) as number,
    slotId: e.slotId > 0 ? (slotIds.get(e.slotId) as number) : e.slotId,
  }));
  expect(after.entries).toEqual(expected);
});

test('an import that fails halfway writes nothing', async () => {
  const db = await seededDb();
  const before = await loadData(db);
  const broken: Data = {
    practices: [before.practices[0] as PracticeRow],
    slots: [],
    entries: [{ ...(before.entries[0] as EntryRow), practiceId: 99 }],
  };
  await expect(replaceData(db, broken)).rejects.toThrow('no practice');
  expect(await loadData(db)).toEqual(before);
});

test('replacing the data with nothing empties the database', async () => {
  const db = await seededDb();
  await replaceData(db, { practices: [], slots: [], entries: [] });
  expect(await loadData(db)).toEqual({ practices: [], slots: [], entries: [] });
});
