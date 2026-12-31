import { expect, test } from 'vitest';
import type { Db } from './db';
import { openNodeDb } from './node-db';
import { openSchema } from './schema';
import {
  addMalas,
  allPractices,
  deleteAllPractices,
  deletePractice,
  entriesOfDay,
  findOccurrenceBySlotDate,
  insertEntry,
  insertPractice,
  insertSlot,
  malaDays,
  malaTotal,
  setMalasOfDay,
  unresolvedOccurrences,
  upsertEntry,
  upsertOccurrence,
  type OccurrenceRow,
} from './queries';
import type { EntryRow, PracticeRow } from './rows';

const practice = (overrides: Partial<PracticeRow> = {}): PracticeRow => ({
  id: 0,
  name: 'Shiné',
  colorArgb: 7,
  notes: null,
  archived: false,
  archivedAt: null,
  createdAt: '2026-01-01T00:00:00Z',
  timerMinutes: 5,
  practiceType: 'TIMED',
  dailyGoal: 1,
  malaOffset: 0,
  mantraOrder: null,
  looseMantras: 0,
  mantraGoal: null,
  weeklyGoal: null,
  ...overrides,
});

const entry = (overrides: Partial<EntryRow> = {}): EntryRow => ({
  practiceId: 1,
  date: '2026-12-01',
  slotId: 0,
  status: 'COMPLETED',
  value: null,
  answeredAt: '2026-12-01T08:00:00Z',
  source: 'IN_APP',
  minutes: null,
  minuteOfDay: null,
  note: null,
  ...overrides,
});

const occurrence = (overrides: Partial<OccurrenceRow> = {}): OccurrenceRow => ({
  id: 0,
  practiceId: 1,
  slotId: 1,
  scheduledDate: '2026-12-01',
  scheduledAtEpochMs: 1,
  state: 'ARMED',
  exact: true,
  notifiedAtEpochMs: null,
  resolveDeadlineMs: 2,
  ...overrides,
});

const seeded = async (): Promise<Db> => {
  const db = openNodeDb();
  await openSchema(db);
  await insertPractice(db.exec, practice());
  return db;
};

test('deleting a practice cascades to its reminder times, entries and occurrences', async () => {
  const db = await seeded();
  const slot = await insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true });
  await insertEntry(db.exec, entry({ slotId: slot }));
  await upsertOccurrence(db.exec, occurrence({ slotId: slot }));

  await deletePractice(db.exec, 1);

  expect(await allPractices(db.exec)).toEqual([]);
  expect(await db.exec('SELECT COUNT(*) AS n FROM reminder_slots')).toEqual([{ n: 0 }]);
  expect(await db.exec('SELECT COUNT(*) AS n FROM entries')).toEqual([{ n: 0 }]);
  expect(await db.exec('SELECT COUNT(*) AS n FROM reminder_occurrences')).toEqual([{ n: 0 }]);
});

test('deleting all practices cascades too', async () => {
  const db = await seeded();
  await insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true });
  await deleteAllPractices(db.exec);
  expect(await db.exec('SELECT COUNT(*) AS n FROM reminder_slots')).toEqual([{ n: 0 }]);
});

test('the upsert of an entry keeps its row, so its id stays and nothing cascades', async () => {
  const db = await seeded();
  const slot = await insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true });
  const first = await upsertEntry(db.exec, entry({ slotId: slot, value: null }));
  const second = await upsertEntry(db.exec, entry({ slotId: slot, status: 'SKIPPED', note: 'later', minutes: 3 }));

  expect(second).toBe(first);
  expect(await entriesOfDay(db.exec, 1, '2026-12-01')).toEqual([
    entry({ slotId: slot, status: 'SKIPPED', note: 'later', minutes: 3 }),
  ]);
  expect(await allPractices(db.exec)).toHaveLength(1);
});

test('the upsert of an occurrence on the same day and slot keeps its id', async () => {
  const db = await seeded();
  const slot = await insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true });
  const first = await upsertOccurrence(db.exec, occurrence({ slotId: slot, state: 'ARMED' }));
  const again = await upsertOccurrence(db.exec, occurrence({ slotId: slot, state: 'RESOLVED', exact: false }));

  expect(again).toBe(first);
  expect(await findOccurrenceBySlotDate(db.exec, 1, slot, '2026-12-01')).toMatchObject({
    id: first,
    state: 'RESOLVED',
    exact: false,
  });
  expect(await unresolvedOccurrences(db.exec)).toEqual([]);
});

test('a plain insert of an entry that is already there is an error', async () => {
  const db = await seeded();
  await insertEntry(db.exec, entry());
  await expect(insertEntry(db.exec, entry())).rejects.toThrow();
});

test('a reminder time is unique per practice', async () => {
  const db = await seeded();
  await insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true });
  await expect(insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true })).rejects.toThrow();
});

test('the malas said without a reminder: one row a day, lowered first where the reminders answered more', async () => {
  const db = await seeded();
  const slot = await insertSlot(db.exec, { id: 0, practiceId: 1, minuteOfDay: 480, enabled: true });
  await upsertEntry(db.exec, entry({ slotId: slot, value: 3, source: 'NOTIFICATION' }));

  await addMalas(db.exec, 1, '2026-12-01', 4);
  expect(await malaTotal(db.exec, 1)).toBe(7);

  await setMalasOfDay(db.exec, 1, '2026-12-01', 5);
  expect(await malaTotal(db.exec, 1)).toBe(5);
  expect(await malaDays(db.exec)).toEqual([{ practiceId: 1, date: '2026-12-01', malas: 5, extras: 2 }]);

  await setMalasOfDay(db.exec, 1, '2026-12-01', 1);
  expect(await malaTotal(db.exec, 1)).toBe(1);
  const day = await entriesOfDay(db.exec, 1, '2026-12-01');
  expect(day.map((e) => [e.slotId, e.value])).toEqual([[slot, 1]]);
  expect(day[0]?.minutes).toBeNull();

  // Taking malas away from a day without any leaves the reminder answers alone.
  await addMalas(db.exec, 1, '2026-12-01', -1);
  expect(await entriesOfDay(db.exec, 1, '2026-12-01')).toEqual([expect.objectContaining({ slotId: slot, value: 1 })]);
});

test('malas of a day without a reminder take the first extra slot, and the offset counts in the total', async () => {
  const db = await seeded();
  await db.exec('UPDATE practices SET malaOffset = 100 WHERE id = 1');
  await addMalas(db.exec, 1, '2026-12-01', 2);
  await addMalas(db.exec, 1, '2026-12-02', 5);
  expect((await entriesOfDay(db.exec, 1, '2026-12-01')).map((e) => e.slotId)).toEqual([-1]);
  expect(await entriesOfDay(db.exec, 1, '2026-12-01').then((r) => r[0]?.answeredAt)).toBe('2026-12-01T00:00:00Z');
  expect(await malaTotal(db.exec, 1)).toBe(107);
});
