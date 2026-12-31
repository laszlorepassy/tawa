// The practice editor's form as plain data: what it holds, how a template or a stored practice fills it, and what it
// saves. Port of PracticeEditorUiState.kt and of the form parts of PracticeEditorViewModel.kt.
import {
  DEFAULT_TIMER_MINUTES,
  MAX_DAILY_GOAL,
  MAX_WEEKLY_GOAL,
  MIN_DAILY_GOAL,
  MIN_WEEKLY_GOAL,
  suggestedDailyGoal,
  type PracticeType,
} from '../../domain/model';
import { NGONDRO_MANTRAS, presetName, presetSlots, PRESETS, type PresetId } from '../../data/presets';
import type { NewPractice, SlotInput } from '../../data/practices';
import type { Language } from '../i18n.svelte';
import { PRACTICE_DEFAULT } from '../theme';

export const MAX_EARLIER_MALAS = 999_999;
const DEFAULT_WEEKLY_GOAL = 3;
const DEFAULT_MINUTE_OF_DAY = 480;
const MINUTES_PER_HOUR = 60;
const MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR;

/** A reminder time in the form. `key` only tells the rows apart on the screen; `id` 0 is a new one. */
export interface SlotDraft {
  key: number;
  id: number;
  minuteOfDay: number;
}

export interface EditorForm {
  practiceId: number | null;
  name: string;
  notes: string;
  colorArgb: number;
  practiceType: PracticeType;
  timerMinutes: number;
  /** `null` until a goal is set by hand: a new practice's goal then follows its reminder times. */
  chosenGoal: number | null;
  /** On how many days of a week; `null` is a daily goal. */
  weeklyGoal: number | null;
  /** Malas from before the app; of a counted practice only. */
  earlierMalas: number;
  /** The goal of all the mantras; `null` for none. */
  mantraGoal: number | null;
  slots: SlotDraft[];
}

let lastKey = 0;
export const draftSlot = (id: number, minuteOfDay: number): SlotDraft => ({ key: ++lastKey, id, minuteOfDay });

export const blankForm = (): EditorForm => ({
  practiceId: null,
  name: '',
  notes: '',
  colorArgb: PRACTICE_DEFAULT,
  practiceType: 'TIMED',
  timerMinutes: DEFAULT_TIMER_MINUTES,
  chosenGoal: null,
  weeklyGoal: null,
  earlierMalas: 0,
  mantraGoal: null,
  slots: [],
});

/** The daily goal the form shows and saves: the owner's, or else one that follows the reminder times. */
export const dailyGoalOf = (form: EditorForm): number => form.chosenGoal ?? suggestedDailyGoal(form.slots.length);

/** What the owner can change. Two forms with the same signature are the same form. */
export const signatureOf = (form: EditorForm): string =>
  JSON.stringify([
    form.name,
    form.notes,
    form.colorArgb,
    form.practiceType,
    form.timerMinutes,
    form.chosenGoal,
    form.weeklyGoal,
    form.earlierMalas,
    form.mantraGoal,
    form.slots.map((s) => [s.id, s.minuteOfDay]),
  ]);

/** One practice cannot have two reminders at the same time. */
export const hasRepeatedTime = (slots: SlotDraft[]): boolean =>
  new Set(slots.map((s) => s.minuteOfDay)).size < slots.length;

/** The first whole hour from 8:00 that no reminder has, and otherwise the first minute that is free. */
export const firstFreeTime = (taken: Set<number>): number => {
  const hours = Array.from({ length: 24 }, (_, i) => (DEFAULT_MINUTE_OF_DAY + i * MINUTES_PER_HOUR) % MINUTES_PER_DAY);
  const minutes = Array.from({ length: MINUTES_PER_DAY }, (_, i) => i);
  return [...hours, ...minutes].find((minute) => !taken.has(minute)) ?? DEFAULT_MINUTE_OF_DAY;
};

/** The stored practice as the form opens it. The reminder times are only those that ring. */
export const formOfPractice = (
  practice: {
    id: number;
    name: string;
    colorArgb: number;
    notes: string | null;
    timerMinutes: number;
    practiceType: PracticeType;
    dailyGoal: number;
    weeklyGoal: number | null;
    mantraGoal: number | null;
  },
  slots: { id: number; minuteOfDay: number }[],
  earlierMalas: number,
): EditorForm => ({
  practiceId: practice.id,
  name: practice.name,
  notes: practice.notes ?? '',
  colorArgb: practice.colorArgb,
  practiceType: practice.practiceType,
  timerMinutes: practice.timerMinutes,
  chosenGoal: practice.weeklyGoal === null ? practice.dailyGoal : null,
  weeklyGoal: practice.weeklyGoal,
  earlierMalas,
  mantraGoal: practice.mantraGoal,
  slots: slots.map((s) => draftSlot(s.id, s.minuteOfDay)),
});

/**
 * Fills the form from a template, under its name in [language]. What the template does not say stays: a mantra goal
 * set by hand stays, unless the template is the one of the ngöndro, whose goal is its own.
 */
export const applyTemplate = (form: EditorForm, id: PresetId, language: Language): EditorForm => {
  const preset = PRESETS[id];
  return {
    ...form,
    name: presetName(id, language),
    colorArgb: preset.color,
    practiceType: preset.type,
    timerMinutes: preset.timerMinutes,
    chosenGoal: preset.dailyGoal === suggestedDailyGoal(preset.reminders.length) ? null : preset.dailyGoal,
    weeklyGoal: null,
    mantraGoal: preset.mantraGoal ?? (form.mantraGoal === NGONDRO_MANTRAS ? null : form.mantraGoal),
    slots: presetSlots(id).map((s) => draftSlot(0, s.minuteOfDay)),
  };
};

/** The reminder times as the database takes them. Every time in the form rings. */
export const slotInputsOf = (form: EditorForm): SlotInput[] =>
  form.slots.map((s) => ({ id: s.id, minuteOfDay: s.minuteOfDay, enabled: true }));

/** What a new practice is made of. The name is trimmed; a daily goal that is set makes the weekly one none. */
export const newPracticeOf = (form: EditorForm): NewPractice => ({
  name: form.name.trim(),
  colorArgb: form.colorArgb,
  notes: form.notes.trim() || null,
  timerMinutes: form.timerMinutes,
  practiceType: form.practiceType,
  dailyGoal: form.weeklyGoal === null ? dailyGoalOf(form) : MIN_DAILY_GOAL,
  mantraGoal: form.mantraGoal,
  weeklyGoal: form.weeklyGoal,
});

/** The earlier malas go with the save only if they were changed here: another device may have changed them since. */
export const earlierMalasToSave = (form: EditorForm, pristine: EditorForm): number | null =>
  form.practiceType === 'COUNT' && form.earlierMalas !== pristine.earlierMalas ? form.earlierMalas : null;

/** A whole number from a field, within the bounds; an empty or unreadable field is the lowest. */
export const clampInt = (value: number, lowest: number, highest: number): number =>
  Number.isFinite(value) ? Math.min(Math.max(Math.trunc(value), lowest), highest) : lowest;

export const DAILY_GOAL_RANGE = { lowest: MIN_DAILY_GOAL, highest: MAX_DAILY_GOAL } as const;
export const WEEKLY_GOAL_RANGE = { lowest: MIN_WEEKLY_GOAL, highest: MAX_WEEKLY_GOAL } as const;

/** The weekly goal the form takes when the owner switches to "per week". */
export const weeklyGoalStart = (form: EditorForm): number => form.weeklyGoal ?? DEFAULT_WEEKLY_GOAL;

/** "HH:mm" as the time field takes it, and back. */
export const timeValueOf = (minuteOfDay: number): string =>
  `${String(Math.floor(minuteOfDay / MINUTES_PER_HOUR)).padStart(2, '0')}:${String(minuteOfDay % MINUTES_PER_HOUR).padStart(2, '0')}`;

export const minuteOfTimeValue = (value: string): number | null => {
  const match = /^(\d{1,2}):(\d{2})$/.exec(value);
  if (!match) return null;
  const minute = Number(match[1]) * MINUTES_PER_HOUR + Number(match[2]);
  return minute < MINUTES_PER_DAY ? minute : null;
};
