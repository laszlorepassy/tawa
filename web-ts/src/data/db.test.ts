import { expect, test } from 'vitest';
import { openNodeDb } from './node-db';

test('a failed transaction writes nothing, and others wait for it', async () => {
  const db = openNodeDb();
  await db.exec('CREATE TABLE t (x INTEGER)');
  const failing = db.transaction(async (exec) => {
    await exec('INSERT INTO t VALUES (?)', [1]);
    throw new Error('no');
  });
  const after = db.exec('INSERT INTO t VALUES (?)', [2]);
  await expect(failing).rejects.toThrow('no');
  await after;
  expect(await db.exec('SELECT x FROM t')).toEqual([{ x: 2 }]);
});
