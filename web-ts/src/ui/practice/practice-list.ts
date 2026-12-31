// What the practice list shows, read from the database: the practices in the owner's order, and for each one what is
// done today. Port of PracticeListViewModel.kt and of the reading of the rows in PracticeListScreen.kt.
import type { Db } from '../../data/db';
import { allPractices, allSlots, malaDays, malaPractices, practicePlaces } from '../../data/queries';
import type { PracticeRow } from '../../data/rows';
import { mantraStats, type MantraStats } from '../../domain/stats';
import { buildTodayPracticeRow, readTodaySnapshot, type TodayPracticeRow } from '../../domain/today';
import type { LocalDate } from '../../domain/model';

export interface PracticeListData {
  /** Every practice, in the owner's order; the archived ones are among them. */
  practices: PracticeRow[];
  /** The place of each practice that the owner arranged; one never arranged has none. */
  places: Map<number, number>;
  /** Today's row of each practice, by its id. */
  rows: Map<number, TodayPracticeRow>;
  /** The mala totals of each counted practice that is not archived, by its id. */
  mantras: Map<number, MantraStats>;
  today: LocalDate;
}

/** Reads the list in one go, for the day [today]. Run it inside a live query, so that it follows the data. */
export const readPracticeList = async (db: Db, today: LocalDate): Promise<PracticeListData> => {
  const practices = await allPractices(db.exec);
  const slots = await allSlots(db.exec);
  const places = new Map((await practicePlaces(db.exec)).map((p) => [p.id, p.place]));
  const snapshot = await readTodaySnapshot(db, today);
  const rows = new Map(
    practices.map((p) => [p.id, buildTodayPracticeRow(p, slots.filter((s) => s.practiceId === p.id), snapshot)]),
  );
  const mantras = new Map(
    mantraStats(await malaPractices(db.exec), await malaDays(db.exec), today).map((s) => [s.practiceId, s]),
  );
  return { practices, places, rows, mantras, today };
};

/** By the owner's order; a practice never arranged comes after them, by name. */
export const sortPractices = (practices: PracticeRow[], places: Map<number, number>, language: string): PracticeRow[] => {
  const collator = new Intl.Collator(language);
  const place = (p: PracticeRow): number => places.get(p.id) ?? Number.MAX_SAFE_INTEGER;
  return [...practices].sort((a, b) => place(a) - place(b) || collator.compare(a.name, b.name));
};
