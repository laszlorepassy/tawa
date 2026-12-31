// The browser's advice that goes with the permanent-storage notice, as a text of the page's language.
import { t, type TextKey } from '../i18n.svelte';
import type { PersistHint } from '../../pwa/persist-rules';

/** Chrome and Edge need no advice: they are only asked. */
const HINT_KEY: Partial<Record<PersistHint, TextKey>> = {
  FIREFOX_PROMPT: 'web_persist_hint_firefox',
  IOS_ADD_TO_HOME_SCREEN: 'web_persist_hint_ios',
};

/** The advice sentence, or empty when the browser has none. */
export const hintText = (hint: PersistHint): string => {
  const key = HINT_KEY[hint];
  return key ? t(key) : '';
};

/** A text followed by the advice, when there is one. */
export const withHint = (text: string, hint: PersistHint): string => {
  const advice = hintText(hint);
  return advice ? `${text} ${advice}` : text;
};
