// The database of the tests: SQLite of Node, in memory or in a file.
import { DatabaseSync } from 'node:sqlite';
import { type Db, dbOf } from './db';

export const openNodeDb = (path = ':memory:'): Db => {
  const database = new DatabaseSync(path);
  return dbOf(async (sql, params = []) => database.prepare(sql).all(...params) as any);
};
