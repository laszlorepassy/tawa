// What the page of one practice reads of the database, in one go. Run it inside `live`, so that the page follows the data.
import type { Db } from './db';
import { recordsOf } from './mala-log';
import type { MalaRecord } from './entries';
import { doneRows, findPractice, malaDays, malaPractices, slotsOfPractice } from './queries';
import type { PracticeRow, SlotRow } from './rows';
import type { LocalDate } from '../domain/model';
import { practiceDays, type PracticeDay, type MantraStats, mantraStats } from '../domain/stats';
import { buildTodayPracticeRow, readTodaySnapshot, type TodayPracticeRow } from '../domain/today';

export interface PracticePageData {
  practice: PracticeRow;
  /** Every reminder time of the practice, enabled or not. */
  slots: SlotRow[];
  /** Today's row of the practice. */
  row: TodayPracticeRow;
  /** Every day with something done, newest first. */
  days: PracticeDay[];
  /** The malas of a counted practice; `null` for the others. */
  mantra: MantraStats | null;
  /** When malas of this practice were recorded, oldest first. */
  records: MalaRecord[];
  today: LocalDate;
}

/** The page of an active practice; `null` when it does not exist or is archived. */
export const readPracticePage = async (db: Db, practiceId: number, today: LocalDate): Promise<PracticePageData | null> => {
  const practice = await findPractice(db.exec, practiceId);
  if (practice === null || practice.archived) return null;
  const slots = await slotsOfPractice(db.exec, practiceId);
  const snapshot = await readTodaySnapshot(db, today);
  const row = buildTodayPracticeRow(practice, slots, snapshot);
  const days = practiceDays((await doneRows(db.exec)).filter((r) => r.practiceId === practiceId));
  const mantra =
    practice.practiceType === 'COUNT'
      ? (mantraStats(await malaPractices(db.exec), await malaDays(db.exec), today).find((s) => s.practiceId === practiceId) ?? null)
      : null;
  return { practice, slots, row, days, mantra, records: recordsOf(practiceId), today };
};
