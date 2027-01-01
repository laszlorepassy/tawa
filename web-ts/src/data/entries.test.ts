import { describe, expect, test } from 'vitest';
import { resolveOccurrenceInstant } from '../domain/reminders';
import type { Db } from './db';
import {
  addExtra,
  addInterrupted,
  addMantraMalas,
  addToDay,
  amountFromText,
  answerInApp,
  answerOccurrence,
  canChangeMalas,
  clearAnswer,
  correctSittingMinutes,
  countMantra,
  deleteSittings,
  malaDigits,
  parseMalaCount,
  receivedMalas,
  resetLooseMantras,
  setDayNote,
  setDayMalas,
  setSittingNotes,
  setTimesOfDay,
  stepBackMantra,
  type MalaRecord,
} from './entries';
import { createPractice, type NewPractice } from './practices';
import type { Env } from './planner';
import { OCCURRENCE } from './planner';
import { entriesOfDay, findOccurrence, slotsOfPractice } from './queries';
import { openNodeDb } from './node-db';
import { openSchema } from './schema';
import type { EntryRow } from './rows';

const TODAY = '2026-12-01';
const NOW = resolveOccurrenceInstant(TODAY, 7 * 60 + 30);
const env: Env = { alarms: { schedule: async () => true, cancel: async () => {} }, now: () => NOW };
const cancelled: number[] = [];
const envRecording: Env = {
  alarms: { schedule: async () => true, cancel: async (id) => void cancelled.push(id) },
  now: () => NOW,
};

const practice = (overrides: Partial<NewPractice> = {}): NewPractice => ({
  name: 'Shiné',
  colorArgb: 7,
  notes: null,
  timerMinutes: 5,
  practiceType: 'TIMED',
  dailyGoal: 1,
  mantraGoal: null,
  weeklyGoal: null,
  ...overrides,
});

const fresh = async (): Promise<Db> => {
  const db = openNodeDb();
  await openSchema(db);
  return db;
};

const malasOf = (records: (MalaRecord | null)[]): number[] => records.map((r) => r?.malas ?? 0);

describe('the record of malas', () => {
  test('every way of recording malas is noted with its day, and so is what is taken away', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT' }));
    const records: (MalaRecord | null)[] = [];
    records.push((await addMantraMalas(db, env, id, TODAY, 1)).record);
    records.push((await addMantraMalas(db, env, id, TODAY, 1)).record);
    records.push((await setDayMalas(db, env, id, '2026-11-30', 5)).record);
    records.push((await setDayMalas(db, env, id, '2026-11-30', 4)).record);
    records.push((await answerInApp(db, env, { practiceId: id, date: TODAY, slotId: null, status: 'COMPLETED', value: 3 })).record);
    records.push((await clearAnswer(db, env, id, TODAY, null)).record);
    // The same number again changes nothing, and neither does a no.
    records.push((await setDayMalas(db, env, id, '2026-11-30', 4)).record);
    records.push((await answerInApp(db, env, { practiceId: id, date: TODAY, slotId: null, status: 'MISSED' })).record);

    expect(malasOf(records)).toEqual([1, 1, 5, -1, 3, -3, 0, 0]);
    expect(records[2]?.date).toBe('2026-11-30');
    expect(records[0]).toMatchObject({ practiceId: id, atEpochMs: NOW, date: TODAY, isFromSync: false });
  });

  test('the counter notes only the full mala, and a step back is noted too', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT' }));
    const records: (MalaRecord | null)[] = [];
    for (let i = 0; i < 107; i++) records.push((await countMantra(db, env, id, TODAY)).record);
    expect(records.every((r) => r === null)).toBe(true);
    records.push((await countMantra(db, env, id, TODAY)).record);
    records.push((await stepBackMantra(db, env, id, TODAY)).record);
    expect(malasOf(records).filter((m) => m !== 0)).toEqual([1, -1]);
  });

  test('resetting the loose mantras keeps the recorded malas', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT' }));
    for (let i = 0; i < 120; i++) await countMantra(db, env, id, TODAY);
    const before = await entriesOfDay(db.exec, id, TODAY);
    await resetLooseMantras(db, id);
    const [row] = await db.exec('SELECT looseMantras FROM practices WHERE id = ?', [id]);
    expect(row?.looseMantras).toBe(0);
    expect(await entriesOfDay(db.exec, id, TODAY)).toEqual(before);
  });

  test('what another device brings is noted once for each practice, on its day when it is one', () => {
    const row = (practiceId: number, date: string, value: number | null, status = 'COMPLETED'): EntryRow => ({
      practiceId, date, slotId: -1, status: status as EntryRow['status'], value, answeredAt: `${date}T00:00:00Z`,
      source: 'IN_APP', minutes: null, minuteOfDay: null, note: null,
    });
    const received = receivedMalas([row(1, TODAY, 2)], [row(1, TODAY, 5)], NOW);
    expect(received).toEqual([{ practiceId: 1, atEpochMs: NOW, date: TODAY, malas: 3, isFromSync: true }]);

    const twoDays = receivedMalas([], [row(1, TODAY, 1), row(1, '2026-11-30', 2), row(2, TODAY, 4, 'MISSED')], NOW);
    expect(twoDays).toEqual([{ practiceId: 1, atEpochMs: NOW, date: null, malas: 3, isFromSync: true }]);
  });
});

describe('answers and entries', () => {
  test('an answer keeps the note and the length of the sitting already there, and takes the reminder time', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice(), [{ id: 0, minuteOfDay: 480, enabled: true }]);
    const slotId = (await slotsOfPractice(db.exec, id))[0]?.id ?? 0;
    await answerInApp(db, env, { practiceId: id, date: TODAY, slotId, status: 'COMPLETED' });
    await correctSittingMinutes(db, id, TODAY, new Map([[slotId, 20]]));
    await setSittingNotes(db, id, TODAY, new Map([[slotId, '  calm  ']]));

    await answerInApp(db, env, { practiceId: id, date: TODAY, slotId, status: 'COMPLETED' });

    const [entry] = await entriesOfDay(db.exec, id, TODAY);
    expect(entry).toMatchObject({ status: 'COMPLETED', minutes: 20, minuteOfDay: 480, note: 'calm' });
  });

  test('an open occurrence is closed with the answer, and its alarm goes', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice(), [{ id: 0, minuteOfDay: 480, enabled: true }]);
    const slotId = (await slotsOfPractice(db.exec, id))[0]?.id ?? 0;
    const occ = (await db.exec('SELECT id FROM reminder_occurrences WHERE scheduledDate = ?', [TODAY]))[0];
    const occurrenceId = occ?.id as number;

    await answerOccurrence(db, envRecording, occurrenceId, 'COMPLETED');

    expect((await findOccurrence(db.exec, occurrenceId))?.state).toBe(OCCURRENCE.RESOLVED);
    expect((await entriesOfDay(db.exec, id, TODAY)).map((e) => [e.slotId, e.source])).toEqual([[slotId, 'NOTIFICATION']]);
    expect(cancelled).toContain(occurrenceId);
  });

  test('clearing an answer on a closed occurrence reopens it', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice(), [{ id: 0, minuteOfDay: 480, enabled: true }]);
    const slotId = (await slotsOfPractice(db.exec, id))[0]?.id ?? 0;
    const occurrenceId = (await db.exec('SELECT id FROM reminder_occurrences WHERE scheduledDate = ?', [TODAY]))[0]?.id as number;
    await answerOccurrence(db, env, occurrenceId, 'MISSED');

    await clearAnswer(db, env, id, TODAY, slotId, occurrenceId);

    expect(await entriesOfDay(db.exec, id, TODAY)).toEqual([]);
    expect((await findOccurrence(db.exec, occurrenceId))?.state).toBe(OCCURRENCE.FIRED);
  });

  test('extra and interrupted sittings get their own slot id, below zero, and keep their minutes', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice());

    const first = await addExtra(db, env, id, TODAY, 10);
    const second = await addInterrupted(db, env, id, TODAY, 3);

    expect(first.value).toBeLessThan(0);
    expect(second.value).toBe(first.value - 1);
    const rows = await entriesOfDay(db.exec, id, TODAY);
    expect(rows.map((r) => [r.status, r.minutes])).toEqual([['COMPLETED', 10], ['SKIPPED', 3]]);
  });
});

describe('the day corrections', () => {
  test('adding minutes, malas or times of a day keeps the note with the answer it goes to', async () => {
    const db = await fresh();
    const timed = await createPractice(db, env, practice());
    await addToDay(db, env, { id: timed, practiceType: 'TIMED' }, TODAY, 25, '  calm  ');
    const [sitting] = await entriesOfDay(db.exec, timed, TODAY);
    expect(sitting).toMatchObject({ status: 'COMPLETED', minutes: 25, note: 'calm' });

    const counted = await createPractice(db, env, practice({ name: 'Tara', practiceType: 'COUNT' }));
    const malas = await addToDay(db, env, { id: counted, practiceType: 'COUNT' }, TODAY, 5, 'first');
    expect(malas.record?.malas).toBe(5);
    await addToDay(db, env, { id: counted, practiceType: 'COUNT' }, TODAY, 2, 'second');
    const [row] = await entriesOfDay(db.exec, counted, TODAY);
    expect(row).toMatchObject({ value: 7, note: 'first\nsecond' });

    const untimed = await createPractice(db, env, practice({ name: 'Jóga', practiceType: 'UNTIMED' }));
    await addToDay(db, env, { id: untimed, practiceType: 'UNTIMED' }, TODAY, 3, '');
    expect((await entriesOfDay(db.exec, untimed, TODAY)).map((r) => r.status)).toEqual(['COMPLETED', 'COMPLETED', 'COMPLETED']);
  });

  test('the times of a day that is not timed: more are added, of fewer the ones without a note go first', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'UNTIMED' }));
    await setTimesOfDay(db, env, id, TODAY, 3);
    expect(await entriesOfDay(db.exec, id, TODAY)).toHaveLength(3);

    const noted = (await entriesOfDay(db.exec, id, TODAY))[1];
    await setSittingNotes(db, id, TODAY, new Map([[noted?.slotId ?? 0, 'kept']]));

    await setTimesOfDay(db, env, id, TODAY, 1);
    const left = await entriesOfDay(db.exec, id, TODAY);
    expect(left.map((r) => r.note)).toEqual(['kept']);
  });

  test('deleting sittings of a day removes them, and the malas of a day are the number of its answers', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice());
    const extra = await addExtra(db, env, id, TODAY, 8);
    const removed = await deleteSittings(db, env, id, TODAY, [extra.value]);
    expect(removed.record).toBeNull();
    expect(await entriesOfDay(db.exec, id, TODAY)).toEqual([]);
  });

  test('the amounts that can be saved, and the mala counts that can be typed', () => {
    expect([amountFromText('TIMED', '30'), amountFromText('TIMED', '0'), amountFromText('TIMED', '1441')]).toEqual([30, null, null]);
    expect([amountFromText('COUNT', '12'), amountFromText('COUNT', '0')]).toEqual([12, null]);
    expect(amountFromText('UNTIMED', '3')).toBe(3);
    expect(parseMalaCount(' 12 ')).toBe(12);
    for (const text of ['', '0', '-3', '2.5', '10000', 'x']) expect(parseMalaCount(text), text).toBeNull();
    expect(malaDigits('12a345678')).toBe('1234');
    expect(canChangeMalas({ practiceId: 2, type: 'COUNT' }, new Set([1]))).toBe(false);
    expect(canChangeMalas({ practiceId: 1, type: 'COUNT' }, new Set([1]))).toBe(true);
    expect(canChangeMalas({ practiceId: 2, type: 'TIMED' }, new Set())).toBe(true);
  });
});

describe('the note of a day', () => {
  const notesOf = async (db: Db, id: number) => (await entriesOfDay(db.exec, id, TODAY)).map((e) => e.note);

  test('goes with the last thing done, in place of the notes there were', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'UNTIMED' }));
    await addToDay(db, env, { id, practiceType: 'UNTIMED' }, TODAY, 1, 'first');
    await addToDay(db, env, { id, practiceType: 'UNTIMED' }, TODAY, 1, 'second');

    await setDayNote(db, id, TODAY, ' both ');
    expect((await notesOf(db, id)).filter((n) => n !== null)).toEqual(['both']);

    await setDayNote(db, id, TODAY, '  ');
    expect((await notesOf(db, id)).filter((n) => n !== null)).toEqual([]);
  });

  test('the malas of a day take a note, and a day with nothing done takes none', async () => {
    const db = await fresh();
    const id = await createPractice(db, env, practice({ practiceType: 'COUNT' }));
    await setDayNote(db, id, TODAY, 'nothing yet');
    expect(await notesOf(db, id)).toEqual([]);

    await setDayMalas(db, env, id, TODAY, 2);
    await setDayNote(db, id, TODAY, 'quiet');
    expect(await notesOf(db, id)).toEqual(['quiet']);
  });
});
