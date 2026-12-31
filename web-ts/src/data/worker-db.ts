// The page's side of worker.js (the messages of androidx's WebWorkerSQLiteDriver, as the Kotlin web app used them).
import { type Db, type Exec, type SqlValue, dbOf } from './db';

/** The same file as the Kotlin app's: the data has to be found. */
export const DATABASE_NAME = 'tawa.db';

export const openWorkerDb = async (worker: Worker): Promise<Db> => {
  let nextId = 0;
  const waiting = new Map<number, { resolve: (data: any) => void; reject: (failure: Error) => void }>();
  worker.onmessage = ({ data }) => {
    const call = waiting.get(data.id);
    if (!call) return;
    waiting.delete(data.id);
    if (data.error !== undefined) call.reject(new Error(data.error));
    else call.resolve(data.data);
  };
  const send = (data: Record<string, unknown>): Promise<any> =>
    new Promise((resolve, reject) => {
      const id = nextId++;
      waiting.set(id, { resolve, reject });
      worker.postMessage({ id, data });
    });

  const { databaseId } = await send({ cmd: 'open', fileName: DATABASE_NAME });
  const exec: Exec = async (sql, params: SqlValue[] = []) => {
    const { statementId, columnNames } = await send({ cmd: 'prepare', databaseId, sql });
    try {
      const { rows } = await send({ cmd: 'step', statementId, bindings: params });
      return (rows as SqlValue[][]).map((row) =>
        Object.fromEntries((columnNames as string[]).map((name, i) => [name, row[i] ?? null])));
    } finally {
      // The worker answers nothing to a close.
      worker.postMessage({ id: nextId++, data: { cmd: 'close', statementId } });
    }
  };
  return dbOf(exec);
};

export const startDatabaseWorker = (): Worker =>
  new Worker(new URL('./worker.js', import.meta.url), { type: 'module' });
