import { describe, expect, it } from 'vitest';
import { type FindPreset, merge } from './merge';
import {
  type EntryContent,
  type PracticeContent,
  type SyncContent,
  type SyncItem,
  type SyncKey,
  type SyncState,
  answerKey,
  dayKey,
  encodeItem,
  formerAnswerKey,
  keyId,
  offsetKey,
  originKey,
  practiceKey,
} from './items';

// Port of the merge scenarios of SyncTest.kt and UntimedSyncTest.kt that the merge alone decides, written on states
// built by hand. The rest needs the database and is not here (see the report).

const CREATED = '2026-01-01T09:00:00Z';
const LATER = '2026-02-01T09:00:00Z';
const DAY = '2026-03-01';

const practice = (name: string, extra: Partial<PracticeContent> = {}): PracticeContent => ({
  type: 'practice',
  name,
  colorArgb: 1,
  notes: null,
  archived: false,
  archivedAt: null,
  createdAt: CREATED,
  timerMinutes: 5,
  practiceType: 'COUNT',
  dailyGoal: 1,
  mantraOrder: null,
  mantraGoal: null,
  weeklyGoal: null,
  ...extra,
});

const live = (key: SyncKey, at: number, content: SyncContent): SyncItem => ({ key, at, content, aliasOf: null });
const gone = (key: SyncKey, at: number, aliasOf: string | null = null): SyncItem => ({ key, at, content: null, aliasOf });
const state = (...items: SyncItem[]): SyncState => new Map(items.map((i) => [keyId(i.key), i]));
const slot = (minuteOfDay: number, enabled = true): SyncContent => ({ type: 'slot', minuteOfDay, enabled, timerMinutes: null });
const amount = (n: number): SyncContent => ({ type: 'amount', amount: n });
const entry = (over: Partial<EntryContent> = {}): EntryContent => ({
  type: 'entry',
  date: DAY,
  status: 'COMPLETED',
  value: 2,
  answeredAt: `${DAY}T00:00:00Z`,
  source: 'IN_APP',
  minutes: null,
  minuteOfDay: null,
  note: null,
  ...over,
});
const prayerKey = (uid: string): SyncKey => ({ kind: 'PRAYER', practice: '', uid });

/** Two presets that name the same practice: a stand-in for `PresetNames.find`, which lives in the Kotlin app. */
const noPresets: FindPreset = () => null;
const tawa: FindPreset = (name, type) => (name === 'Tawa' && type === 'TIMED' ? { id: 'TAWA', reminders: [480] } : null);

const canon = (s: SyncState): string[] => [...s.values()].map((i) => JSON.stringify(encodeItem(i))).sort();
const at = (s: SyncState, key: SyncKey): SyncItem | undefined => s.get(keyId(key));
const dayTotal = (s: SyncState, practiceId: string, date: string): number =>
  [...s.values()]
    .filter((i) => i.key.kind === 'DAY' && i.key.practice === practiceId && i.key.uid.startsWith(`${date}/`))
    .reduce((sum, i) => sum + (i.content?.type === 'amount' ? i.content.amount : 0), 0);

/**
 * Merges, and checks what the Kotlin tests check on top of the outcome: the same result the other way round, and
 * nothing changes when the result is merged again with either side or with itself.
 */
const mergeLaws = (mine: SyncState, theirs: SyncState, findPreset: FindPreset = noPresets): SyncState => {
  const merged = merge(mine, theirs, findPreset);
  expect(canon(merge(theirs, mine, findPreset))).toEqual(canon(merged));
  expect(canon(merge(merged, mine, findPreset))).toEqual(canon(merged));
  expect(canon(merge(merged, theirs, findPreset))).toEqual(canon(merged));
  expect(canon(merge(merged, merged, findPreset))).toEqual(canon(merged));
  return merged;
};

describe('merge: what each side had', () => {
  it('both get what the other had, and merging again changes nothing', () => {
    const mine = state(live(practiceKey('shine'), 1, practice('Shiné')));
    const theirs = state(live(practiceKey('vajra'), 1, practice('Vajrasattva', { createdAt: LATER })));
    const merged = mergeLaws(mine, theirs);
    expect(merged.size).toBe(2);
    expect(at(merged, practiceKey('shine'))).toEqual(mine.get(keyId(practiceKey('shine'))));
    expect(at(merged, practiceKey('vajra'))).toEqual(theirs.get(keyId(practiceKey('vajra'))));
  });

  it('the prayers go over, and so does taking a wording back', () => {
    const mine = state(live(prayerKey('wording/OPENING'), 3, { type: 'prayer', isShown: null, wording: null }));
    const theirs = state(live(prayerKey('wording/OPENING'), 1, { type: 'prayer', isShown: null, wording: 'My words' }));
    const merged = mergeLaws(mine, theirs);
    expect(at(merged, prayerKey('wording/OPENING'))?.content).toEqual({ type: 'prayer', isShown: null, wording: null });
  });

  it('a practice that two devices turn out to share keeps its prayers', () => {
    const mine = state(
      live(practiceKey('p1'), 1, practice('Shiné')),
      live({ kind: 'PRAYER', practice: 'p1', uid: 'OPENING' }, 1, { type: 'prayer', isShown: true, wording: null }),
    );
    const theirs = state(live(practiceKey('p2'), 2, practice('Shiné')));
    const merged = mergeLaws(mine, theirs);
    // Same creation time: the one changed last is kept, the other one is now a name of it.
    expect(at(merged, practiceKey('p2'))?.content).toEqual(practice('Shiné'));
    expect(at(merged, practiceKey('p1'))).toMatchObject({ content: null, aliasOf: 'p2' });
    expect(at(merged, { kind: 'PRAYER', practice: 'p2', uid: 'OPENING' })?.content).toEqual({
      type: 'prayer',
      isShown: true,
      wording: null,
    });
  });

  it('the mantra goal goes over, both ways, and so does taking it away', () => {
    const goal = practiceKey('m');
    const withGoal = practice('Mantra', { mantraGoal: 111_111 });
    const without = practice('Mantra', { mantraGoal: null });
    expect(at(mergeLaws(state(live(goal, 2, withGoal)), state(live(goal, 1, without))), goal)?.content).toEqual(withGoal);
    expect(at(mergeLaws(state(live(goal, 1, without)), state(live(goal, 2, withGoal))), goal)?.content).toEqual(withGoal);
    expect(at(mergeLaws(state(live(goal, 2, without)), state(live(goal, 1, withGoal))), goal)?.content).toEqual(without);
  });

  it('an offset: the later change wins, and of a tie the larger amount that is not zero', () => {
    // An offset belongs to its practice, which must be live, or it goes with the practice.
    const offset = offsetKey('m');
    const home = (content: SyncItem) => state(live(practiceKey('m'), 1, practice('Mantra')), content);
    const offsetOf = (merged: SyncState) => at(merged, offset)?.content;
    expect(offsetOf(mergeLaws(home(live(offset, 1, amount(100))), home(live(offset, 3, amount(200)))))).toEqual(amount(200));
    expect(offsetOf(mergeLaws(home(live(offset, 3, amount(300))), home(live(offset, 3, amount(200)))))).toEqual(amount(300));
    expect(offsetOf(mergeLaws(home(live(offset, 3, amount(0))), home(live(offset, 3, amount(5)))))).toEqual(amount(5));
  });

  it('later names of the same practice win', () => {
    const key = practiceKey('p');
    const merged = mergeLaws(state(live(key, 1, practice('Earlier'))), state(live(key, 2, practice('Later'))));
    expect(at(merged, key)?.content).toEqual(practice('Later'));
  });

  it('two practices of other types are not twins, even with the same creation time', () => {
    const merged = mergeLaws(
      state(live(practiceKey('a'), 1, practice('Tawa', { practiceType: 'TIMED' }))),
      state(live(practiceKey('b'), 1, practice('Tawa', { practiceType: 'COUNT' }))),
      tawa,
    );
    expect(merged.size).toBe(2);
    expect(at(merged, practiceKey('a'))?.content).not.toBeNull();
    expect(at(merged, practiceKey('b'))?.content).not.toBeNull();
  });
});

describe('merge: what was deleted', () => {
  it('a deleted practice stays deleted, whatever was done to it on the other device, and its counts go with it', () => {
    const key = practiceKey('p');
    const day = dayKey('p', DAY, 'device0');
    const mine = state(live(key, 5, practice('Mantra')), live(day, 1, amount(2)));
    const theirs = state(gone(key, 0));
    const merged = mergeLaws(mine, theirs);
    expect(at(merged, key)?.content).toBeNull();
    expect(at(merged, day)).toBeUndefined();
  });

  it('a default practice deleted on one stays deleted; a rename of it that is later wins over it', () => {
    const key = practiceKey('default-practice');
    expect(at(mergeLaws(state(live(key, 0, practice('Movement'))), state(gone(key, 1))), key)?.content).toBeNull();
    const renamed = mergeLaws(state(live(key, 0, practice('Movement'))), state(live(key, 1, practice('Taichi'))), noPresets);
    expect(at(renamed, key)?.content).toEqual(practice('Taichi'));
  });

  it('a deleted reminder time goes, and the other reminder times stay', () => {
    const p = practiceKey('p');
    const s1 = { kind: 'SLOT', practice: 'p', uid: 'S1' } as const;
    const s2 = { kind: 'SLOT', practice: 'p', uid: 'S2' } as const;
    const mine = state(live(p, 1, practice('Mantra')), live(s1, 1, slot(480)), live(s2, 1, slot(540)));
    const theirs = state(live(p, 1, practice('Mantra')), gone(s1, 2));
    const merged = mergeLaws(mine, theirs);
    expect(at(merged, s1)?.content).toBeNull();
    expect(at(merged, s2)?.content).toEqual(slot(540));
  });

  it('an answer whose reminder time was deleted elsewhere becomes an extra, once', () => {
    const p = practiceKey('p');
    const s1 = { kind: 'SLOT', practice: 'p', uid: 'S1' } as const;
    const answer = answerKey('p', DAY, 'S1');
    const mine = state(live(p, 1, practice('Mantra')), live(s1, 1, slot(480)), live(answer, 1, entry()));
    const theirs = state(live(p, 1, practice('Mantra')), gone(s1, 2));
    const merged = mergeLaws(mine, theirs);
    expect(at(merged, answer)?.content).toBeNull();
    expect(at(merged, formerAnswerKey(answer))?.content).toEqual(entry());
  });
});

describe('merge: reminder times and answers', () => {
  it('two reminder times at the same minute become one', () => {
    const p = practiceKey('p');
    const s1 = { kind: 'SLOT', practice: 'p', uid: 'S1' } as const;
    const s2 = { kind: 'SLOT', practice: 'p', uid: 'S2' } as const;
    const merged = mergeLaws(
      state(live(p, 1, practice('Mantra')), live(s1, 1, slot(480))),
      state(live(p, 1, practice('Mantra')), live(s2, 1, slot(480))),
    );
    expect(at(merged, s1)?.content).toEqual(slot(480));
    expect(at(merged, s2)).toMatchObject({ content: null, aliasOf: 'S1' });
  });

  it('the note and the minutes of an answer go with the later edit, to the others too', () => {
    const p = practiceKey('p');
    const answer = answerKey('p', DAY, 'S1');
    const s1 = { kind: 'SLOT', practice: 'p', uid: 'S1' } as const;
    const mine = state(live(p, 1, practice('Mantra')), live(s1, 1, slot(480)), live(answer, 1, entry({ note: 'Calm', minutes: 5 })));
    const theirs = state(live(p, 1, practice('Mantra')), live(s1, 1, slot(480)), live(answer, 2, entry({ note: null, minutes: 10 })));
    const merged = mergeLaws(mine, theirs);
    expect(at(merged, answer)?.content).toEqual(entry({ note: null, minutes: 10 }));
  });
});

describe('merge: twins, copies and malas', () => {
  it('the same ready-made practice on both becomes one, with its malas and reminder times', () => {
    const p1 = practiceKey('p1');
    const p2 = practiceKey('p2');
    const mine = state(
      live(p1, 1, practice('Tawa', { practiceType: 'TIMED' })),
      live({ kind: 'SLOT', practice: 'p1', uid: 'S1' }, 1, slot(480)),
      live(dayKey('p1', DAY, 'device0'), 1, amount(1)),
    );
    const theirs = state(
      live(p2, 1, practice('Tawa', { practiceType: 'TIMED', createdAt: LATER })),
      live({ kind: 'SLOT', practice: 'p2', uid: 'S2' }, 1, slot(480)),
      live(dayKey('p2', DAY, 'device1'), 1, amount(2)),
    );
    const merged = mergeLaws(mine, theirs, tawa);
    expect(at(merged, p2)).toMatchObject({ content: null, aliasOf: 'p1' });
    expect(at(merged, p1)?.content).toEqual(practice('Tawa', { practiceType: 'TIMED' }));
    expect(dayTotal(merged, 'p1', DAY)).toBe(3);
    expect(at(merged, { kind: 'SLOT', practice: 'p1', uid: 'S2' })).toMatchObject({ content: null, aliasOf: 'S1' });
  });

  it('a backup of one device loaded into the other is not counted twice', () => {
    const p = practiceKey('p');
    const mine = state(
      live(p, 1, practice('Mantra')),
      gone(originKey('p', 'device0'), 0),
      live(dayKey('p', DAY, 'device0'), 1, amount(4)),
    );
    const theirs = state(
      live(p, 1, practice('Mantra')),
      gone(originKey('p', 'device1'), 0),
      live(dayKey('p', DAY, 'device1'), 1, amount(5)),
    );
    const merged = mergeLaws(mine, theirs);
    // The 4 of the phone were in the 5 of the PC too: the 4 are taken off once, so 5 remain.
    expect(at(merged, dayKey('p', DAY, 'copied by device0'))?.content).toEqual(amount(-4));
    expect(dayTotal(merged, 'p', DAY)).toBe(5);
  });

  it('malas said on both devices on an earlier day add up on that day', () => {
    const p = practiceKey('p');
    const earlier = '2026-02-01';
    const merged = mergeLaws(
      state(live(p, 1, practice('Mantra')), live(dayKey('p', earlier, 'device0'), 1, amount(2))),
      state(live(p, 1, practice('Mantra')), live(dayKey('p', earlier, 'device1'), 1, amount(3))),
    );
    expect(dayTotal(merged, 'p', earlier)).toBe(5);
  });

  it('the order in which three devices hear of each other does not matter', () => {
    const p = practiceKey('p');
    const a = state(live(p, 1, practice('Mantra')), live(offsetKey('p'), 1, amount(10)));
    const b = state(live(p, 2, practice('Renamed')));
    const c = state(live(p, 1, practice('Mantra')), live(dayKey('p', DAY, 'device2'), 1, amount(4)));
    const orders = [
      [a, b, c],
      [a, c, b],
      [b, a, c],
      [b, c, a],
      [c, a, b],
      [c, b, a],
    ];
    const results = orders.map(([x, y, z]) => merge(merge(x!, y!, noPresets), z!, noPresets));
    for (const result of results) expect(canon(result)).toEqual(canon(results[0]!));
    expect(at(results[0]!, p)?.content).toEqual(practice('Renamed'));
    expect(at(results[0]!, offsetKey('p'))?.content).toEqual(amount(10));
    expect(dayTotal(results[0]!, 'p', DAY)).toBe(4);
  });
});

/*
 * Not ported, because the outcome is decided by the database and its journal, not by the merge alone (see
 * SyncTest.kt, UntimedSyncTest.kt): "malas said on both add up", "corrected minutes go over" (rows), "single mantras
 * stay on their device until they fill a mala", "a new total set on one ...", "earlier malas go over ..." (rows),
 * "a mala broken for a mantra taken back on one ...", "the later change ... changes of two things both stay" (its
 * reminder times are rows), "the same ready-made practice on four devices becomes one", "an import while paired ...",
 * "a reminder answered on the phone ...", "what one device heard from another reaches a third one", "single mantras
 * of two practices that became one ...", "a device that joins later or again ...", "a practice deleted while a device
 * was disconnected ...", "mantras taken back from the same malas on three devices ...", "whatever the devices do ...",
 * "a day that was changed is the same everywhere ...", "malas have no time finer than the day ...", "malas and notes
 * survive a backup", "devices that shared their single mantras go on with the same malas", "mantras taken back below
 * nothing ...", UntimedSyncTest's "an untimed practice ...", "the default practice is added once ...", "the default
 * practice in use is not lost ...".
 */
