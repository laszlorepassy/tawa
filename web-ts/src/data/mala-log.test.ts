import { describe, expect, it } from 'vitest';
import type { MalaRecord } from './entries';
import { MALA_RECORDS_KEPT, keptRecords } from './mala-log';
import { shownMalaRecords } from '../domain/mala-records';

const record = (practiceId: number, atEpochMs: number, malas = 1, date: string | null = null): MalaRecord => ({
  practiceId,
  atEpochMs,
  date,
  malas,
  isFromSync: false,
});

describe('keptRecords', () => {
  it('keeps the last records of each practice, and drops those of practices that are gone', () => {
    const stored = Array.from({ length: MALA_RECORDS_KEPT + 2 }, (_, i) => record(1, i));
    const kept = keptRecords(stored, [record(2, 5), record(9, 6)], new Set([1, 2]));
    expect(kept.filter((r) => r.practiceId === 1)).toHaveLength(MALA_RECORDS_KEPT);
    expect(kept.filter((r) => r.practiceId === 1).at(0)?.atEpochMs).toBe(2);
    expect(kept.map((r) => r.practiceId)).toEqual([...Array(MALA_RECORDS_KEPT).fill(1), 2]);
  });
});

describe('shownMalaRecords', () => {
  const clock = (ms: number) => ({ date: ms < 1000 ? '2026-12-30' : '2026-12-31', minuteOfDay: ms % 1440 });

  it('shows those recorded today, newest first', () => {
    const shown = shownMalaRecords([record(1, 1), record(1, 2000, 2), record(1, 3000, -1, '2026-12-20')], '2026-12-31', clock);
    expect(shown.map((s) => s.malas)).toEqual([-1, 2]);
    expect(shown[0]?.day).toBe('2026-12-20');
    expect(shown[0]?.recordedOn).toBeNull();
  });

  it('shows the last few with the day they were recorded on, when none is from today', () => {
    const records = [1, 2, 3, 4].map((i) => record(1, i));
    const shown = shownMalaRecords(records, '2026-12-31', clock);
    expect(shown).toHaveLength(3);
    expect(shown[0]?.recordedOn).toBe('2026-12-30');
  });
});
