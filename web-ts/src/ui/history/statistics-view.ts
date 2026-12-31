// What the Statistics screen shows of the days: the view, the practices chosen and the step of each view's chart. The
// rules are pure, so they are checked without the screen (see statistics-view.test.ts).
import type { ChartStep } from '../../domain/chart';
import type { PracticeOfDay } from '../../domain/stats';

export type StatisticsView = 'days' | 'weeks' | 'months' | 'calendar';

/** In the order of the chips of the Kotlin app. */
export const STATISTICS_VIEWS: readonly StatisticsView[] = ['days', 'weeks', 'months', 'calendar'];

/** The step of the chart that a view shows; the calendar shows no chart. */
export const chartStepOf = (view: StatisticsView): ChartStep | null => {
  switch (view) {
    case 'days':
      return 'DAY';
    case 'weeks':
      return 'WEEK';
    case 'months':
      return 'MONTH';
    case 'calendar':
      return null;
  }
};

/** The chosen practices that are still there: one that was chosen may have been deleted since. */
export const chosenOf = (practices: readonly PracticeOfDay[], chosenIds: readonly number[]): PracticeOfDay[] =>
  practices.filter((p) => chosenIds.includes(p.practiceId));

/** The practices shown: the chosen ones, or all of them while none is chosen. */
export const shownPractices = (practices: readonly PracticeOfDay[], chosenIds: readonly number[]): PracticeOfDay[] => {
  const chosen = chosenOf(practices, chosenIds);
  return chosen.length > 0 ? chosen : [...practices];
};

/** The chosen ids after one practice's chip is tapped: a chosen practice is left out, any other is added. */
export const toggledChoice = (practices: readonly PracticeOfDay[], chosenIds: readonly number[], practiceId: number): number[] => {
  const chosen = chosenOf(practices, chosenIds).map((p) => p.practiceId);
  return chosen.includes(practiceId) ? chosen.filter((id) => id !== practiceId) : [...chosen, practiceId];
};

/** Keeps what was added to a day in sight: while some practices are chosen, the added one is chosen too. */
export const withAdded = (chosenIds: readonly number[], practiceId: number): number[] =>
  chosenIds.length > 0 ? [...new Set([...chosenIds, practiceId])] : [...chosenIds];
