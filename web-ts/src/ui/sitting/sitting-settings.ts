// What the sittings read of the settings the released web app keeps (SittingSettingsStore.kt, SittingSetup.kt), and the
// stored formats of a running sitting. The settings screen that changes the sounds and the prayers is a later task;
// this module only reads them. The one write is the length last chosen on the free timer.
import { getBoolean, getString, setString } from '../../data/settings';
import { DEFAULT_TIMER_MINUTES, MAX_TIMER_MINUTES, MIN_TIMER_MINUTES } from '../../domain/model';
import { DEFAULT_SETUP, INTERVALS, SOUNDS, overSetup, type SetupChoices, type Sitting, type SittingSetup, type SittingText } from './sitting-types';

/** The setup key of the free timer (FREE_SETUP_KEY). */
export const FREE_SETUP_KEY = 'free';

export const PRACTICE_SETUPS_KEY = 'sitting_practice_setups';

const isOneOf = <T extends string>(values: readonly T[], value: unknown): value is T =>
  typeof value === 'string' && (values as readonly string[]).includes(value);

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

/** The general setup, as the settings keep it. A value this version does not know is the default. */
export const readGeneralSetup = (): SittingSetup => {
  const start = getString('sitting_sound_start');
  const end = getString('sitting_sound_end');
  const interval = getString('sitting_interval_gong');
  return {
    isHeardOnPc: getBoolean('windows_sitting_gong') ?? DEFAULT_SETUP.isHeardOnPc,
    startSound: isOneOf(SOUNDS, start) ? start : DEFAULT_SETUP.startSound,
    endSound: isOneOf(SOUNDS, end) ? end : DEFAULT_SETUP.endSound,
    intervalGong: isOneOf(INTERVALS, interval) ? interval : DEFAULT_SETUP.intervalGong,
    intervalSound: isOneOf(SOUNDS, start) ? start : DEFAULT_SETUP.intervalSound,
    opening: getBoolean('sitting_text_opening') ?? DEFAULT_SETUP.opening,
    dedication: getBoolean('sitting_text_dedication') ?? DEFAULT_SETUP.dedication,
  };
};

/** The owner's own wording of the texts; the traditional one is used where there is none. */
export const readWordings = (): Partial<Record<SittingText, string>> => {
  const opening = getString('sitting_text_opening_own');
  const dedication = getString('sitting_text_dedication_own');
  return {
    ...(opening !== null ? { OPENING: opening } : {}),
    ...(dedication !== null ? { DEDICATION: dedication } : {}),
  };
};

/** Parses one stored SetupChoices; fields of an unknown kind are left out, as the Kotlin app does (coerceInputValues). */
export const parseChoices = (value: unknown): SetupChoices => {
  if (!isRecord(value)) return {};
  const bool = (v: unknown) => (typeof v === 'boolean' ? v : undefined);
  const int = (v: unknown) => (typeof v === 'number' && Number.isInteger(v) ? v : undefined);
  const choices: SetupChoices = {};
  const minutes = int(value.minutes);
  const practiceMinutes = int(value.practiceMinutes);
  if (minutes !== undefined) choices.minutes = minutes;
  if (practiceMinutes !== undefined) choices.practiceMinutes = practiceMinutes;
  if (bool(value.isHeardOnPc) !== undefined) choices.isHeardOnPc = bool(value.isHeardOnPc);
  const startOrEnd = [...SOUNDS, 'NONE'] as const;
  if (isOneOf(startOrEnd, value.startSound)) choices.startSound = value.startSound;
  if (isOneOf(startOrEnd, value.endSound)) choices.endSound = value.endSound;
  if (isOneOf(SOUNDS, value.intervalSound)) choices.intervalSound = value.intervalSound;
  if (isOneOf(INTERVALS, value.intervalGong)) choices.intervalGong = value.intervalGong;
  if (bool(value.opening) !== undefined) choices.opening = bool(value.opening);
  if (bool(value.dedication) !== undefined) choices.dedication = bool(value.dedication);
  return choices;
};

/** The setups kept for single practices and the free timer, by their keys. Unreadable text is none. */
export const parseOwnSetups = (text: string | null): Record<string, SetupChoices> => {
  if (text === null) return {};
  try {
    const value: unknown = JSON.parse(text);
    if (!isRecord(value)) return {};
    return Object.fromEntries(Object.entries(value).map(([key, choices]) => [key, parseChoices(choices)]));
  } catch {
    return {};
  }
};

export const readOwnSetups = (): Record<string, SetupChoices> => parseOwnSetups(getString(PRACTICE_SETUPS_KEY));

/** The setup of a practice (by its setup key) or of the free timer (`null` is the general one). */
export const setupFor = (key: string | null, general: SittingSetup, own: Record<string, SetupChoices>): SittingSetup =>
  overSetup(general, key === null ? undefined : own[key]);

/** The length of the next free sitting, the last one chosen; the default when none was. */
export const freeMinutesOf = (own: Record<string, SetupChoices>): number => {
  const minutes = own[FREE_SETUP_KEY]?.minutes;
  return minutes !== undefined && minutes !== null && minutes > 0 ? minutes : DEFAULT_TIMER_MINUTES;
};

/**
 * Keeps what was chosen for one practice (by its setup key) or for the free timer. The other setups in the stored text
 * stay as they are, including what this version does not know.
 */
export const rememberChoices = (key: string, choices: SetupChoices): void => {
  let raw: Record<string, unknown> = {};
  try {
    const value: unknown = JSON.parse(getString(PRACTICE_SETUPS_KEY) ?? '{}');
    if (isRecord(value)) raw = value;
  } catch {
    raw = {};
  }
  const own = isRecord(raw[key]) ? raw[key] : {};
  raw[key] = { ...own, ...choices };
  setString(PRACTICE_SETUPS_KEY, JSON.stringify(raw));
};

/** Keeps the length chosen on the free timer, as the Kotlin app does. */
export const rememberFreeMinutes = (minutes: number): void =>
  rememberChoices(FREE_SETUP_KEY, { minutes: Math.min(Math.max(Math.round(minutes), MIN_TIMER_MINUTES), MAX_TIMER_MINUTES) });

/** The loudness of every bowl and gong, in percent; 100 is the loudness the recordings have. */
export const VOLUME_KEY = 'sitting_volume';
export const DEFAULT_VOLUME = 100;

/** A loudness in percent, whole and between 0 and 100; a value that is not a number is the default. */
export const clampVolume = (percent: number): number =>
  Number.isFinite(percent) ? Math.min(Math.max(Math.round(percent), 0), 100) : DEFAULT_VOLUME;

/** The loudness last chosen, as the backup keeps it (a text of the percent); the default when none was or it is unreadable. */
export const readVolume = (): number => {
  const text = getString(VOLUME_KEY);
  return text === null || text.trim() === '' ? DEFAULT_VOLUME : clampVolume(Number(text));
};

/** Keeps the loudness chosen, clamped to 0 to 100. */
export const rememberVolume = (percent: number): void => setString(VOLUME_KEY, String(clampVolume(percent)));

/** Parses a stored running or interrupted sitting; `null` when it cannot be read as one. */
export const parseSitting = (json: string): Sitting | null => {
  let value: unknown;
  try {
    value = JSON.parse(json);
  } catch {
    return null;
  }
  return parseSittingValue(value);
};

/** A sitting already read from its JSON, as [parseSitting] reads it; `null` when the value is not one. */
export const parseSittingValue = (value: unknown): Sitting | null => {
  if (!isRecord(value)) return null;
  const endAt = value.endAt;
  const minutes = value.minutes;
  const date = value.date;
  if (typeof endAt !== 'number' || typeof minutes !== 'number' || typeof date !== 'string') return null;
  const slot = isRecord(value.slot) && typeof value.slot.practiceId === 'number'
    ? { practiceId: value.slot.practiceId, slotId: typeof value.slot.slotId === 'number' ? value.slot.slotId : null }
    : null;
  const num = (v: unknown, fallback: number) => (typeof v === 'number' ? v : fallback);
  const pausedAt = typeof value.pausedAt === 'number' ? value.pausedAt : null;
  return {
    endAt,
    startAt: num(value.startAt, endAt - minutes * 60_000),
    boot: num(value.boot, 0),
    minutes,
    date,
    startMinute: num(value.startMinute, 0),
    name: typeof value.name === 'string' ? value.name : null,
    slot,
    interrupted: value.interrupted === true,
    ...(typeof value.fullMinutes === 'number' ? { fullMinutes: value.fullMinutes } : {}),
    marks: Array.isArray(value.marks) ? value.marks.filter((m): m is number => typeof m === 'number') : [],
    practiceId: typeof value.practiceId === 'number' ? value.practiceId : null,
    setup: parseStoredSetup(value.setup),
    isFree: value.isFree === true,
    pausedAt,
    pausedLeft: pausedAt !== null && typeof value.pausedLeft === 'number' ? value.pausedLeft : null,
  };
};

/** The setup of a stored sitting; a missing or unknown part is the default one. */
const parseStoredSetup = (value: unknown): SittingSetup => overSetup(DEFAULT_SETUP, parseChoices(value));
