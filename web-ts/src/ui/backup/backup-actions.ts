// The export and the import of the backup file, and the copy kept before each import (DataPortabilityViewModel.kt).
// An import is refused, and nothing is written, unless the file is valid and the present data has been kept first.
import { BackupError, backupFileName, buildBackup, parseAndValidate, serialize, toData, type ImportFailure } from '../../data/backup';
import { exportMarkdown, markdownFileName, restoreSettings, type ExportRange } from '../../data/export';
import { write } from '../../data/app-db.svelte';
import { allOccurrences } from '../../data/queries';
import { OCCURRENCE, replanAll } from '../../data/planner';
import { loadData, replaceData } from '../../data/store';
import { env } from '../env';
import { applyAppearance, readAllSettings, writeAllSettings } from '../settings/settings-store';
import { downloadText } from './download';
import { keepCopy, latestCopy, readCopy } from './safety-copies';
import { recordManualBackup } from './weekly-download.svelte';
import { markdownTexts } from './markdown-texts';

/** Why an import was refused: a file that could not be read, or one of the reasons of the backup format, or no copy. */
export type Failure = ImportFailure | { kind: 'unreadable' } | { kind: 'noSafetyCopy' };

export type ImportResult = { ok: true; replaced: string } | { ok: false; failure: Failure };

/** Saves the whole data as a backup file. `false` if the browser refused the download. */
export const exportBackup = (): Promise<boolean> =>
  write(async (db) => {
    const now = Date.now();
    const text = serialize(buildBackup(await loadData(db), readAllSettings(), now));
    const saved = downloadText(backupFileName(now), text, 'application/json');
    if (saved) recordManualBackup(now);
    return saved;
  });

/** Saves the range of days as a Markdown file. */
export const exportMarkdownFile = (range: ExportRange): Promise<boolean> =>
  write(async (db) =>
    downloadText(markdownFileName(range), exportMarkdown(await loadData(db), range, markdownTexts()), 'text/markdown'),
  );

/**
 * Replaces all the data with the backup in [text]. The present data is kept as a copy first, unless there is none to
 * keep, and the copy is written before anything is replaced. A failure leaves the data as it was.
 */
export const importText = async (text: string, keepPresent = true): Promise<ImportResult> => {
  let backup: ReturnType<typeof parseAndValidate>;
  try {
    backup = parseAndValidate(text);
  } catch (failure) {
    return { ok: false, failure: failure instanceof BackupError ? failure.failure : { kind: 'malformed' } };
  }
  try {
    return await write(async (db): Promise<ImportResult> => {
      const present = await loadData(db);
      const now = Date.now();
      const presentText = serialize(buildBackup(present, readAllSettings(), now));
      if (keepPresent && present.practices.length > 0 && !keepCopy(backupFileName(now), presentText)) {
        return { ok: false, failure: { kind: 'noSafetyCopy' } };
      }
      const armed = (await allOccurrences(db.exec)).filter((o) => o.state === OCCURRENCE.ARMED).map((o) => o.id);
      await replaceData(db, toData(backup));
      writeAllSettings(restoreSettings(readAllSettings(), backup.settings));
      for (const id of armed) await env.alarms.cancel(id);
      try {
        await replanAll(db, env);
      } catch (failure) {
        console.error(failure);
      }
      applyAppearance();
      return { ok: true, replaced: presentText };
    });
  } catch (failure) {
    console.error(failure);
    return { ok: false, failure: { kind: 'malformed' } };
  }
};

/** Puts back the data from before the last import, as the copy kept then. */
export const restoreLatestCopy = async (): Promise<ImportResult | null> => {
  const copy = latestCopy();
  const text = copy === null ? null : readCopy(copy.name);
  if (text === null) return null;
  return importText(text);
};


