// The texts of src/texts.json in the chosen language. `t` and `plural` are reactive: the screen follows the language.
import texts from '../texts.json';

export type Language = 'en' | 'hu';
export type TextKey = keyof typeof texts.en;

const systemLanguage = (): Language =>
  typeof navigator !== 'undefined' && navigator.language.startsWith('hu') ? 'hu' : 'en';

const state = $state({ language: systemLanguage() });

/** `null` follows the browser. */
export const setLanguage = (language: Language | null): void => {
  state.language = language ?? systemLanguage();
  if (typeof document !== 'undefined') document.documentElement.lang = state.language;
};
export const language = (): Language => state.language;

/** `%s`, `%d`, `%1$s`, `%2$d` and `%%`, as Android writes them. */
export const format = (text: string, args: (string | number)[]): string => {
  let next = 0;
  return text.replace(/%(?:(\d+)\$)?([sd%])/g, (_, n, kind) =>
    kind === '%' ? '%' : String(args[n ? Number(n) - 1 : next++]));
};

export const t = (key: TextKey, ...args: (string | number)[]): string =>
  format(texts[state.language][key] as string, args);

export const plural = (key: TextKey, count: number, ...args: (string | number)[]): string => {
  const forms = texts[state.language][key] as Record<string, string>;
  return format(forms[new Intl.PluralRules(state.language).select(count)] ?? forms.other!, args);
};
