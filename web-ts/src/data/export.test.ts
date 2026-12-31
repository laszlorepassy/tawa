import { describe, expect, it } from 'vitest';
import type { MarkdownTexts } from '../domain/markdown';
import { type Settings, SWITCH_KEYS, TEXT_KEYS, exportMarkdown, markdownFileName, readSettings, restoreSettings, weeklyBackupDue, weeklyDownloadStep } from './export';
import type { Data } from './rows';

// Ported from WeeklyBackupDueTest.kt.
const DAY = 24 * 60 * 60 * 1000;
const NOW = 100 * DAY;

describe('weeklyBackupDue', () => {
  it('nothing is due without data', () => {
    expect(weeklyBackupDue(NOW, null, false)).toBe(false);
    expect(weeklyBackupDue(NOW, NOW - 30 * DAY, false)).toBe(false);
  });

  it('with data and no backup yet it is due', () => {
    expect(weeklyBackupDue(NOW, null, true)).toBe(true);
  });

  it('a backup of less than a week is not due', () => {
    expect(weeklyBackupDue(NOW, NOW - 6 * DAY, true)).toBe(false);
    expect(weeklyBackupDue(NOW, NOW, true)).toBe(false);
  });

  it('exactly a week is not yet more than a week', () => {
    expect(weeklyBackupDue(NOW, NOW - 7 * DAY, true)).toBe(false);
  });

  it('more than a week is due', () => {
    expect(weeklyBackupDue(NOW, NOW - 7 * DAY - 1, true)).toBe(true);
    expect(weeklyBackupDue(NOW, NOW - 20 * DAY, true)).toBe(true);
  });

  it('a backup in the future, after the clock was set back, is due', () => {
    expect(weeklyBackupDue(NOW, NOW + DAY, true)).toBe(true);
  });
});

describe('weeklyDownloadStep', () => {
  it('a new user is not downloaded at once but counts the week from now', () => {
    expect(weeklyDownloadStep(NOW, null, true)).toBe('START_COUNT');
  });

  it('without data nothing is counted or downloaded', () => {
    expect(weeklyDownloadStep(NOW, null, false)).toBe('WAIT');
  });

  it('a week after the start the backup is downloaded, and not before', () => {
    expect(weeklyDownloadStep(NOW, NOW - 6 * DAY, true)).toBe('WAIT');
    expect(weeklyDownloadStep(NOW, NOW - 7 * DAY, true)).toBe('WAIT');
    expect(weeklyDownloadStep(NOW, NOW - 7 * DAY - 1, true)).toBe('DOWNLOAD');
  });
});

// ---- Settings

const current = (over: Settings = {}): Settings => {
  const all: Settings = {};
  for (const key of [...SWITCH_KEYS, ...TEXT_KEYS]) all[key] = null;
  return { ...all, ...over };
};

describe('readSettings', () => {
  it('writes every carried key in the Kotlin order, null where never set', () => {
    const out = readSettings(current({ windows_theme: 'DARK', update_check: false }));
    expect(Object.keys(out)).toEqual([...SWITCH_KEYS, ...TEXT_KEYS]);
    expect(out.windows_theme).toBe('DARK');
    expect(out.update_check).toBe(false);
    expect(out.text_size).toBeNull();
  });

  it('does not carry the device keys (pause, do-not-disturb)', () => {
    const out = readSettings(current({ windows_reminders_paused: true, sitting_do_not_disturb: true } as Settings));
    expect(Object.keys(out)).not.toContain('windows_reminders_paused');
    expect(Object.keys(out)).not.toContain('sitting_do_not_disturb');
  });
});

describe('restoreSettings', () => {
  it('null in the file sets a key back to its default; a key the file lacks stays', () => {
    const restored = restoreSettings(current({ windows_theme: 'DARK', text_size: '120' }), { windows_theme: null });
    expect(restored.windows_theme).toBeNull();
    expect(restored.text_size).toBe('120');
  });

  it('a file without settings changes nothing', () => {
    const before = current({ windows_theme: 'DARK' });
    expect(restoreSettings(before, null)).toEqual(before);
  });

  it('values of a form not read here keep the current value', () => {
    const before = current({ sitting_sound_start: 'CHIME', update_check: true });
    const restored = restoreSettings(before, {
      sitting_interval_gong: 5,
      sitting_text_opening_own: [1],
      sitting_sound_start: 7,
      update_check: 1.5,
      update_automatic: { a: 1 },
      sitting_sets: 'unknown key',
    });
    expect(restored).toEqual(before);
  });

  it('a switch takes true or false, also as text, as the Kotlin apps read it', () => {
    const restored = restoreSettings(current(), { update_check: 'false', update_automatic: true });
    expect(restored.update_check).toBe(false);
    expect(restored.update_automatic).toBe(true);
  });

  it('a text takes only a string', () => {
    expect(restoreSettings(current(), { windows_theme: 'LIGHT' }).windows_theme).toBe('LIGHT');
    expect(restoreSettings(current(), { windows_theme: true }).windows_theme).toBeNull();
  });
});

// ---- Markdown

const texts: MarkdownTexts = {
  nothingRecorded: 'NOTHING',
  dayColumn: 'Day',
  totalLabel: 'Total',
  sittingsHeading: 'Sittings',
  malasHeading: 'Malas',
  untimedHeading: 'Untimed',
  title: (from, to) => `${from}..${to}`,
  day: (date) => date,
  sittings: (n) => `${n}`,
  minutes: (n) => `${n} min`,
  malas: (n) => `${n}`,
  times: (n) => `${n}x`,
  practisedOn: (days, of) => `${days}/${of}`,
};

const data: Data = {
  practices: [
    { id: 1, name: 'InRange', colorArgb: 1, notes: null, archived: false, archivedAt: null, createdAt: '2026-01-01T00:00:00Z', timerMinutes: 5, practiceType: 'TIMED', dailyGoal: 1, malaOffset: 0, mantraOrder: null, looseMantras: 0, mantraGoal: null, weeklyGoal: null },
    { id: 2, name: 'OutOfRange', colorArgb: 2, notes: null, archived: true, archivedAt: '2026-01-05', createdAt: '2026-01-01T00:00:00Z', timerMinutes: 5, practiceType: 'TIMED', dailyGoal: 1, malaOffset: 0, mantraOrder: null, looseMantras: 0, mantraGoal: null, weeklyGoal: null },
  ],
  slots: [],
  entries: [
    { practiceId: 1, date: '2026-01-10', slotId: 1, status: 'COMPLETED', value: null, answeredAt: '2026-01-10T06:00:00Z', source: 'IN_APP', minutes: 20, minuteOfDay: 480, note: null },
    { practiceId: 2, date: '2026-02-03', slotId: 1, status: 'COMPLETED', value: null, answeredAt: '2026-02-03T06:00:00Z', source: 'IN_APP', minutes: 20, minuteOfDay: 480, note: null },
  ],
};

describe('exportMarkdown', () => {
  it('the file name carries both days', () => {
    expect(markdownFileName({ from: '2026-01-01', to: '2026-01-31' })).toBe('tawa-2026-01-01_2026-01-31.md');
  });

  it('includes archived practices done in the range, and nothing outside it', () => {
    const md = exportMarkdown(data, { from: '2026-01-01', to: '2026-01-31' }, texts);
    expect(md).toContain('InRange');
    expect(md).not.toContain('OutOfRange');
  });

  it('says nothing was recorded when the range is empty', () => {
    expect(exportMarkdown(data, { from: '2025-01-01', to: '2025-01-31' }, texts)).toContain('NOTHING');
  });
});
