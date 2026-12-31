import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { expect, test } from 'vitest';
import type { Db } from './db';
import { openNodeDb } from './node-db';
import { IDENTITY_HASH, openSchema } from './schema';
import { entriesOfPractice, malaDays, malaTotal, findPractice, slotsOfPractice, unresolvedOccurrences } from './queries';

// The schemas Room exported: the same files the Kotlin tests read.
const SCHEMAS = fileURLToPath(new URL('../../../shared/schemas/hu.repassylaszlo.tawa.core.data.AppDatabase/', import.meta.url));

interface ExportedTable {
  tableName: string;
  createSql: string;
  fields: { columnName: string; notNull?: boolean }[];
  primaryKey: { columnNames: string[] };
  indices?: { createSql: string }[];
}

const exported = (version: number): { entities: ExportedTable[]; setupQueries: string[]; identityHash: string } => {
  const json = JSON.parse(readFileSync(`${SCHEMAS}${version}.json`, 'utf8'));
  return json.database;
};

/** Makes a database as Room of [version] made it, from its exported schema. */
const buildVersion = async (db: Db, version: number): Promise<void> => {
  const { entities, setupQueries } = exported(version);
  for (const table of entities) {
    await db.exec(table.createSql.replaceAll('${TABLE_NAME}', table.tableName));
    for (const index of table.indices ?? []) {
      await db.exec(index.createSql.replaceAll('${TABLE_NAME}', table.tableName));
    }
  }
  for (const query of setupQueries) await db.exec(query);
  await db.exec(`PRAGMA user_version = ${version}`);
};

/** Everything that defines the tables: columns, indices, foreign keys. Names and order, as SQLite reports them. */
const structure = async (db: Db) => {
  const tables = await db.exec(
    "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name",
  );
  const result: Record<string, unknown> = {};
  for (const { name } of tables) {
    const table = `\`${name as string}\``;
    const indexes = await db.exec(`PRAGMA index_list(${table})`);
    result[name as string] = {
      columns: await db.exec(`PRAGMA table_info(${table})`),
      indexes: await Promise.all(indexes.map(async (index) => ({
        ...index,
        columns: await db.exec(`PRAGMA index_info(\`${index.name as string}\`)`),
      }))),
      foreignKeys: await db.exec(`PRAGMA foreign_key_list(${table})`),
    };
  }
  return result;
};

const identityOf = async (db: Db): Promise<unknown> =>
  (await db.exec('SELECT identity_hash FROM room_master_table WHERE id = 42'))[0]?.identity_hash;

test('a new database has the tables, indices and columns of the exported version 5', async () => {
  const db = openNodeDb();
  await openSchema(db);
  const { entities, identityHash } = exported(5);
  for (const table of entities) {
    const columns = await db.exec(`PRAGMA table_info(\`${table.tableName}\`)`);
    expect(columns.map((c) => c.name)).toEqual(table.fields.map((f) => f.columnName));
    expect(columns.filter((c) => c.pk !== 0).map((c) => c.name)).toEqual(table.primaryKey.columnNames);
    for (const field of table.fields) {
      const column = columns.find((c) => c.name === field.columnName);
      expect(column?.notnull === 1).toBe(field.notNull === true);
    }
  }
  expect(await identityOf(db)).toBe(identityHash);
  expect(identityHash).toBe(IDENTITY_HASH);
  expect(await db.exec('PRAGMA user_version')).toEqual([{ user_version: 5 }]);
  expect(await db.exec('PRAGMA foreign_keys')).toEqual([{ foreign_keys: 1 }]);
});

for (const version of [1, 2, 3, 4]) {
  test(`a version ${version} database migrates to the same structure as a new one`, async () => {
    const fresh = openNodeDb();
    await openSchema(fresh);

    const old = openNodeDb();
    await buildVersion(old, version);
    await openSchema(old);

    expect(await structure(old)).toEqual(await structure(fresh));
    expect(await identityOf(old)).toBe(IDENTITY_HASH);
    expect(await old.exec('PRAGMA user_version')).toEqual([{ user_version: 5 }]);
  });
}

test('a version 1 database keeps its data, with the new columns empty', async () => {
  const db = openNodeDb();
  await buildVersion(db, 1);
  await db.exec(
    "INSERT INTO practices VALUES (4, 'Vajrasattva', 7, 'note', 0, NULL, '2026-01-01T00:00:00Z', 5, 'COUNT', 3, 120)",
  );
  await db.exec('INSERT INTO reminder_slots VALUES (9, 4, 480, 1)');
  await openSchema(db);

  const practice = await findPractice(db.exec, 4);
  expect(practice).toMatchObject({ notes: 'note', malaOffset: 120, looseMantras: 0, mantraOrder: null, mantraGoal: null });
  expect(practice?.weeklyGoal).toBeNull();
  expect((await slotsOfPractice(db.exec, 4))[0]).toMatchObject({ id: 9, minuteOfDay: 480, enabled: true });
});

test('a version 2 database: the malas of a day become one row, the rest of the data stays', async () => {
  const db = openNodeDb();
  await buildVersion(db, 2);
  await db.exec(
    'INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, dailyGoal, ' +
      'malaOffset, looseMantras) VALUES (4, ?, 7, 0, ?, 5, ?, 3, 120, 12)',
    ['Vajrasattva', '2026-01-01T00:00:00Z', 'COUNT'],
  );
  await db.exec('INSERT INTO reminder_slots VALUES (9, 4, 480, 1, NULL)');
  const columns = 'practiceId, date, slotId, status, value, answeredAt, source, minutes, minuteOfDay';
  for (const row of [
    "4, '2026-12-01', 9, 'COMPLETED', 2, '2026-12-01T08:03:00Z', 'NOTIFICATION', NULL, 480",
    "4, '2026-12-01', -1, 'COMPLETED', 1, '2026-12-01T09:10:00Z', 'IN_APP', NULL, NULL",
    "4, '2026-12-01', -2, 'COMPLETED', 5, '2026-12-01T10:20:00Z', 'IN_APP', NULL, NULL",
    "4, '2026-12-02', -1, 'COMPLETED', 3, '2026-12-02T10:20:00Z', 'IN_APP', NULL, NULL",
    "4, '2026-12-02', -2, 'COMPLETED', NULL, '2026-12-02T11:20:00Z', 'IN_APP', 10, 680",
  ]) {
    await db.exec(`INSERT INTO entries (${columns}) VALUES (${row})`);
  }
  await openSchema(db);

  const rows = (await entriesOfPractice(db.exec, 4))
    .map((e) => [e.date, e.slotId, e.value, e.answeredAt, e.minuteOfDay]);
  expect(rows).toEqual([
    ['2026-12-01', 9, 2, '2026-12-01T00:00:00Z', null],
    ['2026-12-01', -1, 6, '2026-12-01T00:00:00Z', null],
    ['2026-12-02', -1, 3, '2026-12-02T00:00:00Z', null],
    ['2026-12-02', -2, null, '2026-12-02T11:20:00Z', 680],
  ]);
  expect(await malaDays(db.exec)).toEqual(expect.arrayContaining([
    { practiceId: 4, date: '2026-12-01', malas: 8, extras: 6 },
    { practiceId: 4, date: '2026-12-02', malas: 3, extras: 3 },
  ]));
  expect(await malaTotal(db.exec, 4)).toBe(120 + 8 + 3);
});

test('a version 3 database keeps everything and has no mantra goal yet', async () => {
  const db = openNodeDb();
  await buildVersion(db, 3);
  await db.exec(
    "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, dailyGoal, " +
      "malaOffset, looseMantras) VALUES (4, 'Vajrasattva', 7, 0, '2026-01-01T00:00:00Z', 5, 'COUNT', 3, 120, 12)",
  );
  await openSchema(db);
  const practice = await findPractice(db.exec, 4);
  expect(practice).toMatchObject({ dailyGoal: 3, malaOffset: 120, looseMantras: 12, mantraGoal: null });
});

test('a version 4 database keeps everything and has no weekly goal yet', async () => {
  const db = openNodeDb();
  await buildVersion(db, 4);
  await db.exec(
    "INSERT INTO practices (id, name, colorArgb, archived, createdAt, timerMinutes, practiceType, dailyGoal, " +
      "malaOffset, looseMantras, mantraGoal) VALUES (4, 'Vajrasattva', 7, 0, '2026-01-01T00:00:00Z', 5, 'COUNT', " +
      "3, 120, 12, 111111)",
  );
  await openSchema(db);
  expect(await findPractice(db.exec, 4)).toMatchObject({ mantraGoal: 111111, weeklyGoal: null });
});

test('a database of a newer version is refused, and nothing is written to it', async () => {
  const db = openNodeDb();
  await db.exec('PRAGMA user_version = 6');
  await expect(openSchema(db)).rejects.toThrow('version 6');
  expect(await db.exec('PRAGMA user_version')).toEqual([{ user_version: 6 }]);
  expect(await db.exec("SELECT name FROM sqlite_master WHERE name = 'practices'")).toEqual([]);
});

test('an unresolved occurrence query is available on a migrated database', async () => {
  const db = openNodeDb();
  await buildVersion(db, 1);
  await openSchema(db);
  expect(await unresolvedOccurrences(db.exec)).toEqual([]);
});
