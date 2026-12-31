// An entry stored before its count was kept must not give NaN when it repeats.
import { describe, expect, it } from 'vitest';
import { SyncLog, type LogStorage } from './sync-log';

const storageOf = (text: string | null): LogStorage & { text: string | null } => {
  const store = {
    text,
    read: () => store.text,
    write: (value: string | null) => {
      store.text = value;
    },
  };
  return store;
};

describe('SyncLog', () => {
  it('an entry stored without a count, repeated, counts two and not NaN', () => {
    const storage = storageOf(JSON.stringify([{ time: 1, kind: 'LOST', detail: 'reset' }]));
    const log = new SyncLog(storage, () => 5);
    log.add('LOST', 'reset');
    const [entry] = log.entries();
    expect(entry?.count).toBe(2);
    expect(Number.isNaN(entry?.count)).toBe(false);
  });

  it('a count that is not a whole number from 1 is read as 1', () => {
    const storage = storageOf(JSON.stringify([{ time: 1, kind: 'LOST', detail: 'a', count: 'many' }, { time: 2, kind: 'PEER_HERE', detail: '', count: 0 }]));
    const log = new SyncLog(storage, () => 5);
    expect(log.entries().map((e) => e.count)).toEqual([1, 1]);
    log.add('PEER_HERE', '');
    expect(log.entries()[1]?.count).toBe(2);
  });

  it('what is stored that is not an entry is left out, and unreadable text is no entries', () => {
    expect(new SyncLog(storageOf('[1, null, {"kind":"STORED","time":3}]'), () => 5).entries()).toEqual([
      { time: 3, kind: 'STORED', detail: '', count: 1 },
    ]);
    expect(new SyncLog(storageOf('{broken'), () => 5).entries()).toEqual([]);
  });
});
