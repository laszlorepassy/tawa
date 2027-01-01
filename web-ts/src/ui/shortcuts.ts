// The app's shortcuts (long press on the icon): each is an address of the app with a `shortcut` parameter, named in the
// manifest (public/manifest.webmanifest). The page opens the route it names at start, skipping the start screen, and the
// parameter is taken off the address so that a reload does not open it again. Pure except `takeShortcut`, which reads and
// rewrites the address of the page.
import { HOME, TODAY, type Route } from './routes';

/** The query parameter of a shortcut's address: `./?shortcut=reminders`. */
export const SHORTCUT_PARAM = 'shortcut';

/** The route of each shortcut, by its name. */
export const SHORTCUT_ROUTES: ReadonlyMap<string, Route> = new Map<string, Route>([
  ['practices', HOME],
  ['reminders', TODAY],
  ['new-practice', { name: 'editor', practiceId: null, from: HOME, addsReminder: false }],
]);

/** The route a shortcut name opens; `null` for a name that is not one of the shortcuts. */
export const shortcutRoute = (name: string | null): Route | null => (name === null ? null : (SHORTCUT_ROUTES.get(name) ?? null));

/** What an address says about a shortcut: the route it opens (`null` if the name is unknown), and the address without it. */
export interface ShortcutAddress {
  route: Route | null;
  href: string;
}

/** Reads the shortcut of an address; `null` when the address has no shortcut parameter. */
export const readShortcutAddress = (href: string): ShortcutAddress | null => {
  const url = new URL(href);
  if (!url.searchParams.has(SHORTCUT_PARAM)) return null;
  const route = shortcutRoute(url.searchParams.get(SHORTCUT_PARAM));
  url.searchParams.delete(SHORTCUT_PARAM);
  return { route, href: url.href };
};

/**
 * Takes the shortcut off the address of the page, as it is at the start: the route it names, or `null` when there is no
 * shortcut (or an unknown one). The address is rewritten in the history, its state kept, so a reload starts normally.
 */
export const takeShortcut = (): Route | null => {
  if (typeof window === 'undefined') return null;
  const address = readShortcutAddress(window.location.href);
  if (!address) return null;
  history.replaceState(history.state, '', address.href);
  return address.route;
};
