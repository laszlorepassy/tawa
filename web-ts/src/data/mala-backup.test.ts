// The mala log is of this device only (MalaLog.kt): a backup does not carry it, and a file that has it does not bring
// its records to the practices of this device.
import { describe, expect, it } from 'vitest';
import { readSettings, restoreSettings } from './export';

const malaLog = JSON.stringify([{ practiceId: 1, atEpochMs: 1, malas: 3, date: '2026-01-01', isFromSync: false }]);

describe('the mala log in a backup', () => {
  it('is not written to a backup', () => {
    const out = readSettings({ update_check: true, mala_log: malaLog });
    expect(out).not.toHaveProperty('mala_log');
    expect(out.update_check).toBe(true);
  });

  it('is not taken from a file that has it', () => {
    const restored = restoreSettings({}, { mala_log: malaLog, update_check: 'false' });
    expect(restored).not.toHaveProperty('mala_log');
    expect(restored.update_check).toBe(false);
  });

  it('the one on this device is kept by a restore', () => {
    expect(restoreSettings({ mala_log: malaLog }, { mala_log: '[]' }).mala_log).toBe(malaLog);
  });
});
