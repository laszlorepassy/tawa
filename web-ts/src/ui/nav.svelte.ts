// The current page, kept in the history API so that the browser's Back and a reload both work.
// Each history entry holds its route and the route it was opened from (`prev`).
import { HOME, type Route } from './routes';

type Entry = { route: Route; prev: Route | null };

const readEntry = (): Entry | null => (typeof history !== 'undefined' ? (history.state as Entry | null) : null);
const same = (a: Route | null, b: Route): boolean => JSON.stringify(a) === JSON.stringify(b);

// Raw: a $state proxy cannot be cloned into the history.
const state = new (class {
  route = $state.raw<Route>(readEntry()?.route ?? HOME);
})();

// A page with unsaved input holds the browser's Back: the guard says whether the page may be left, and asks if not.
// The last one set counts: a sitting's guard lies over that of the page under it, which is in force again after.
let leaveGuards: (() => boolean)[] = [];

/** Guards the current page; call the returned function to stop. */
export function guardLeaving(mayLeave: () => boolean): () => void {
  leaveGuards.push(mayLeave);
  return () => {
    leaveGuards = leaveGuards.filter((guard) => guard !== mayLeave);
  };
}

// A view inside a page (the mantra counter, the notes): it has its own history entry, so that Back closes only it.
let closeSubView: (() => void) | null = null;

/** Call when the current page opens a view of its own; [close] hides it. Leave the view with the returned function. */
export function openSubView(close: () => void): () => void {
  history.pushState({ route: state.route, prev: state.route } satisfies Entry, '');
  closeSubView = close;
  toTop();
  return () => history.back();
}

if (typeof window !== 'undefined') {
  if (!readEntry()) history.replaceState({ route: HOME, prev: null } satisfies Entry, '');
  window.addEventListener('popstate', (event) => {
    const entry = event.state as Entry | null;
    if (closeSubView) {
      const close = closeSubView;
      closeSubView = null;
      close();
      return;
    }
    if (leaveGuards.at(-1)?.() === false) {
      // Stay: the page goes back on top of the history, above the one the browser has just opened.
      history.pushState({ route: state.route, prev: entry?.route ?? HOME } satisfies Entry, '');
      return;
    }
    state.route = entry?.route ?? HOME;
  });
}

export const nav = {
  get route(): Route {
    return state.route;
  },
};

export const hasSubView = (): boolean => closeSubView !== null;

/** A new page or view opens at its top; the browser keeps the place of the one left, for Back. */
const toTop = (): void => {
  if (typeof window !== 'undefined') window.scrollTo?.(0, 0);
};

/** Opens [next] as a new page; the browser's Back returns to the current one. */
export function go(next: Route): void {
  closeSubView = null;
  if (same(state.route, next)) return;
  history.pushState({ route: next, prev: state.route } satisfies Entry, '');
  state.route = next;
  toTop();
}

/** Leaves the current page for [to], the page it was opened from. Where the history says so, Back does it. */
export function back(to: Route): void {
  // The page itself leaves: it has already asked what it had to.
  leaveGuards = [];
  if (same(readEntry()?.prev ?? null, to)) {
    history.back();
    return;
  }
  // The entry of an open view is replaced here, so the view has no entry of its own to close with Back.
  closeSubView = null;
  history.replaceState({ route: to, prev: null } satisfies Entry, '');
  state.route = to;
}

/** The page the app opens at, when it is started by a shortcut: the entry of the start is that page, with nothing before it. */
export function startAt(route: Route): void {
  closeSubView = null;
  history.replaceState({ route, prev: null } satisfies Entry, '');
  state.route = route;
}

/** The page this one was opened from, if the history knows it. */
export function previousRoute(): Route | null {
  return readEntry()?.prev ?? null;
}
