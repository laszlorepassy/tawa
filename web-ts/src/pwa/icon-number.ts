// The app puts no number on its icon: it did not say what it counted. A number left there by an earlier version stays
// until it is taken away, so it is taken away at each start.

/** The part of the navigator used; absent where the browser has no Badging API. */
export interface BadgeNavigator {
  clearAppBadge?: () => Promise<void>;
}

/** Takes the number off the icon. Where there is no badge it does nothing; a refusal by the browser is ignored. */
export const clearIconNumber = (
  nav: BadgeNavigator | undefined = typeof navigator !== 'undefined' ? navigator : undefined,
): void => {
  nav?.clearAppBadge?.().catch(() => {});
};
