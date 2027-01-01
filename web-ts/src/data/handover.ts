// The newest page gets the data. The database takes one page at a time (worker.js), and a new owner cannot be expected to
// find and close "the other tab" (after installing, it is the page the install was started from). So a page that finds the
// lock taken asks for the data, and the page that holds it reloads into a resting state: its worker and its lock go with
// the old page, and nothing of the app runs in it. Plain TypeScript, so that a test can run it.

export const HANDOVER_CHANNEL = 'tawa-handover';
export const TAKE_OVER = 'take-over';
/** In the tab's sessionStorage: this tab has handed the data over, and does not ask for it back by itself. */
export const MOVED_KEY = 'tawa.moved';

type Store = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;

export interface Channel {
  postMessage(message: unknown): void;
  onmessage: ((event: MessageEvent) => unknown) | null;
}

export const wasMoved = (store: Store): boolean => store.getItem(MOVED_KEY) !== null;
export const clearMoved = (store: Store): void => store.removeItem(MOVED_KEY);

/** Answers a newer page while [holdsData] says the data is here: marks the tab and reloads it. */
export const listenForTakeOver = (channel: Channel, holdsData: () => boolean, store: Store, reload: () => void): void => {
  channel.onmessage = ({ data }) => {
    if (data !== TAKE_OVER || !holdsData()) return;
    store.setItem(MOVED_KEY, '1');
    reload();
  };
};

export const askToTakeOver = (channel: Channel): void => channel.postMessage(TAKE_OVER);
