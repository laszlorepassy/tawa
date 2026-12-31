// Permanent storage: which notice to show, and the browser's advice with it. A port of PersistentStorageAdvice.kt; pure,
// so that it is tested without a browser. persist.ts reads the browser's answers.

/** The browser families whose handling of permanent storage differs. Every iPhone and iPad browser is Safari inside. */
export type PersistBrowser = 'FIREFOX' | 'CHROMIUM' | 'IOS' | 'OTHER';

/** The sentence that goes with the notice; `NONE` adds nothing. */
export type PersistHint = 'FIREFOX_PROMPT' | 'CHROMIUM_AUTOMATIC' | 'IOS_ADD_TO_HOME_SCREEN' | 'NONE';

export interface PersistState {
  /** `navigator.storage.persist` exists. */
  supported: boolean;
  /** The browser keeps the data permanently already. */
  persisted: boolean;
  /** The user chose *Later* or *OK* before (stored, so it is not asked again at the start). */
  dismissed: boolean;
  /** The request made on this visit was answered no. */
  refused: boolean;
  browser: PersistBrowser;
  installed: boolean;
}

export type PersistNotice =
  /** Nothing to say: kept, or already answered. */
  | { kind: 'HIDDEN' }
  /** Offers the request, with a button that makes it. */
  | { kind: 'ASK'; hint: PersistHint }
  /** Answered no on this visit: says so, and what to do instead. */
  | { kind: 'REFUSED'; hint: PersistHint }
  /** The browser has no way to ask: only the advice to keep backups. */
  | { kind: 'UNSUPPORTED' };

/** A kept storage is never nagged about; a refusal of this visit stays until its OK. */
export const persistNoticeFor = (state: PersistState): PersistNotice => {
  if (state.persisted) return { kind: 'HIDDEN' };
  if (!state.supported) return state.dismissed ? { kind: 'HIDDEN' } : { kind: 'UNSUPPORTED' };
  if (state.refused) return { kind: 'REFUSED', hint: persistHintFor(state.browser, state.installed) };
  if (state.dismissed) return { kind: 'HIDDEN' };
  return { kind: 'ASK', hint: persistHintFor(state.browser, state.installed) };
};

/** Firefox asks by itself; Chromium decides by use and installation; on an iPhone the page must be on the Home Screen. */
export const persistHintFor = (browser: PersistBrowser, installed: boolean): PersistHint => {
  switch (browser) {
    case 'FIREFOX':
      return 'FIREFOX_PROMPT';
    case 'CHROMIUM':
      return 'CHROMIUM_AUTOMATIC';
    case 'IOS':
      return installed ? 'NONE' : 'IOS_ADD_TO_HOME_SCREEN';
    case 'OTHER':
      return 'NONE';
  }
};

/** The browser family from the user agent. iOS first: every iOS browser says `iPhone` and names its own engine too. */
export const persistBrowserOf = (userAgent: string): PersistBrowser => {
  if (/iPhone|iPad|iPod/.test(userAgent)) return 'IOS';
  if (userAgent.includes('Firefox/')) return 'FIREFOX';
  if (/Chrome\/|Chromium\/|Edg\//.test(userAgent)) return 'CHROMIUM';
  return 'OTHER';
};
