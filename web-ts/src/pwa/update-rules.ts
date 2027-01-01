// When a waiting version may take over without being asked for: the page reloads then, so nobody may be looking at it,
// and nothing that lives only on the page may be lost by it.
import type { Route } from '../ui/routes';

export interface PageState {
  hidden: boolean;
  /** The data is open here. A second tab, which has none, must not reload the first one. */
  ready: boolean;
  route: Route;
  /** A view of the page's own is open: the mantra counter, the notes. */
  subView: boolean;
  /** A sitting runs, or its end is on the screen. */
  sitting: boolean;
  dialog: boolean;
}

/** Pages that hold typed input, a chosen file, a camera or a code being shown to another device. */
const holds = (route: Route): boolean =>
  route.name === 'editor' ||
  route.name === 'joinSync' ||
  (route.name === 'main' && (route.screen === 'backup' || route.screen === 'sync'));

export const mayUpdateQuietly = (page: PageState): boolean =>
  page.hidden && page.ready && !page.subView && !page.sitting && !page.dialog && !holds(page.route);

/** A waiting version takes over by itself only when this is the one open tab of the app: a second tab activating it would
 * reload the first one, in the middle of whatever it is doing. [openTabs] counts the tabs of the app, this one included. */
export const isOnlyOpenTab = (openTabs: number): boolean => openTabs <= 1;

/** What a page does when its worker has been taken over. A takeover it asked for is done at once. One it did not ask for
 * (another tab took over) waits until the page may be reloaded quietly. */
export const onControllerChange = (asked: boolean, mayReload: boolean): 'reload' | 'wait' =>
  asked || mayReload ? 'reload' : 'wait';
