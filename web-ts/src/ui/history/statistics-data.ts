// What the Statistics screen reads of the database, in one go. Run it inside `live`, so that the screen follows the data.
import type { Db } from '../../data/db';
import { allPractices, doneRows, malaDays, malaPractices } from '../../data/queries';
import type { PracticeRow } from '../../data/rows';
import type { LocalDate } from '../../domain/model';
import { mantraStats, practiceDays, type MantraStats, type PracticeDay } from '../../domain/stats';

export interface StatisticsData {
  /** Every day with something done, newest first. */
  days: PracticeDay[];
  /** The practices that are not archived: those a forgotten day can be added to. */
  active: PracticeRow[];
  /** The counted practices that are not archived, with their malas. */
  mantras: MantraStats[];
  today: LocalDate;
}

export const readStatistics = async (db: Db, today: LocalDate): Promise<StatisticsData> => {
  const days = practiceDays(await doneRows(db.exec));
  const active = (await allPractices(db.exec)).filter((p) => !p.archived);
  const mantras = mantraStats(await malaPractices(db.exec), await malaDays(db.exec), today);
  return { days, active, mantras, today };
};
