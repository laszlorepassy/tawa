import { describe, expect, it } from 'vitest';
import { dailyFileName, filesToRemove } from './folder-rules';

describe('the daily backup into a folder', () => {
  it('names a file by the local date', () => {
    expect(dailyFileName(new Date(2026, 0, 5, 23, 59))).toBe('tawa-daily-2026-01-05.json');
  });

  it('removes only the oldest daily files over the limit', () => {
    const names = ['tawa-daily-2026-01-03.json', 'notes.txt', 'tawa-daily-2026-01-01.json', 'tawa-daily-2026-01-02.json'];
    expect(filesToRemove(names, 2)).toEqual(['tawa-daily-2026-01-01.json']);
    expect(filesToRemove(names, 3)).toEqual([]);
  });
});
