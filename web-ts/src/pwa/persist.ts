// Permanent storage: the browser's answers, and the request, which is made only from a click. A port of the browser side
// of PersistentStorage.kt; the rules are in persist-rules.ts.
import { persistBrowserOf, type PersistState } from './persist-rules';
import { isInstalled } from './install.svelte';

/** The localStorage key of the offer: set once the user has chosen *Later*, *OK*, or was refused. Same as the released app. */
export const PERSIST_DISMISSED_KEY = 'tawa.persist-offer-dismissed';

/** What the page knows about its storage. The request itself is never made here. */
export const readPersistState = async (refused: boolean): Promise<PersistState> => {
  const storage = navigator.storage;
  const supported = !!storage && typeof storage.persist === 'function';
  const persisted = !!storage && typeof storage.persisted === 'function' ? await storage.persisted() : false;
  return {
    supported,
    persisted,
    dismissed: localStorage.getItem(PERSIST_DISMISSED_KEY) !== null,
    refused,
    browser: persistBrowserOf(navigator.userAgent),
    installed: isInstalled(),
  };
};

/**
 * Asks the browser to keep the data. It must be called straight from a click, so the browser sees the user's gesture; Firefox
 * then asks the user, and the other browsers decide on their own.
 */
export const requestPersist = (): Promise<boolean> =>
  navigator.storage && typeof navigator.storage.persist === 'function' ? navigator.storage.persist() : Promise.resolve(false);

/** Stores the choice not to be asked at the start again. */
export const dismissPersistOffer = (): void => {
  localStorage.setItem(PERSIST_DISMISSED_KEY, '1');
};
