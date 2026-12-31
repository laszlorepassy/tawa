import { describe, expect, test } from 'vitest';
import { resolveOccurrenceInstant } from '../domain/reminders';
import texts from '../texts.json';
import type { Db } from './db';
import { deletePractice } from './practices';
import type { Env } from './planner';
import {
  PRESET_IDS,
  PRESETS,
  createDefaultPractice,
  createPreset,
  findPreset,
  presetName,
  presetSlots,
  type PresetId,
} from './presets';
import { allPractices, allSyncItems, slotsOfPractice } from './queries';
import { openNodeDb } from './node-db';
import { openSchema } from './schema';

const NOW = resolveOccurrenceInstant('2026-12-01', 7 * 60);
const env: Env = { alarms: { schedule: async () => true, cancel: async () => {} }, now: () => NOW };

const clockOf = (minute: number): string => `${String(Math.floor(minute / 60)).padStart(2, '0')}:${String(minute % 60).padStart(2, '0')}`;

const fresh = async (): Promise<Db> => {
  const db = openNodeDb();
  await openSchema(db);
  return db;
};

describe('the templates', () => {
  test('Gompa is eight sittings a day, of five minutes each', () => {
    const preset = PRESETS.TAWA;
    expect(presetName('TAWA', 'en')).toBe('Gompa');
    expect(preset).toMatchObject({ type: 'TIMED', timerMinutes: 5, dailyGoal: 8 });
    expect(presetSlots('TAWA').map((s) => clockOf(s.minuteOfDay))).toEqual([
      '06:00', '07:25', '09:45', '13:20', '16:00', '18:00', '20:00', '22:00',
    ]);
  });

  test('the first one is for any practice, half an hour at seven in the morning', () => {
    const first = PRESET_IDS[0] as PresetId;
    expect(first).toBe('ANY');
    expect(PRESETS.ANY).toMatchObject({ type: 'TIMED', timerMinutes: 30, dailyGoal: 1 });
    expect(presetSlots('ANY').map((s) => clockOf(s.minuteOfDay))).toEqual(['07:00']);
  });

  test('Zazen is twenty-five minutes in the morning and in the evening', () => {
    expect(PRESETS.ZAZEN).toMatchObject({ type: 'TIMED', timerMinutes: 25, dailyGoal: 2 });
    expect(presetSlots('ZAZEN').map((s) => clockOf(s.minuteOfDay))).toEqual(['06:45', '20:00']);
  });

  test('the two mantras are counted, once a day, at half past eight in the evening', () => {
    for (const id of ['AVALOKITESHVARA', 'OTHER_MANTRA'] as const) {
      expect(PRESETS[id]).toMatchObject({ type: 'COUNT', dailyGoal: 1 });
      expect(presetSlots(id).map((s) => clockOf(s.minuteOfDay))).toEqual(['20:30']);
    }
  });

  test('the default practice is only done or not, once a day, without a reminder', () => {
    expect(presetName('MOVEMENT', 'en')).toBe('Qigong or Tai Chi or Yoga');
    expect(PRESETS.MOVEMENT).toMatchObject({ type: 'UNTIMED', dailyGoal: 1 });
    expect(presetSlots('MOVEMENT')).toEqual([]);
  });

  test('ngondro is five counted practices to 111 111, each at eight in the evening', () => {
    const ngondro: PresetId[] = ['REFUGE', 'BODHICITTA', 'VAJRASATTVA', 'MANDALA', 'GURU_YOGA'];
    expect(ngondro.map((id) => presetName(id, 'en'))).toEqual([
      'Refuge and prostrations', 'Bodhicitta', 'Vajrasattva', 'Mandala offering', 'Guru yoga',
    ]);
    for (const id of ngondro) {
      expect(PRESETS[id]).toMatchObject({ type: 'COUNT', mantraGoal: 111_111 });
      expect(presetSlots(id).map((s) => clockOf(s.minuteOfDay))).toEqual(['20:00']);
    }
  });

  test('every template has its own name and colour, and its times are in order', () => {
    const names = PRESET_IDS.map((id) => presetName(id, 'en'));
    const colors = PRESET_IDS.map((id) => PRESETS[id].color);
    expect(new Set(names).size).toBe(PRESET_IDS.length);
    expect(new Set(colors).size).toBe(PRESET_IDS.length);
    for (const id of PRESET_IDS) {
      const minutes = presetSlots(id).map((s) => s.minuteOfDay);
      expect(minutes).toEqual([...minutes].sort((a, b) => a - b));
    }
  });

  test('every name is in every language that texts.json has', () => {
    for (const id of PRESET_IDS) {
      for (const language of Object.keys(texts) as (keyof typeof texts)[]) {
        expect(presetName(id, language).length).toBeGreaterThan(0);
      }
    }
    expect(presetName('ANY', 'hu')).toBe('Gyakorlásom');
  });
});

describe('finding a template by its name', () => {
  test('a name in any language, or a former one, with the same type, is the template', () => {
    expect(findPreset('Gompa', 'TIMED')).toEqual({ id: 'TAWA', reminders: presetSlots('TAWA').map((s) => s.minuteOfDay) });
    expect(findPreset('Gyakorlásom', 'TIMED')?.id).toBe('ANY');
    expect(findPreset('TAWA', 'TIMED')?.id).toBe('TAWA');
    expect(findPreset('Your mantra', 'COUNT')?.id).toBe('OTHER_MANTRA');
  });

  test('another type, or another name, is none', () => {
    expect(findPreset('Gompa', 'COUNT')).toBeNull();
    expect(findPreset('Gompa renamed', 'TIMED')).toBeNull();
  });
});

describe('creating templates', () => {
  test('a template is created in the language asked for, with its reminders and goal', async () => {
    const db = await fresh();
    const id = await createPreset(db, env, 'TAWA', 'hu');

    const [row] = await allPractices(db.exec);
    expect(row).toMatchObject({ id, name: 'Gompa', timerMinutes: 5, dailyGoal: 8, practiceType: 'TIMED' });
    expect(await slotsOfPractice(db.exec, id)).toHaveLength(8);
  });

  test('the default practice is made once, and not again after it was deleted', async () => {
    const db = await fresh();
    await createDefaultPractice(db, env, 'en');
    await createDefaultPractice(db, env, 'en');

    const practices = await allPractices(db.exec);
    expect(practices.map((p) => [p.name, p.practiceType])).toEqual([['Qigong or Tai Chi or Yoga', 'UNTIMED']]);
    expect((await allSyncItems(db.exec)).map((i) => [i.kind, i.practice])).toEqual([['PRACTICE', 'default-practice']]);

    await deletePractice(db, env, practices[0]?.id ?? 0);
    await createDefaultPractice(db, env, 'en');
    expect(await allPractices(db.exec)).toEqual([]);
  });

  test('a default practice that the owner renamed is still the one there', async () => {
    const db = await fresh();
    await createDefaultPractice(db, env, 'hu');
    await db.exec("UPDATE practices SET name = 'Csend'");
    await createDefaultPractice(db, env, 'hu');
    expect((await allPractices(db.exec)).map((p) => p.name)).toEqual(['Csend']);
  });
});
