// Port of SyncLog.kt: what happened to the sync lately, so that it can be seen why it does not work. It stays on this
// device; the room of the devices never goes into it, as the log may be copied and sent.
import type { RelayFailure } from './relay';

export type SyncLogKind =
  | 'SERVER_REACHED'
  | 'NO_SERVER'
  | 'LOST'
  | 'PEER_HERE'
  | 'PEER_GONE'
  | 'IN_SYNC'
  | 'UNREADABLE'
  | 'OTHER_VERSION'
  | 'NO_ANSWER'
  | 'FAILED'
  | 'STORED'
  | 'DIRECT_OPEN'
  | 'DIRECT'
  | 'DIRECT_FAILED';

/** [count] times in a row, the last one at [time], in milliseconds since 1970. */
export interface SyncLogEntry {
  time: number;
  kind: SyncLogKind;
  detail: string;
  count: number;
}

const MAX_ENTRIES = 100;
const MAX_DETAIL = 900;
const MAX_CAUSES = 3;
const MAX_FRAMES = 8;

/** The path of a room, which tells the devices apart. */
const ROOM = /\/room\/[0-9a-f/]+/g;
/** The address of the code, which makes each line of a stack trace long and says nothing. */
const CODE_ADDRESS = /(https?|wasm|file):\/\/[^\s)]*\//g;

/** Where the log is kept: one text, as the Kotlin app keeps it in its settings. */
export interface LogStorage {
  read(): string | null;
  write(text: string | null): void;
}

export class SyncLog {
  private readonly listeners = new Set<() => void>();

  constructor(
    private readonly storage: LogStorage,
    private readonly now: () => number,
  ) {}

  /** The oldest first. Anything stored that cannot be read is no entries. */
  entries(): SyncLogEntry[] {
    try {
      const value: unknown = JSON.parse(this.storage.read() ?? '[]');
      return Array.isArray(value) ? value.filter(isEntryLike).map(withCount) : [];
    } catch {
      return [];
    }
  }

  add(kind: SyncLogKind, detail = ''): void {
    const entry: SyncLogEntry = {
      time: this.now(),
      kind,
      detail: detail.replace(ROOM, '/room/…').slice(0, MAX_DETAIL),
      count: 1,
    };
    const before = this.entries();
    const last = before[before.length - 1];
    const after =
      last && last.kind === entry.kind && last.detail === entry.detail
        ? [...before.slice(0, -1), { ...entry, count: last.count + 1 }]
        : [...before, entry];
    this.storage.write(JSON.stringify(after.slice(-MAX_ENTRIES)));
    this.notify();
  }

  addFailure(failure: RelayFailure): void {
    this.add(failure.isAtOpening ? 'NO_SERVER' : 'LOST', failure.detail);
  }

  clear(): void {
    this.storage.write(null);
    this.notify();
  }

  subscribe(listener: () => void): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  private notify(): void {
    for (const listener of this.listeners) listener();
  }
}

type StoredEntry = Partial<SyncLogEntry> & Pick<SyncLogEntry, 'kind'>;

const isEntryLike = (value: unknown): value is StoredEntry =>
  typeof value === 'object' && value !== null && typeof (value as { kind?: unknown }).kind === 'string';

/** An entry stored before `count` was kept counts once; a count that is not a whole number from 1 is read as 1. */
const withCount = (entry: StoredEntry): SyncLogEntry => {
  const count = entry.count;
  const usable = typeof count === 'number' && Number.isInteger(count) && count >= 1;
  return {
    time: typeof entry.time === 'number' ? entry.time : 0,
    kind: entry.kind,
    detail: typeof entry.detail === 'string' ? entry.detail : '',
    count: usable ? count : 1,
  };
};

/** The chain of causes of a failure, as text: the first few, each with its name and message. */
export const describeFailure = (failure: unknown): string => {
  const parts: string[] = [];
  let current: unknown = failure;
  while (current !== undefined && current !== null && parts.length < MAX_CAUSES) {
    if (current instanceof Error) {
      parts.push(`${current.name}: ${current.message}`);
      current = (current as { cause?: unknown }).cause;
    } else {
      parts.push(String(current));
      current = undefined;
    }
  }
  return parts.join(' ← ');
};

/** [describeFailure] with the place it was thrown at: a failure that shows only on someone's device is found this way. */
export const describeWithPlace = (failure: unknown): string => {
  const frames = (failure instanceof Error && failure.stack ? failure.stack : '')
    .split('\n')
    .slice(1)
    .map((line) => line.trim().replace(/^at /, '').replace(CODE_ADDRESS, ''))
    .filter((line) => line.length > 0)
    .slice(0, MAX_FRAMES);
  return [describeFailure(failure), ...frames].join('\n');
};
