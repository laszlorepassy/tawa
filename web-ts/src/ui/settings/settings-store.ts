// The choices of the settings screen, read from and written to the same keys as the released web app (BrowserPreferences
// and AppChoices.kt): language, theme, text size, come-back reminder and the sitting signals and texts.
import { RECORD_KEYS, SWITCH_KEYS, TEXT_KEYS, type Settings } from '../../data/export';
import { getBoolean, getString, setBoolean, setString } from '../../data/settings';
import { readGeneralSetup, readWordings } from '../sitting/sitting-settings';
import type { GongSound, IntervalGong, SittingSetup, SittingSignal, SittingText } from '../sitting/sitting-types';
import { setLanguage, type Language } from '../i18n.svelte';
import { applyTextSize, setTheme, textSizeOf, type ThemeChoice } from '../theme';

// ---- Keys (the names of the Kotlin apps, kept as they are)

const LANGUAGE_KEY = 'windows_language';
const THEME_KEY = 'windows_theme';
const TEXT_SIZE_KEY = 'text_size';
const COME_BACK_KEY = 'come_back_after_days';
const SIGNAL_KEY = 'sitting_signal';
const START_SOUND_KEY = 'sitting_sound_start';
const END_SOUND_KEY = 'sitting_sound_end';
const INTERVAL_KEY = 'sitting_interval_gong';
const OPENING_KEY = 'sitting_text_opening';
const DEDICATION_KEY = 'sitting_text_dedication';
const OPENING_OWN_KEY = 'sitting_text_opening_own';
const DEDICATION_OWN_KEY = 'sitting_text_dedication_own';

// ---- Language, theme, text size

export type LanguageChoice = 'SYSTEM' | 'ENGLISH' | 'HUNGARIAN';
export const LANGUAGE_CHOICES: readonly LanguageChoice[] = ['SYSTEM', 'ENGLISH', 'HUNGARIAN'];
export const THEME_CHOICES: readonly ThemeChoice[] = [null, 'light', 'dark'];

/** The stored language choice; the system's when none is stored or the name is unknown. */
export const languageChoice = (): LanguageChoice => {
  const stored = getString(LANGUAGE_KEY);
  return LANGUAGE_CHOICES.find((c) => c === stored) ?? 'SYSTEM';
};

const LANGUAGE_OF: Record<LanguageChoice, Language | null> = { SYSTEM: null, ENGLISH: 'en', HUNGARIAN: 'hu' };

export const setLanguageChoice = (choice: LanguageChoice): void => {
  setString(LANGUAGE_KEY, choice);
  setLanguage(LANGUAGE_OF[choice]);
};

/** The stored theme: `null` follows the system. Kept as the Kotlin names: SYSTEM, LIGHT, DARK. */
export const themeChoice = (): ThemeChoice => {
  const stored = getString(THEME_KEY);
  if (stored === 'LIGHT') return 'light';
  if (stored === 'DARK') return 'dark';
  return null;
};

const THEME_NAME: Record<'light' | 'dark' | 'system', string> = { light: 'LIGHT', dark: 'DARK', system: 'SYSTEM' };

export const setThemeChoice = (choice: ThemeChoice): void => {
  setString(THEME_KEY, THEME_NAME[choice ?? 'system']);
  setTheme(choice);
};

/** The text size in percent of the standard one. */
export const textSizeChoice = (): number => textSizeOf(getString(TEXT_SIZE_KEY));

export const setTextSizeChoice = (percent: number): void => {
  setString(TEXT_SIZE_KEY, String(percent));
  applyTextSize(percent);
};

/**
 * Applies the stored language, theme and text size to the page. Called at the start, and again after a restore has
 * changed them.
 */
export const applyAppearance = (): void => {
  setLanguage(LANGUAGE_OF[languageChoice()]);
  setTheme(themeChoice());
  applyTextSize(textSizeChoice());
};

// ---- Come-back reminder: after how many missed days; `null` while it is off.

export const COME_BACK_CHOICES: readonly (number | null)[] = [null, 3, 7, 14];

export const comeBackDays = (): number | null => {
  const stored = getString(COME_BACK_KEY);
  const days = stored === null ? NaN : Number(stored);
  return COME_BACK_CHOICES.includes(days) ? days : null;
};

export const setComeBackDays = (days: number | null): void => setString(COME_BACK_KEY, days === null ? null : String(days));

// ---- Sittings: the signals, the sounds, the gong between, and the texts that are shown

/** The sitting setup of the general choice, as the sittings read it. */
export const sittingChoices = (): SittingSetup => readGeneralSetup();

export const setSignal = (signal: SittingSignal): void => setString(SIGNAL_KEY, signal);
export const setSound = (moment: 'START' | 'END', sound: GongSound): void =>
  setString(moment === 'START' ? START_SOUND_KEY : END_SOUND_KEY, sound);
export const setIntervalGong = (interval: IntervalGong): void => setString(INTERVAL_KEY, interval);
export const setTextShown = (text: SittingText, shown: boolean): void =>
  setBoolean(text === 'OPENING' ? OPENING_KEY : DEDICATION_KEY, shown);

/** The owner's own wording, or `null` for the traditional one. */
export const ownWording = (text: SittingText): string | null => readWordings()[text] ?? null;

/**
 * Keeps a wording as the owner's. Empty, or the same as [traditional], means the traditional one is used again, as the
 * Kotlin app does, so that it still follows the language.
 */
export const setOwnWording = (text: SittingText, typed: string, traditional: string): void => {
  const trimmed = typed.trim();
  const kept = trimmed === '' || trimmed === traditional.trim() ? null : trimmed;
  setString(text === 'OPENING' ? OPENING_OWN_KEY : DEDICATION_OWN_KEY, kept);
};

/** The longest wording kept (MAX_TEXT_LENGTH of the Kotlin settings). */
export const MAX_WORDING_LENGTH = 4000;

/** The beginning of a long text, for the row: the first two lines with content, and an ellipsis when there is more. */
export const wordingPreview = (text: string): string => {
  const lines = text.split('\n').filter((line) => line.trim() !== '');
  return lines.slice(0, 2).join('\n') + (lines.length > 2 ? '\u2026' : '');
};

// ---- The whole of the settings, for a backup (the keys of data/export.ts)

const readOne = (key: string): boolean | string | null => {
  if ((SWITCH_KEYS as readonly string[]).includes(key)) return getBoolean(key);
  return getString(key);
};

/** Every setting a backup carries, as it is stored; `null` where it was never set. */
export const readAllSettings = (): Settings =>
  Object.fromEntries([...SWITCH_KEYS, ...TEXT_KEYS, ...RECORD_KEYS].map((key) => [key, readOne(key)]));

/** Writes [next] back to the stored settings: each key as a switch, a text, or removed where `null`. */
export const writeAllSettings = (next: Settings): void => {
  for (const key of [...SWITCH_KEYS, ...TEXT_KEYS, ...RECORD_KEYS]) {
    const value = next[key] ?? null;
    if ((SWITCH_KEYS as readonly string[]).includes(key)) setBoolean(key, typeof value === 'boolean' ? value : null);
    else setString(key, typeof value === 'string' ? value : null);
  }
};

