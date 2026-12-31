// The mala records: when malas were last recorded, so that one can see that nothing was counted twice. Port of MalaLog.kt.
// They are kept under `mala_log` in the settings, as JSON in the form the Kotlin app stores them, and a backup carries
// them with the other settings (see export.ts).
import type { MalaRecord } from './entries';
import { getString, setString } from './settings';

export const MALA_LOG_KEY = 'mala_log';
/** The last records kept of each practice. */
export const MALA_RECORDS_KEPT = 20;

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

const toRecord = (value: Record<string, unknown>): MalaRecord | null => {
  const { practiceId, atEpochMs, malas, date, isFromSync } = value;
  if (typeof practiceId !== 'number' || typeof atEpochMs !== 'number' || typeof malas !== 'number') return null;
  if (typeof date !== 'string' && date !== null && date !== undefined) return null;
  return { practiceId, atEpochMs, malas, date: typeof date === 'string' ? date : null, isFromSync: isFromSync === true };
};

/** The records stored, oldest first. Anything that is not a record is left out; nothing stored is an empty list. */
export const readMalaLog = (): MalaRecord[] => {
  try {
    const value: unknown = JSON.parse(getString(MALA_LOG_KEY) ?? '[]');
    if (!Array.isArray(value)) return [];
    return value.filter(isRecord).map(toRecord).filter((r): r is MalaRecord => r !== null);
  } catch {
    return [];
  }
};

/**
 * The records after [added] them: those of the practices that still exist, and the last ones of each practice. The
 * order is that of the Kotlin app: by practice, then by time.
 */
export const keptRecords = (stored: MalaRecord[], added: MalaRecord[], practiceIds: ReadonlySet<number>): MalaRecord[] => {
  const byPractice = new Map<number, MalaRecord[]>();
  for (const record of [...stored, ...added]) {
    if (!practiceIds.has(record.practiceId)) continue;
    const own = byPractice.get(record.practiceId) ?? [];
    own.push(record);
    byPractice.set(record.practiceId, own);
  }
  return [...byPractice.values()].flatMap((own) => own.slice(-MALA_RECORDS_KEPT));
};

/** Adds [added] to the stored records. Storage that is full keeps the old ones: only the time of these is lost. */
export const noteMalaRecords = (added: MalaRecord[], practiceIds: ReadonlySet<number>): void => {
  if (added.length === 0) return;
  setString(MALA_LOG_KEY, JSON.stringify(keptRecords(readMalaLog(), added, practiceIds)));
};

/** The records of one practice, oldest first. */
export const recordsOf = (practiceId: number): MalaRecord[] => readMalaLog().filter((r) => r.practiceId === practiceId);
