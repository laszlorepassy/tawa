// Port of SyncMerge.kt and the pure helpers it calls (DefaultPracticeItem.kt, FormerCounts.kt, MalaCounts.kt,
// OpenPracticeItem.kt, PrayerItems.kt, ExtraScan.kt), only what the merge needs. The state is a Map by keyId(key), as
// in items.ts. Functions that change a state change the Map they get, as the Kotlin ones change their MutableMap.
// Map insertion order is that of LinkedHashMap: setting a key that is there keeps its place, deleting and setting it
// again moves it to the end.

import {
  type EntryContent,
  type PracticeContent,
  type SlotContent,
  type SyncItem,
  type SyncKey,
  type SyncState,
  NO_SLOT_UID,
  SYNC_KINDS,
  answerKey,
  answeredSlotOf,
  changedItem,
  dayKey,
  dayOf,
  encodeItem,
  formerAnswerKey,
  keyId,
  practiceKey,
  removedItem,
} from './items';

/** A ready-made practice: its id, and its reminder times as minutes since midnight (as `PresetPractice.toSlots`). */
export interface Preset {
  id: string;
  reminders: number[];
}

/**
 * The preset with this name and practice type, in any language, or `null`. As `PresetNames.find`: the caller brings
 * the names of the presets in every language.
 */
export type FindPreset = (name: string, practiceType: string) => Preset | null;

/** Once deleted, these stay deleted; an answer can be given again. */
const FINAL_KINDS: readonly string[] = ['PRACTICE', 'SLOT', 'EXTRA'];

/** Two practices that are one, found on two devices under two names. */
interface Twins {
  kept: SyncItem;
  dropped: SyncItem;
}

// ---- Small helpers

const cmp = <T extends number | string>(a: T, b: T): number => (a < b ? -1 : a > b ? 1 : 0);
const flag = (value: boolean): number => (value ? 1 : 0);

/** The first of the least; the first one stays when two are equal, as `minWith` and `minBy`. */
const firstMin = <T>(items: T[], compare: (a: T, b: T) => number): T =>
  items.reduce((best, x) => (compare(best, x) > 0 ? x : best));

const push = <K, V>(groups: Map<K, V[]>, key: K, value: V): void => {
  const group = groups.get(key);
  if (group) group.push(value);
  else groups.set(key, [value]);
};

const addMalas = (malas: Map<string, number>, practice: string, date: string, amount: number): void => {
  const id = JSON.stringify([practice, date]);
  malas.set(id, (malas.get(id) ?? 0) + amount);
};

const practiceOf = (item: SyncItem): PracticeContent | null => {
  const c = item.content;
  return c && c.type === 'practice' ? c : null;
};
const slotOf = (item: SyncItem): SlotContent | null => {
  const c = item.content;
  return c && c.type === 'slot' ? c : null;
};
const entryOf = (item: SyncItem): EntryContent | null => {
  const c = item.content;
  return c && c.type === 'entry' ? c : null;
};
/** `SyncItem.amount`: what an amount says, and 0 for anything else. */
export const amountOf = (item: SyncItem): number => {
  const c = item.content;
  return c && c.type === 'amount' ? c.amount : 0;
};

export const get = (state: SyncState, key: SyncKey): SyncItem | undefined => state.get(keyId(key));
export const put = (state: SyncState, item: SyncItem): void => {
  state.set(keyId(item.key), item);
};
export const drop = (state: SyncState, key: SyncKey): void => {
  state.delete(keyId(key));
};
export const isLive = (state: SyncState, key: SyncKey): boolean => {
  const item = get(state, key);
  return item !== undefined && item.content != null;
};
export const ofKind = (state: SyncState, kind: string, practice?: string): SyncItem[] =>
  [...state.values()].filter(
    (it) => it.key.kind === kind && (practice === undefined || it.key.practice === practice),
  );

/**
 * Which of two versions of one thing is kept, in the order of Kotlin's `PREFERENCE`: a deleted final thing is the
 * greatest; then the later change; then, at the same time, a deleted thing beats a kept one, except an answer (for an
 * answer the kept one wins); then a non-zero amount beats zero, and the larger amount wins; the last tie-break is the
 * JSON text of the item, so every device chooses the same.
 */
const preference = (a: SyncItem, b: SyncItem): number =>
  cmp(flag(a.content == null && FINAL_KINDS.includes(a.key.kind)), flag(b.content == null && FINAL_KINDS.includes(b.key.kind))) ||
  cmp(a.at, b.at) ||
  cmp(flag((a.content == null) !== (a.key.kind === 'ANSWER')), flag((b.content == null) !== (b.key.kind === 'ANSWER'))) ||
  cmp(flag(amountOf(a) !== 0), flag(amountOf(b) !== 0)) ||
  cmp(amountOf(a), amountOf(b)) ||
  cmp(JSON.stringify(encodeItem(a)), JSON.stringify(encodeItem(b)));

/** `offer`: keeps the item if it is later than the one there, else the one there. */
export const offer = (state: SyncState, item: SyncItem): void => {
  const known = get(state, item.key);
  put(state, known === undefined ? item : preference(known, item) >= 0 ? known : item);
};

// ---- Names that changed

/** The name [key] goes by now that some practices and reminder times are part of others. */
export const current = (state: SyncState, key: SyncKey): SyncKey => {
  const practice = follow(state, key.practice, (p) => practiceKey(p));
  const slot = (uid: string): string => follow(state, uid, (u) => ({ kind: 'SLOT', practice, uid: u }));
  switch (key.kind) {
    case 'SLOT':
      return { ...key, practice, uid: slot(key.uid) };
    case 'ANSWER':
      return answerKey(practice, dayOf(key), slot(answeredSlotOf(key)));
    default:
      return { ...key, practice };
  }
};

/** At most as many steps as there are items, should the names ever form a circle. */
const follow = (state: SyncState, uid: string, keyOf: (u: string) => SyncKey): string => {
  let last = uid;
  for (let i = 0; i < state.size; i++) {
    const next = get(state, keyOf(last))?.aliasOf;
    if (next == null) break;
    last = next;
  }
  return last;
};

/** The keys of [other], as they are named in [state]. */
const movedKeys = (state: SyncState, other: SyncState): Set<string> =>
  new Set([...other.values()].map((it) => keyId(current(state, it.key))));

// ---- The merge

/**
 * Makes one state of what two devices know. The result does not depend on which device computes it, and merging again
 * changes nothing. [findPreset] tells which ready-made practice a practice is, if any.
 */
export const merge = (mine: SyncState, theirs: SyncState, findPreset: FindPreset): SyncState => {
  const items: SyncState = new Map();
  for (const it of [...mine.values(), ...theirs.values()]) offer(items, it);
  const pairs = twins(mine, theirs, findPreset);
  for (const t of pairs) unite(items, t);
  followPractices(items);
  for (const t of pairs) {
    chooseSlots(items, t, slotsOf(t.kept, mine, theirs), slotsOf(t.dropped, mine, theirs), findPreset);
  }
  dropCopies(items, movedKeys(items, mine), movedKeys(items, theirs));
  settleSlots(items);
  const independent = new Set(pairs.filter((t) => !areCopies(t)).map((t) => t.kept.key.practice));
  dropMalasOfCopies(items, independent, mine, theirs);
  return items;
};

/** The practices only one device has, paired with their likes on the other. */
const twins = (mine: SyncState, theirs: SyncState, findPreset: FindPreset): Twins[] => {
  const strangers = (of: SyncState, to: SyncState): SyncItem[] =>
    ofKind(of, 'PRACTICE').filter((it) => it.content != null && !to.has(keyId(it.key)));
  const pairs: Twins[] = [];
  for (const one of strangers(mine, theirs)) {
    for (const other of strangers(theirs, mine)) {
      if (areAlike(one, other, findPreset)) pairs.push(ordered(one, other));
    }
  }
  const twinOrder = (a: Twins, b: Twins): number =>
    cmp(flag(!areCopies(a)), flag(!areCopies(b))) ||
    cmp(flag(!haveSameName(a)), flag(!haveSameName(b))) ||
    cmp(a.kept.key.practice, b.kept.key.practice) ||
    cmp(a.dropped.key.practice, b.dropped.key.practice);
  const used = new Set<string>();
  return pairs.sort(twinOrder).filter(({ kept, dropped }) => {
    const k = keyId(kept.key);
    const d = keyId(dropped.key);
    if (used.has(k) || used.has(d)) return false;
    used.add(k);
    used.add(d);
    return true;
  });
};

const areCopies = (t: Twins): boolean => practiceOf(t.kept)?.createdAt === practiceOf(t.dropped)?.createdAt;
const haveSameName = (t: Twins): boolean => practiceOf(t.kept)?.name === practiceOf(t.dropped)?.name;

/** The one that was made first is kept; then the one changed last; then by name. */
const ordered = (one: SyncItem, other: SyncItem): Twins => {
  const cmpNullable = (a: string | undefined, b: string | undefined): number =>
    a === b ? 0 : a === undefined ? -1 : b === undefined ? 1 : cmp(a, b);
  const byCreation = (x: SyncItem, y: SyncItem): number =>
    cmpNullable(practiceOf(x)?.createdAt, practiceOf(y)?.createdAt) ||
    cmp(-x.at, -y.at) ||
    cmp(x.key.practice, y.key.practice);
  const [kept, dropped] = [one, other].sort(byCreation);
  return { kept: kept as SyncItem, dropped: dropped as SyncItem };
};

const areAlike = (one: SyncItem, other: SyncItem, findPreset: FindPreset): boolean => {
  const a = practiceOf(one);
  const b = practiceOf(other);
  if (!a || !b) return false;
  if (a.practiceType !== b.practiceType) return false;
  if (a.createdAt === b.createdAt) return true;
  if (a.archived !== b.archived) return false;
  if (a.name === b.name) return true;
  const presetOfA = findPreset(a.name, a.practiceType);
  const presetOfB = findPreset(b.name, b.practiceType);
  return presetOfA !== null && presetOfB !== null && presetOfA.id === presetOfB.id;
};

/** The practice both had goes on under one name, and keeps the notes and the mantra goal whichever of them had. */
const unite = (state: SyncState, { kept, dropped }: Twins): void => {
  put(state, removedItem(dropped, kept.key.practice));
  const a = practiceOf(kept);
  if (!a) return;
  const b = practiceOf(dropped);
  const notes = a.notes ?? b?.notes ?? null;
  const mantraGoal = a.mantraGoal ?? b?.mantraGoal ?? null;
  if (notes !== a.notes || mantraGoal !== a.mantraGoal) {
    put(state, changedItem(kept, { ...a, notes, mantraGoal }));
  }
};

/** The reminder times of a practice before it met its twin. */
const slotsOf = (practice: SyncItem, mine: SyncState, theirs: SyncState): Map<string, SlotContent> => {
  const source = mine.has(keyId(practice.key)) ? mine : theirs;
  const slots = new Map<string, SlotContent>();
  for (const it of ofKind(source, 'SLOT', practice.key.practice)) {
    const slot = slotOf(it);
    if (slot) slots.set(it.key.uid, slot);
  }
  return slots;
};

/** Reminder times the user set replace the ones a preset came with; otherwise all of them stay. */
const chooseSlots = (
  state: SyncState,
  twins: Twins,
  kept: Map<string, SlotContent>,
  dropped: Map<string, SlotContent>,
  findPreset: FindPreset,
): void => {
  const keptIsPreset = hasPresetSlots(twins.kept, kept, findPreset);
  if (keptIsPreset === hasPresetSlots(twins.dropped, dropped, findPreset)) return;
  const chosen = keptIsPreset ? dropped : kept;
  if (chosen.size === 0) return;
  for (const it of ofKind(state, 'SLOT', twins.kept.key.practice).filter((x) => x.content != null)) {
    put(state, changedItem(it, chosen.get(it.key.uid) ?? null));
  }
};

const hasPresetSlots = (item: SyncItem, slots: Map<string, SlotContent>, findPreset: FindPreset): boolean => {
  const p = practiceOf(item);
  if (!p) return false;
  const preset = findPreset(p.name, p.practiceType);
  if (!preset) return false;
  // Earlier versions made some of them longer, so only the times and whether they are on are compared.
  const times = new Set([...slots.values()].map((s) => `${s.minuteOfDay} ${s.enabled}`));
  const presetTimes = new Set(preset.reminders.map((minute) => `${minute} true`));
  return times.size === presetTimes.size && [...times].every((t) => presetTimes.has(t));
};

/** What belongs to a practice goes with it: into the one it became part of, or away. */
const followPractices = (state: SyncState): void => {
  const children = [...state.values()].filter((it) => it.key.kind !== 'PRACTICE' && it.key.practice !== '');
  for (const child of children) drop(state, child.key);
  for (const item of children) {
    const name = current(state, practiceKey(item.key.practice)).practice;
    if (isLive(state, practiceKey(name))) offer(state, { ...item, key: { ...item.key, practice: name } });
  }
};

/**
 * When a backup of one device was loaded into the other, or one had already been in sync with the other before, both
 * have the same acts. Such a sitting has the same time to the millisecond, but it may have been moved from its reminder
 * time since. For malas see dropCopiedMalas.
 */
const dropCopies = (state: SyncState, mine: Set<string>, theirs: Set<string>): void => {
  const groups = new Map<string, SyncItem[]>();
  for (const it of [...state.values()]) {
    const entry = entryOf(it);
    if (!entry || entry.value != null) continue;
    const id = keyId(it.key);
    if (mine.has(id) === theirs.has(id)) continue;
    push(groups, JSON.stringify([it.key.practice, entry.date, entry.answeredAt]), it);
  }
  for (const same of groups.values()) {
    if (!same.some((x) => mine.has(keyId(x.key)))) continue;
    if (!same.some((x) => theirs.has(keyId(x.key)))) continue;
    const kept = firstMin(same, (a, b) => cmpKindUid(a.key, b.key));
    for (const x of same) if (x !== kept) put(state, removedItem(x));
  }
};

const cmpKindUid = (a: SyncKey, b: SyncKey): number =>
  cmp(SYNC_KINDS.indexOf(a.kind), SYNC_KINDS.indexOf(b.kind)) || cmp(a.uid, b.uid);

/** One reminder time at each time of the day, and answers only for those that exist. */
const settleSlots = (state: SyncState): void => {
  const groups = new Map<string, SyncItem[]>();
  for (const it of ofKind(state, 'SLOT')) {
    if (it.content == null) continue;
    push(groups, JSON.stringify([it.key.practice, slotOf(it)?.minuteOfDay ?? null]), it);
  }
  for (const same of groups.values()) {
    const kept = firstMin(same, (a, b) => cmp(a.key.uid, b.key.uid));
    for (const x of same) if (x !== kept) put(state, removedItem(x, kept.key.uid));
  }
  const answers = ofKind(state, 'ANSWER');
  for (const a of answers) drop(state, a.key);
  for (const a of answers) offer(state, { ...a, key: current(state, a.key) });
  for (const a of ofKind(state, 'ANSWER')) closeWithoutSlot(state, a);
};

/** What was done at a deleted reminder time stays as an extra, as in `PracticeRepository.deleteSlot`. */
const closeWithoutSlot = (state: SyncState, answer: SyncItem): void => {
  const entry = entryOf(answer);
  if (!entry) return;
  const slot = answeredSlotOf(answer.key);
  if (slot === NO_SLOT_UID || isLive(state, { kind: 'SLOT', practice: answer.key.practice, uid: slot })) return;
  if (entry.status === 'COMPLETED') offer(state, { ...answer, key: formerAnswerKey(answer.key) });
  put(state, removedItem(answer));
};

/** The malas of practices that are not copies of each other were said apart, so those are not copies. */
const dropMalasOfCopies = (
  state: SyncState,
  independent: Set<string>,
  mine: SyncState,
  theirs: SyncState,
): void => {
  const ofMine = movedKeys(state, mine);
  const ofTheirs = movedKeys(state, theirs);
  const groups = new Map<string, SyncKey[]>();
  for (const it of ofKind(state, 'ORIGIN')) push(groups, it.key.practice, it.key);
  const practices = [...groups]
    .filter(
      ([practice, origins]) =>
        !independent.has(practice) &&
        !origins.some((k) => ofMine.has(keyId(k)) && ofTheirs.has(keyId(k))),
    )
    .map(([practice]) => practice);
  for (const practice of practices) dropCopiedMalas(state, practice, [mine, theirs], ofMine, ofTheirs);
};

/** The malas of each day (by practice and date) in a state: DAY items and the malas of deleted reminder times. */
export const malaDays = (state: SyncState): Map<string, number> => {
  const days = new Map<string, number>();
  for (const item of state.values()) {
    if (item.key.kind === 'DAY') {
      addMalas(days, item.key.practice, dayOf(item.key), amountOf(item));
    } else if (item.key.kind === 'EXTRA') {
      const entry = entryOf(item);
      if (entry && entry.value != null) addMalas(days, item.key.practice, entry.date, entry.value);
    }
  }
  return days;
};

/** [malaDays] with the answers to the reminders. [nameOf] tells what a practice is called now. */
const allMalas = (state: SyncState, nameOf: (practice: string) => string): Map<string, number> => {
  const all = new Map<string, number>();
  for (const [id, malas] of malaDays(state)) {
    const [practice, date] = JSON.parse(id) as [string, string];
    addMalas(all, nameOf(practice), date, malas);
  }
  for (const answer of ofKind(state, 'ANSWER')) {
    const entry = entryOf(answer);
    if (!entry) continue;
    addMalas(all, nameOf(answer.key.practice), entry.date, entry.value ?? 0);
  }
  return all;
};

/**
 * Takes off what both sides have of the malas of [practice], when neither had heard of the other's: one was loaded
 * from a backup of the other, or joined again. Of each day the larger count stays.
 */
const dropCopiedMalas = (
  state: SyncState,
  practice: string,
  before: SyncState[],
  mine: Set<string>,
  theirs: Set<string>,
): void => {
  const origins = ofKind(state, 'ORIGIN', practice).map((it) => it.key);
  const sides = [
    origins.filter((k) => mine.has(keyId(k))),
    origins.filter((k) => !mine.has(keyId(k))),
  ].filter((side) => side.length > 0);
  if (sides.length < 2) return;
  const minUid = (side: SyncKey[]): string => side.map((k) => k.uid).reduce((m, u) => (u < m ? u : m));
  const newcomer = firstMin(sides, (a, b) => cmp(a.length, b.length) || cmp(minUid(a), minUid(b)));
  const source = `copied by ${minUid(newcomer)}`;

  dropCopiedAnswers(state, practice, mine, theirs);
  const largest = new Map<string, number>();
  for (const st of before) {
    for (const [id, malas] of allMalas(st, (p) => current(state, practiceKey(p)).practice)) {
      largest.set(id, Math.max(largest.get(id) ?? malas, malas));
    }
  }
  const days = malaDays(state);
  for (const [id, malas] of allMalas(state, (p) => p)) {
    const [name, date] = JSON.parse(id) as [string, string];
    if (name !== practice) continue;
    const copied = Math.min(malas - (largest.get(id) ?? 0), days.get(id) ?? 0);
    if (copied > 0) {
      offer(state, { key: dayKey(practice, date, source), at: copied, content: { type: 'amount', amount: -copied }, aliasOf: null });
    }
  }
};

/** The same answer may belong to a reminder time that was moved on one side. */
const dropCopiedAnswers = (state: SyncState, practice: string, mine: Set<string>, theirs: Set<string>): void => {
  const groups = new Map<string, SyncItem[]>();
  for (const it of ofKind(state, 'ANSWER', practice)) {
    const entry = entryOf(it);
    if (!entry || entry.value == null) continue;
    const id = keyId(it.key);
    if (mine.has(id) === theirs.has(id)) continue;
    push(groups, JSON.stringify([entry.date, entry.value]), it);
  }
  for (const same of groups.values()) {
    const sorted = [...same].sort((a, b) => cmp(a.key.uid, b.key.uid));
    const inMine = sorted.filter((x) => mine.has(keyId(x.key)));
    const notInMine = sorted.filter((x) => !mine.has(keyId(x.key)));
    const sides = [inMine, notInMine].sort((a, b) =>
      cmp(a[0]?.key.uid ?? '', b[0]?.key.uid ?? ''),
    );
    const kept = sides[0] ?? [];
    const dropped = sides[1] ?? [];
    for (const x of dropped.slice(0, kept.length)) put(state, removedItem(x));
  }
};
