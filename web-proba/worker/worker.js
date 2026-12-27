// The database side of WebWorkerSQLiteDriver: its KDoc describes the messages.
// The "opfs-sahpool" storage needs no COOP and COEP headers, unlike the "opfs" one. It allows one open page at a time.
import sqlite3InitModule from '@sqlite.org/sqlite-wasm';

const databases = new Map();
const statements = new Map();
let nextId = 1;

const pool = sqlite3InitModule().then(async (sqlite3) => ({
  sqlite3,
  storage: await sqlite3.installOpfsSAHPoolVfs({ name: 'proba' }),
}));

const find = (map, id) => {
  const found = map.get(id);
  if (!found) throw new Error(`Unknown ID: ${id}`);
  return found;
};

const commands = {
  open({ storage }, { fileName }) {
    const id = nextId++;
    databases.set(id, new storage.OpfsSAHPoolDb(fileName.startsWith('/') ? fileName : `/${fileName}`));
    return { databaseId: id };
  },
  prepare({ sqlite3 }, { databaseId, sql }) {
    const statement = find(databases, databaseId).prepare(sql);
    const id = nextId++;
    statements.set(id, statement);
    return {
      statementId: id,
      parameterCount: sqlite3.capi.sqlite3_bind_parameter_count(statement),
      columnNames: statement.columnCount ? statement.getColumnNames([]) : [],
    };
  },
  step({ sqlite3 }, { statementId, bindings }) {
    const statement = find(statements, statementId);
    statement.reset();
    statement.clearBindings();
    bindings.forEach((value, i) => statement.bind(i + 1, value));
    const rows = [];
    const columnTypes = [];
    while (statement.step()) {
      if (!rows.length) {
        for (let i = 0; i < statement.columnCount; i++) {
          columnTypes.push(sqlite3.capi.sqlite3_column_type(statement, i));
        }
      }
      rows.push(statement.get([]));
    }
    // Without this the statement would keep its lock until it is closed.
    statement.reset();
    return { rows, columnTypes };
  },
  close(_, { statementId, databaseId }) {
    if (statementId != null) {
      find(statements, statementId).finalize();
      statements.delete(statementId);
    }
    if (databaseId != null) {
      find(databases, databaseId).close();
      databases.delete(databaseId);
    }
  },
};

onmessage = async ({ data: { id, data } }) => {
  try {
    const result = commands[data.cmd](await pool, data);
    if (result) postMessage({ id, data: result });
  } catch (error) {
    postMessage({ id, error: String(error?.message ?? error) });
  }
};
