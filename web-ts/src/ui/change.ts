// A change of the data that may move malas: its record is noted in the mala log (MalaLog.kt).
import { write } from '../data/app-db.svelte';
import type { Db } from '../data/db';
import type { Noted } from '../data/entries';
import { noteMalaRecords } from '../data/mala-log';
import { allPractices } from '../data/queries';

/** Runs one change; the malas it moved are noted in the mala records, and its value is given back. */
export const change = <T>(work: (db: Db) => Promise<Noted<T>>): Promise<T> =>
  write(async (db) => {
    const noted = await work(db);
    if (noted.record) noteMalaRecords([noted.record], new Set((await allPractices(db.exec)).map((p) => p.id)));
    return noted.value;
  });
