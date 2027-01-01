// The number on the app's icon: the reminders of today that are still open, as the Reminders screen counts them. A time
// is open while nothing is answered for it, and its practice is not settled (a practice whose goal is met, or whose week
// is met, is in the "done" part of that screen and is left out). Pure: reminders.svelte.ts reads the day and calls
// `applyBadge`; the browser keeps the number only where it has the Badging API.
import { isSettled, type TodayPracticeRow } from '../domain/today';

/** What the icon shows: a number, or nothing. */
export type BadgeChange = { kind: 'set'; count: number } | { kind: 'clear' };

/** The open reminders of the day, as the Reminders screen has its rows (`readToday` of ui/today/today-data.ts). */
export const openReminderCount = (rows: readonly TodayPracticeRow[]): number =>
  rows.reduce(
    (sum, row) => sum + (isSettled(row) ? 0 : row.slots.filter((s) => s.status === 'UNKNOWN').length),
    0,
  );

/** The badge for a count: nothing at zero, and nothing while the reminders are paused (none rings then). */
export const badgeFor = (count: number, paused: boolean): BadgeChange =>
  paused || count <= 0 ? { kind: 'clear' } : { kind: 'set', count };

/** The part of the navigator the badge uses; absent where the browser has no Badging API. */
export interface BadgeNavigator {
  setAppBadge?: (count: number) => Promise<void>;
  clearAppBadge?: () => Promise<void>;
}

/**
 * Shows the change on the icon. Where the browser has no badge it does nothing; a refusal by the browser is ignored, as
 * the icon is only a reminder of what is open.
 */
export const applyBadge = (
  change: BadgeChange,
  nav: BadgeNavigator | undefined = typeof navigator !== 'undefined' ? navigator : undefined,
): void => {
  if (!nav) return;
  const request = change.kind === 'set' ? nav.setAppBadge?.(change.count) : nav.clearAppBadge?.();
  request?.catch(() => {});
};
