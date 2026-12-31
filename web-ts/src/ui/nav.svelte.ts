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

if (typeof window !== 'undefined') {
  if (!readEntry()) history.replaceState({ route: HOME, prev: null } satisfies Entry, '');
  window.addEventListener('popstate', (event) => {
    state.route = (event.state as Entry | null)?.route ?? HOME;
  });
}

export const nav = {
  get route(): Route {
    return state.route;
  },
};

/** Opens [next] as a new page; the browser's Back returns to the current one. */
export function go(next: Route): void {
  if (same(state.route, next)) return;
  history.pushState({ route: next, prev: state.route } satisfies Entry, '');
  state.route = next;
}

/** Leaves the current page for [to], the page it was opened from. Where the history says so, Back does it. */
export function back(to: Route): void {
  if (same(readEntry()?.prev ?? null, to)) {
    history.back();
    return;
  }
  history.replaceState({ route: to, prev: null } satisfies Entry, '');
  state.route = to;
}
