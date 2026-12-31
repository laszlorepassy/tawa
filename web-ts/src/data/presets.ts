// Port of PracticePresets.kt: the ready-made practices, the names they have in every language, and the creation of
// them. The names come from texts.json, as the Kotlin app's `Str` keys do; a preset is found by any of its names.
import texts from '../texts.json';
import { DEFAULT_TIMER_MINUTES, type PracticeType } from '../domain/model';
import { encodeItem, practiceKey, type PracticeContent, type SyncItem } from '../sync/items';
import type { FindPreset, Preset } from '../sync/merge';
import type { Db, Exec } from './db';
import { insertPracticeIn, createPractice, type NewPractice, type SlotInput } from './practices';
import type { Env } from './planner';
import {
  allPractices,
  findPractice,
  findPracticeSyncItem,
  saveSyncItems,
  type SyncItemRow,
} from './queries';
import type { PracticeRow } from './rows';

/** The languages texts.json has. */
export type Language = keyof typeof texts;
/** A key of a text that texts.json has in every language. */
export type TextKey = keyof (typeof texts)['en'];

/** The ready-made practices, in the order of the Kotlin enum. */
export const PRESET_IDS = [
  'ANY',
  'ZAZEN',
  'MOVEMENT',
  'AVALOKITESHVARA',
  'OTHER_MANTRA',
  'REFUGE',
  'BODHICITTA',
  'VAJRASATTVA',
  'MANDALA',
  'GURU_YOGA',
  'TAWA',
] as const;
export type PresetId = (typeof PRESET_IDS)[number];

/** The practice of a preset, before it has an id. `reminders` are minutes since midnight. */
export interface PresetPractice {
  nameKey: TextKey;
  type: PracticeType;
  /** As in the Kotlin palette: a signed ARGB int. */
  color: number;
  dailyGoal: number;
  reminders: number[];
  mantraGoal: number | null;
  timerMinutes: number;
  /** What earlier versions called it, in every language. */
  formerNames: string[];
  descriptionKey?: TextKey;
}

/** `0xFFxxxxxx` as the signed int that the database stores. */
const argb = (hex: number): number => hex | 0;

const COLOR = {
  SAGE: argb(0xff78916a),
  BLUE: argb(0xff6d8fa7),
  SAND: argb(0xffd19774),
  CLAY: argb(0xfff07983),
  LAVENDER: argb(0xff7c76a0),
  TEAL: argb(0xff0cb590),
  OLIVE: argb(0xffc6b07c),
  ROSE: argb(0xffea77b9),
  INDIGO: argb(0xff8d99fa),
  LIME: argb(0xff7da94d),
  TAN: argb(0xffde894d),
};

/** `HH:mm` as minutes since midnight. */
const times = (...hhmm: string[]): number[] =>
  hhmm.map((t) => {
    const [hours = 0, minutes = 0] = t.split(':').map(Number);
    return hours * 60 + minutes;
  });

const EVENING = times('20:30');

const ngondro = (nameKey: TextKey, color: number): PresetPractice => ({
  nameKey,
  type: 'COUNT',
  color,
  dailyGoal: 1,
  reminders: times('20:00'),
  mantraGoal: 111_111,
  timerMinutes: DEFAULT_TIMER_MINUTES,
  formerNames: [],
});

export const NGONDRO_MANTRAS = 111_111;

/** The practice templates of a new practice. */
export const PRESETS: Record<PresetId, PresetPractice> = {
  ANY: {
    nameKey: 'preset_any',
    type: 'TIMED',
    color: COLOR.TAN,
    dailyGoal: 1,
    reminders: times('07:00'),
    mantraGoal: null,
    timerMinutes: 30,
    formerNames: [],
    descriptionKey: 'preset_any_supporting',
  },
  ZAZEN: {
    nameKey: 'preset_zazen',
    type: 'TIMED',
    color: COLOR.INDIGO,
    dailyGoal: 2,
    reminders: times('06:45', '20:00'),
    mantraGoal: null,
    timerMinutes: 25,
    formerNames: [],
  },
  MOVEMENT: {
    nameKey: 'preset_movement',
    type: 'UNTIMED',
    color: COLOR.LIME,
    dailyGoal: 1,
    reminders: [],
    mantraGoal: null,
    timerMinutes: DEFAULT_TIMER_MINUTES,
    formerNames: [],
  },
  AVALOKITESHVARA: {
    nameKey: 'preset_avalokiteshvara',
    type: 'COUNT',
    color: COLOR.SAND,
    dailyGoal: 1,
    reminders: EVENING,
    mantraGoal: null,
    timerMinutes: DEFAULT_TIMER_MINUTES,
    formerNames: ['Avalokiteshvara mantra', 'Avalokitésvara mantra', 'Avalokitésvara-mantra'],
  },
  OTHER_MANTRA: {
    nameKey: 'preset_other_mantra',
    type: 'COUNT',
    color: COLOR.SAGE,
    dailyGoal: 1,
    reminders: EVENING,
    mantraGoal: null,
    timerMinutes: DEFAULT_TIMER_MINUTES,
    formerNames: ['Your mantra', 'A mantra, amit gyakorolsz'],
  },
  REFUGE: { ...ngondro('preset_refuge', COLOR.CLAY) },
  BODHICITTA: { ...ngondro('preset_bodhicitta', COLOR.ROSE) },
  VAJRASATTVA: { ...ngondro('preset_vajrasattva', COLOR.TEAL) },
  MANDALA: { ...ngondro('preset_mandala', COLOR.OLIVE) },
  GURU_YOGA: { ...ngondro('preset_guru_yoga', COLOR.LAVENDER) },
  TAWA: {
    nameKey: 'preset_tawa',
    type: 'TIMED',
    color: COLOR.BLUE,
    dailyGoal: 8,
    reminders: times('06:00', '07:25', '09:45', '13:20', '16:00', '18:00', '20:00', '22:00'),
    mantraGoal: null,
    timerMinutes: DEFAULT_TIMER_MINUTES,
    formerNames: ['TAWA'],
  },
};

/** The template used when nothing else is chosen. */
export const DEFAULT_PRESET: PresetId = 'MOVEMENT';

const LANGUAGES = Object.keys(texts) as Language[];

/** The name of a preset in [language]: it becomes the owner's own text once the practice is created. */
export const presetName = (id: PresetId, language: Language): string =>
  texts[language][PRESETS[id].nameKey] as string;

/** The reminder times of a preset, as the editor starts them: in order, enabled. */
export const presetSlots = (id: PresetId): SlotInput[] =>
  [...PRESETS[id].reminders].sort((a, b) => a - b).map((minuteOfDay) => ({ id: 0, minuteOfDay, enabled: true }));

/** Whether a practice is still under a preset's name in any language, and has its type; a renamed one is not. */
const namesOf = (id: PresetId): string[] => [
  ...LANGUAGES.map((language) => texts[language][PRESETS[id].nameKey] as string),
  ...PRESETS[id].formerNames,
];

export const isPresetIn = (practices: PracticeRow[], id: PresetId): boolean => {
  const names = namesOf(id);
  return practices.some((p) => names.includes(p.name) && p.practiceType === PRESETS[id].type);
};

/** The preset practice that has this name, in any language, and this type; `null` for none. */
export const findPresetId = (name: string, practiceType: string): PresetId | null =>
  PRESET_IDS.find((id) => PRESETS[id].type === practiceType && namesOf(id).includes(name)) ?? null;

/**
 * The preset with this name and practice type, as the sync's merge needs it (see `FindPreset`). Its id is the name of
 * the preset in the Kotlin app, which the other devices know too.
 */
export const findPreset: FindPreset = (name, practiceType): Preset | null => {
  const id = findPresetId(name, practiceType);
  return id === null ? null : { id, reminders: presetSlots(id).map((s) => s.minuteOfDay) };
};

/** The input of a practice made from a preset, in [language]. */
const presetInput = (id: PresetId, language: Language): NewPractice => {
  const p = PRESETS[id];
  return {
    name: presetName(id, language),
    colorArgb: p.color,
    notes: null,
    timerMinutes: p.timerMinutes,
    practiceType: p.type,
    dailyGoal: p.dailyGoal,
    mantraGoal: p.mantraGoal,
    weeklyGoal: null,
  };
};

/** Creates a practice from a preset, with its reminder times planned as if they had been added by hand. */
export const createPreset = (db: Db, env: Env, id: PresetId, language: Language): Promise<number> =>
  createPractice(db, env, presetInput(id, language), presetSlots(id));

/** The sync name of the default practice: every device adds it, and it must be known as the same one. */
const DEFAULT_PRACTICE = practiceKey('default-practice');

const knowsDefaultPractice = async (exec: Exec): Promise<boolean> =>
  (await findPracticeSyncItem(exec, DEFAULT_PRACTICE.practice)) !== null;

/** The sync item that names a practice as the default one, as the Kotlin app writes it. */
const defaultPracticeItem = (row: PracticeRow): SyncItemRow => {
  const content: PracticeContent = {
    type: 'practice',
    name: row.name,
    colorArgb: row.colorArgb,
    notes: row.notes,
    archived: row.archived,
    archivedAt: row.archivedAt,
    createdAt: row.createdAt,
    timerMinutes: row.timerMinutes,
    practiceType: row.practiceType,
    dailyGoal: row.dailyGoal,
    mantraOrder: row.mantraOrder,
    mantraGoal: row.mantraGoal,
    weeklyGoal: row.weeklyGoal,
  };
  const item: SyncItem = { key: DEFAULT_PRACTICE, at: 0, content, aliasOf: null };
  return {
    kind: DEFAULT_PRACTICE.kind,
    practice: DEFAULT_PRACTICE.practice,
    uid: DEFAULT_PRACTICE.uid,
    atEpochMs: 0,
    content: JSON.stringify((encodeItem(item) as { content?: unknown }).content),
    aliasOf: null,
    localId: row.id,
  };
};

/**
 * What earlier versions gave everyone once, and the sync still has to recognise on every device: adds the practice of
 * [DEFAULT_PRESET], unless there is one (even an archived one) or another device knew it before, even if it has been
 * deleted since.
 */
export const createDefaultPractice = (db: Db, env: Env, language: Language): Promise<void> =>
  db.transaction(async (exec) => {
    const isThere = isPresetIn(await allPractices(exec), DEFAULT_PRESET);
    if (await knowsDefaultPractice(exec)) return;
    if (isThere) return;
    const id = await insertPracticeIn(exec, env, presetInput(DEFAULT_PRESET, language), presetSlots(DEFAULT_PRESET));
    const row = await findPractice(exec, id);
    if (row) await saveSyncItems(exec, [defaultPracticeItem(row)]);
  });
