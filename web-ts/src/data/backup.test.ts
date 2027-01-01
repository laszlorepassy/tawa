import { describe, expect, it } from 'vitest';
import {
  BackupError,
  type ImportFailure,
  backupFileName,
  backupTime,
  buildBackup,
  formatVersionOf,
  parseAndValidate,
  serialize,
  toData,
} from './backup';
import { readSettings, restoreSettings } from './export';
import type { Data, EntryRow, PracticeRow, SlotRow } from './rows';

const ZONE = 'Europe/Budapest';
const NOW = Date.UTC(2026, 0, 2, 6, 0, 0);

const practice = (over: Partial<PracticeRow> = {}): PracticeRow => ({
  id: 1,
  name: 'Sitting',
  colorArgb: 255,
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
  ...over,
});

const slot = (over: Partial<SlotRow> = {}): SlotRow => ({ id: 1, practiceId: 1, minuteOfDay: 480, enabled: true, ...over });

const entry = (over: Partial<EntryRow> = {}): EntryRow => ({
  practiceId: 1,
  date: '2026-01-02',
  slotId: 1,
  status: 'COMPLETED',
  value: null,
  answeredAt: '2026-01-02T06:00:00Z',
  source: 'IN_APP',
  minutes: 20,
  minuteOfDay: 480,
  note: null,
  ...over,
});

const one: Data = { practices: [practice()], slots: [slot()], entries: [entry()] };

/** kotlinx.serialization's pretty print of [one] with every setting unset. Byte for byte. */
const GOLDEN = `{
    "format": "tawa.backup",
    "formatVersion": 1,
    "exportedAt": "2026-01-02T06:00:00Z",
    "exportedAtZone": "Europe/Budapest",
    "practices": [
        {
            "id": 1,
            "name": "Sitting",
            "colorArgb": 255,
            "notes": null,
            "archived": false,
            "archivedAt": null,
            "createdAt": "2026-01-01T00:00:00Z",
            "slots": [
                {
                    "id": 1,
                    "minuteOfDay": 480,
                    "enabled": true
                }
            ],
            "entries": [
                {
                    "date": "2026-01-02",
                    "slotId": 1,
                    "status": "COMPLETED",
                    "answeredAt": "2026-01-02T06:00:00Z",
                    "source": "IN_APP",
                    "minutes": 20,
                    "minuteOfDay": 480
                }
            ],
            "timerMinutes": 5,
            "practiceType": "TIMED",
            "dailyGoal": 1,
            "malaOffset": 0
        }
    ],
    "settings": {
        "sitting_text_opening": null,
        "sitting_text_dedication": null,
        "update_check": null,
        "update_automatic": null,
        "sitting_sound_start": null,
        "sitting_sound_end": null,
        "sitting_text_opening_own": null,
        "sitting_text_dedication_own": null,
        "sitting_interval_gong": null,
        "sitting_volume": null,
        "sitting_practice_setups": null,
        "windows_language": null,
        "windows_theme": null,
        "text_size": null,
        "come_back_after_days": null
    }
}`;

// ---- Writing

describe('serialize', () => {
  it('matches the kotlinx pretty print byte for byte, defaults left out', () => {
    expect(serialize(buildBackup(one, {}, NOW, ZONE))).toBe(GOLDEN);
  });

  it('the golden file is read back as valid', () => {
    expect(() => parseAndValidate(GOLDEN)).not.toThrow();
  });

  it('writes the settings it is given, and nothing else of the app', () => {
    const backup = buildBackup(one, { windows_theme: 'DARK', windows_reminders_paused: true }, NOW, ZONE);
    expect(backup.settings?.windows_theme).toBe('DARK');
    expect(Object.keys(backup.settings ?? {})).not.toContain('windows_reminders_paused');
  });
});

describe('formatVersion', () => {
  it('is 1 without an untimed practice, 2 with one', () => {
    expect(formatVersionOf([])).toBe(1);
    const untimed = { ...one, practices: [practice({ practiceType: 'UNTIMED' })] };
    expect(buildBackup(untimed, {}, NOW, ZONE).formatVersion).toBe(2);
    expect(buildBackup(one, {}, NOW, ZONE).formatVersion).toBe(1);
  });
});

describe('exportedAt and file name', () => {
  it('writes milliseconds only when there are some', () => {
    expect(buildBackup(one, {}, NOW, ZONE).exportedAt).toBe('2026-01-02T06:00:00Z');
    expect(buildBackup(one, {}, NOW + 123, ZONE).exportedAt).toBe('2026-01-02T06:00:00.123Z');
  });

  it('names the file by the local time of the zone', () => {
    expect(backupFileName(Date.UTC(2026, 11, 31, 17, 45, 0), ZONE)).toBe('tawa-backup-20261231-184500.json');
  });

  it('reads the time back from a file name, and refuses others', () => {
    expect(backupTime('tawa-backup-20261231-184500.json')).toBe('2026-12-31T18:45:00');
    expect(backupTime('tawa-backup-20260230-184500.json')).toBeNull();
    expect(backupTime('tawa-backup-20261231-246000.json')).toBeNull();
    expect(backupTime('other.json')).toBeNull();
  });
});

// ---- Reading

const validEntry = () => ({ date: '2026-01-02', slotId: 1, status: 'COMPLETED', answeredAt: '2026-01-02T06:00:00Z', source: 'IN_APP' });
const validSlot = () => ({ id: 1, minuteOfDay: 480, enabled: true });
const validPractice = () => ({
  id: 7,
  name: 'Sitting',
  colorArgb: 255,
  notes: null,
  archived: false,
  archivedAt: null,
  createdAt: '2026-01-01T00:00:00Z',
  slots: [validSlot()],
  entries: [validEntry()],
  timerMinutes: 5,
  practiceType: 'TIMED',
  dailyGoal: 1,
  malaOffset: 0,
});
const validFile = () => ({
  format: 'tawa.backup',
  formatVersion: 2,
  exportedAt: '2026-01-02T06:00:00Z',
  exportedAtZone: 'Europe/Budapest',
  practices: [validPractice()],
});

const practiceWith = (patch: Record<string, unknown>): string =>
  JSON.stringify({ ...validFile(), practices: [{ ...validPractice(), ...patch }] });
const entryWith = (patch: Record<string, unknown>): string => practiceWith({ entries: [{ ...validEntry(), ...patch }] });
const slotWith = (slots: unknown[]): string => practiceWith({ slots });

/** Why [json] is refused, or `null` when it is accepted. */
const failureOf = (json: string): ImportFailure | null => {
  try {
    parseAndValidate(json);
    return null;
  } catch (e) {
    if (e instanceof BackupError) return e.failure;
    throw e;
  }
};
const MALFORMED: ImportFailure = { kind: 'malformed' };

describe('parseAndValidate: accepts', () => {
  it('a file as the Kotlin apps write it', () => {
    expect(failureOf(JSON.stringify(validFile()))).toBeNull();
  });

  it('ignores keys it does not know, at every level', () => {
    const json = JSON.stringify({
      ...validFile(),
      futureKey: [1, 2],
      practices: [{ ...validPractice(), newField: 'x', entries: [{ ...validEntry(), extra: { a: 1 } }] }],
    });
    expect(failureOf(json)).toBeNull();
  });

  it('a version 1 file without settings or the later fields', () => {
    const backup = parseAndValidate(JSON.stringify({ ...validFile(), formatVersion: 1 }));
    expect(backup.settings).toBeNull();
    expect(backup.practices[0]?.looseMantras).toBe(0);
    expect(backup.practices[0]?.mantraGoal).toBeNull();
  });

  it('optional values as null, or left out', () => {
    expect(failureOf(entryWith({ value: null, minutes: null, minuteOfDay: null, note: null }))).toBeNull();
    expect(failureOf(entryWith({ value: undefined, minutes: undefined }))).toBeNull();
  });

  it('a date of a leap day that exists', () => {
    expect(failureOf(entryWith({ date: '2028-02-29' }))).toBeNull();
  });

  it('an instant with an offset', () => {
    expect(failureOf(practiceWith({ createdAt: '2026-01-01T10:00:00+01:00' }))).toBeNull();
  });
});

describe('parseAndValidate: refuses what the Kotlin apps refuse', () => {
  it('text that is not JSON, or not an object', () => {
    expect(failureOf('not json')).toEqual(MALFORMED);
    expect(failureOf('[1]')).toEqual(MALFORMED);
    expect(failureOf('{"format": "tawa.backup"')).toEqual(MALFORMED);
  });

  it('a missing required key, also a nullable one without a default', () => {
    expect(failureOf(practiceWith({ timerMinutes: undefined }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ slotId: undefined }))).toEqual(MALFORMED);
    expect(failureOf(JSON.stringify({ ...validFile(), exportedAtZone: undefined }))).toEqual(MALFORMED);
  });

  it('null for a required value, also one with a default', () => {
    expect(failureOf(practiceWith({ dailyGoal: null }))).toEqual(MALFORMED);
    expect(failureOf(practiceWith({ looseMantras: null }))).toEqual(MALFORMED);
  });

  it('a wrong type', () => {
    expect(failureOf(JSON.stringify({ ...validFile(), formatVersion: '2' }))).toEqual(MALFORMED);
    expect(failureOf(practiceWith({ archived: 'false' }))).toEqual(MALFORMED);
    expect(failureOf(practiceWith({ colorArgb: true }))).toEqual(MALFORMED);
    expect(failureOf(slotWith([{ ...validSlot(), enabled: 1 }]))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ slotId: '1' }))).toEqual(MALFORMED);
  });

  it('a number that is not an integer, as `1.0` or `1e0` (Kotlin reads them as no Int)', () => {
    const json = JSON.stringify(validFile());
    expect(failureOf(json.replace('"dailyGoal":1,', '"dailyGoal":1.0,'))).toEqual(MALFORMED);
    expect(failureOf(json.replace('"dailyGoal":1,', '"dailyGoal":1e0,'))).toEqual(MALFORMED);
    expect(failureOf(json.replace('"formatVersion":2,', '"formatVersion":2.0,'))).toEqual(MALFORMED);
    expect(failureOf(practiceWith({ dailyGoal: 1.5 }))).toEqual(MALFORMED);
  });

  it('an Int out of its range', () => {
    expect(failureOf(practiceWith({ colorArgb: 2147483648 }))).toEqual(MALFORMED);
  });

  it('a date that does not exist', () => {
    expect(failureOf(entryWith({ date: '2026-02-30' }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ date: '2027-02-29' }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ date: '2026-2-1' }))).toEqual(MALFORMED);
    expect(failureOf(practiceWith({ archivedAt: '2026-13-01' }))).toEqual(MALFORMED);
  });

  it('an instant that does not exist, or has no time', () => {
    expect(failureOf(practiceWith({ createdAt: '2026-01-01' }))).toEqual(MALFORMED);
    expect(failureOf(practiceWith({ createdAt: '2026-01-01T25:00:00Z' }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ answeredAt: '2026-02-30T10:00:00Z' }))).toEqual(MALFORMED);
  });

  it('a newer format version, refused as a whole', () => {
    expect(failureOf(JSON.stringify({ ...validFile(), formatVersion: 3 }))).toEqual({
      kind: 'unsupportedVersion',
      fileVersion: 3,
    });
  });

  it('a newer version with a broken file is malformed, the structure being read first', () => {
    expect(failureOf(JSON.stringify({ ...validFile(), formatVersion: 3, exportedAtZone: undefined }))).toEqual(MALFORMED);
  });

  it('another format name', () => {
    expect(failureOf(JSON.stringify({ ...validFile(), format: 'other' }))).toEqual(MALFORMED);
  });

  it('duplicate slot ids, duplicate reminder times', () => {
    expect(failureOf(slotWith([validSlot(), { ...validSlot(), minuteOfDay: 500 }]))).toEqual(MALFORMED);
    expect(failureOf(slotWith([validSlot(), { id: 2, minuteOfDay: 480, enabled: true }]))).toEqual(MALFORMED);
  });

  it('duplicate entries of one day and slot, where no slot and slot 0 are the same', () => {
    expect(failureOf(practiceWith({ entries: [validEntry(), validEntry()] }))).toEqual(MALFORMED);
    expect(
      failureOf(practiceWith({ entries: [{ ...validEntry(), slotId: null }, { ...validEntry(), slotId: 0 }] })),
    ).toEqual(MALFORMED);
  });

  it('a status that is never stored, a negative value or minutes, a time outside the day, a slot id of 0', () => {
    expect(failureOf(entryWith({ status: 'UNKNOWN' }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ value: -1 }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ minutes: -1 }))).toEqual(MALFORMED);
    expect(failureOf(entryWith({ minuteOfDay: 1440 }))).toEqual(MALFORMED);
    expect(failureOf(slotWith([{ ...validSlot(), minuteOfDay: 1440 }]))).toEqual(MALFORMED);
    expect(failureOf(slotWith([{ ...validSlot(), id: 0 }]))).toEqual(MALFORMED);
  });
});

// ---- Settings and the logic of BackupTest.kt

describe('backup settings', () => {
  it('a file without settings, or with settings it does not know, changes nothing here', () => {
    const before = readSettings({ update_check: false, sitting_interval_gong: 'HALFWAY' });
    const odd = {
      ...validFile(),
      formatVersion: 1,
      settings: {
        sitting_preparation_seconds: 20,
        sitting_interval_gong: 5,
        sitting_text_opening: [1],
        sitting_sets: '[{"name": "Morning", "minutes": 20}]',
      },
    };
    for (const json of [JSON.stringify({ ...validFile(), formatVersion: 1 }), JSON.stringify(odd)]) {
      expect(restoreSettings(before, parseAndValidate(json).settings)).toEqual(before);
    }
  });
});

describe('toData', () => {
  it('a round trip gives back the same rows', () => {
    const data: Data = {
      practices: [
        practice(),
        practice({ id: 2, name: 'Mantra', practiceType: 'COUNT', mantraGoal: 1000, weeklyGoal: 3, looseMantras: 5, mantraOrder: 2, malaOffset: 3 }),
      ],
      slots: [
        slot(),
        slot({ id: 2, minuteOfDay: 1200, enabled: false }),
        slot({ id: 3, practiceId: 2, minuteOfDay: 60 }),
      ],
      entries: [
        entry({ note: 'good' }),
        entry({ slotId: 2, status: 'SKIPPED', minutes: 3, minuteOfDay: 1200 }),
        entry({ date: '2026-01-03', slotId: 0, minutes: null, minuteOfDay: null }),
        entry({ practiceId: 2, slotId: 3, minuteOfDay: 60 }),
        entry({ practiceId: 2, date: '2026-01-02', slotId: -1, value: 4, minutes: null, minuteOfDay: null, answeredAt: '2026-01-02T00:00:00Z' }),
      ],
    };
    const json = serialize(buildBackup(data, {}, NOW, ZONE));
    expect(toData(parseAndValidate(json))).toEqual(data);
  });

  it('counts the new ids from 1, practice by practice, and maps the slots of the entries', () => {
    const backup = parseAndValidate(
      JSON.stringify({
        ...validFile(),
        practices: [
          { ...validPractice(), id: 40, slots: [{ id: 9, minuteOfDay: 480, enabled: true }], entries: [{ ...validEntry(), slotId: 9 }] },
          { ...validPractice(), id: 41, slots: [{ id: 3, minuteOfDay: 600, enabled: true }, { id: 4, minuteOfDay: 700, enabled: false }], entries: [] },
        ],
      }),
    );
    const data = toData(backup);
    expect(data.practices.map((p) => p.id)).toEqual([1, 2]);
    expect(data.slots).toEqual([
      { id: 1, practiceId: 1, minuteOfDay: 480, enabled: true },
      { id: 2, practiceId: 2, minuteOfDay: 600, enabled: true },
      { id: 3, practiceId: 2, minuteOfDay: 700, enabled: false },
    ]);
    expect(data.entries.map((e) => [e.practiceId, e.slotId, e.minuteOfDay])).toEqual([[1, 1, 480]]);
  });

  it('an entry whose reminder time is not in the file is kept as an extra of its day, if it was done', () => {
    const backup = parseAndValidate(
      practiceWith({
        entries: [
          validEntry(),
          { ...validEntry(), slotId: 9, minutes: 10 },
          { ...validEntry(), slotId: 8, status: 'MISSED' },
          { ...validEntry(), date: '2026-01-03', slotId: 9 },
        ],
      }),
    );
    const data = toData(backup);
    expect(data.entries.map((e) => [e.date, e.slotId, e.minutes])).toEqual([
      ['2026-01-02', 1, null],
      ['2026-01-02', -1, 10],
      ['2026-01-03', -1, null],
    ]);
  });

  it('malas of a day become one entry with their sum, and the day as their time', () => {
    const backup = parseAndValidate(
      practiceWith({
        practiceType: 'COUNT',
        slots: [],
        entries: [
          { ...validEntry(), slotId: -1, value: 3, answeredAt: '2026-03-01T12:00:00Z', minutes: undefined },
          { ...validEntry(), slotId: -2, value: 2, answeredAt: '2026-03-01T12:00:00Z', minutes: undefined },
        ],
      }),
    );
    const data = toData(backup);
    expect(data.entries).toHaveLength(1);
    expect(data.entries[0]).toMatchObject({ date: '2026-01-02', slotId: -1, value: 5, answeredAt: '2026-01-02T00:00:00Z', minuteOfDay: null });
  });

  it('coerces what the app cannot hold', () => {
    const backup = parseAndValidate(
      practiceWith({ timerMinutes: 500, dailyGoal: 0, looseMantras: 200, mantraGoal: 0, weeklyGoal: 9, practiceType: 'FUTURE' }),
    );
    expect(toData(backup).practices[0]).toMatchObject({
      timerMinutes: 180,
      dailyGoal: 1,
      looseMantras: 107,
      mantraGoal: null,
      weeklyGoal: 7,
      practiceType: 'TIMED',
    });
  });
});
