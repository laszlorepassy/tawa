// The database connection: one small interface, over the SQLite worker in the browser and node:sqlite in the tests.

export type SqlValue = string | number | null | Uint8Array;
export type SqlRow = Record<string, SqlValue>;

/** Runs one statement and gives its rows. Booleans are stored as 0 and 1; pass numbers, not booleans. */
export type Exec = (sql: string, params?: SqlValue[]) => Promise<SqlRow[]>;

export interface Db {
  exec: Exec;
  /** All or nothing. Statements from outside wait until it ends; inside use only the `exec` given. */
  transaction<T>(work: (exec: Exec) => Promise<T>): Promise<T>;
}

/** Puts statements and transactions in a row, so that none runs in the middle of a transaction. */
export const dbOf = (raw: Exec): Db => {
  let last: Promise<unknown> = Promise.resolve();
  const queued = <T>(work: () => Promise<T>): Promise<T> => {
    const next = last.then(work, work);
    last = next.catch(() => {});
    return next;
  };
  return {
    exec: (sql, params) => queued(() => raw(sql, params)),
    transaction: (work) =>
      queued(async () => {
        await raw('BEGIN IMMEDIATE');
        try {
          const result = await work(raw);
          await raw('COMMIT');
          return result;
        } catch (failure) {
          // A ROLLBACK that fails (the connection is gone, say) must not hide what made the change fail.
          try {
            await raw('ROLLBACK');
          } catch (rollbackFailure) {
            console.error(rollbackFailure);
          }
          throw failure;
        }
      }),
  };
};
