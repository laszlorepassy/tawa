import type { Entry, LocalDate } from '../domain/model';
import { type MarkdownTexts, type RangePractice, rangeMarkdown } from '../domain/markdown';
import { type Data, type EntryRow, NO_SLOT } from './rows';

// ---- Settings: the owner's choices carried by a backup, under the names the Kotlin apps store them with.

/** A setting as the app holds it; `null` when it was never set, so that its default is in effect. */
export type SettingValue = boolean | string | null;
export type Settings = Record<string, SettingValue>;

/** Switches first, then texts: the order in which a backup writes them, as `SettingsBackup.kt` does. */
export const SWITCH_KEYS: readonly string[] = [
  'sitting_text_opening',
  'sitting_text_dedication',
  'update_check',
  'update_automatic',
];

export const TEXT_KEYS: readonly string[] = [
  'sitting_sound_start',
  'sitting_sound_end',
  'sitting_text_opening_own',
  'sitting_text_dedication_own',
  'sitting_interval_gong',
  'sitting_practice_setups',
  'windows_language',
  'windows_theme',
  'text_size',
  'come_back_after_days',
];

/**
 * Written only when set, and read back when the file has them as text: the mala records (MalaLog.kt), which the Kotlin
 * apps keep apart from their settings. A backup keeps them, so the malas recorded are still known after a restore.
 */
export const RECORD_KEYS: readonly string[] = ['mala_log'];

/** What a backup writes of [settings]: every key, `null` where it was never set. Keys outside the lists are left out. */
export const readSettings = (settings: Settings): Record<string, SettingValue> => {
  const out: Record<string, SettingValue> = Object.fromEntries(
    [...SWITCH_KEYS, ...TEXT_KEYS].map((key) => [key, settings[key] ?? null] as const),
  );
  for (const key of RECORD_KEYS) {
    const value = settings[key] ?? null;
    if (value !== null) out[key] = value;
  }
  return out;
};

/**
 * The settings after restoring [saved]. A key the file lacks, or has in a form not read here, keeps its value; `null`
 * in the file sets it back to its default. A switch takes `true`/`false`, also as text, as the Kotlin apps do.
 */
export const restoreSettings = (current: Settings, saved: Record<string, unknown> | null): Settings => {
  if (saved === null) return current;
  const next: Settings = { ...current };
  for (const key of SWITCH_KEYS) {
    const value = saved[key];
    if (value === null) next[key] = null;
    else {
      const flag = switchOf(value);
      if (flag !== undefined) next[key] = flag;
    }
  }
  for (const key of TEXT_KEYS) {
    const value = saved[key];
    if (value === null) next[key] = null;
    else if (typeof value === 'string') next[key] = value;
  }
  // The records are kept when the file has none: only the text they are written as is taken.
  for (const key of RECORD_KEYS) {
    const value = saved[key];
    if (typeof value === 'string') next[key] = value;
  }
  return next;
};

const switchOf = (value: unknown): boolean | undefined => {
  if (value === true || value === 'true') return true;
  if (value === false || value === 'false') return false;
  return undefined;
};

// ---- Weekly backup: when the file of the last week is due.

const WEEK_MILLIS = 7 * 24 * 60 * 60 * 1000;

/**
 * Whether the weekly backup is due: there is something to back up, and the last backup was saved more than a week ago
 * (`lastSavedMs` is `null` when none was saved yet). A last backup in the future, as after the clock was set back,
 * counts as due.
 */
export const weeklyBackupDue = (nowMs: number, lastSavedMs: number | null, hasData: boolean): boolean => {
  if (!hasData) return false;
  if (lastSavedMs === null) return true;
  if (nowMs < lastSavedMs) return true;
  return nowMs - lastSavedMs > WEEK_MILLIS;
};

/** What a check of the weekly download does: nothing, start counting the week, or download the backup. */
export type WeeklyDownload = 'WAIT' | 'START_COUNT' | 'DOWNLOAD';

/**
 * What a check of the weekly download does. A new user is not downloaded at once: with data and no backup made or
 * tried before (`lastMs` is `null`), the week is counted from this check.
 */
export const weeklyDownloadStep = (nowMs: number, lastMs: number | null, hasData: boolean): WeeklyDownload => {
  if (!hasData) return 'WAIT';
  if (lastMs === null) return 'START_COUNT';
  return weeklyBackupDue(nowMs, lastMs, true) ? 'DOWNLOAD' : 'WAIT';
};

// ---- Markdown export of a range of days.

/** The days to export, both included. */
export interface ExportRange {
  from: LocalDate;
  to: LocalDate;
}

export const markdownFileName = (range: ExportRange): string => `tawa-${range.from}_${range.to}.md`;

const toEntry = (row: EntryRow): Entry => ({
  practiceId: row.practiceId,
  date: row.date,
  slotId: row.slotId === NO_SLOT ? null : row.slotId,
  status: row.status,
  value: row.value,
  answeredAt: Date.parse(row.answeredAt),
  minutes: row.minutes,
});

/** Everything done in the range, archived practices included, as the Markdown of [rangeMarkdown]. */
export const exportMarkdown = (data: Data, range: ExportRange, texts: MarkdownTexts): string => {
  const practices: RangePractice[] = data.practices.map((p) => ({
    name: p.name,
    type: p.practiceType,
    entries: data.entries
      .filter((e) => e.practiceId === p.id && e.date >= range.from && e.date <= range.to)
      .map(toEntry),
  }));
  return rangeMarkdown(range.from, range.to, practices, texts);
};
