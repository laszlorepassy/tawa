import { describe, expect, it } from 'vitest';
import { UnreadableMessage, newSecret, seal, type Bytes } from './cipher';
import {
  type StateMessage,
  encodeMessage,
  fingerprint,
  openMessage,
  sealMessage,
  toState,
} from './message';
import { type SyncItem, type SyncState, changedItem, encodeItem, extraKey, keyId, practiceKey, removedItem, answerKey, dayKey } from './items';

const text = (s: string) => new TextEncoder().encode(s);

const practice = (name: string): SyncItem => ({
  key: practiceKey(name),
  at: 5,
  content: {
    type: 'practice',
    name,
    colorArgb: -1,
    notes: null,
    archived: false,
    archivedAt: null,
    createdAt: '2026-01-01T00:00:00Z',
    timerMinutes: 5,
    practiceType: 'TIMED',
    dailyGoal: 1,
    mantraOrder: null,
    mantraGoal: null,
    weeklyGoal: null,
  },
  aliasOf: null,
});

const stateOf = (items: SyncItem[]): StateMessage => ({ type: 'state', version: 4, items });

describe('the wire format', () => {
  it('leaves out nulls and defaults, keeps the declared order', () => {
    expect(JSON.stringify(encodeItem(practice('p')))).toBe(
      '{"key":{"kind":"PRACTICE","practice":"p"},"at":5,"content":{"type":"practice","name":"p",' +
        '"colorArgb":-1,"createdAt":"2026-01-01T00:00:00Z","timerMinutes":5,"practiceType":"TIMED","dailyGoal":1}}',
    );
  });

  it('writes a removed item without content', () => {
    const item = removedItem(
      { key: answerKey('p', '2026-01-02', 's'), at: 4, content: null, aliasOf: null },
      'x',
    );
    expect(JSON.stringify(encodeItem(item))).toBe(
      '{"key":{"kind":"ANSWER","practice":"p","uid":"2026-01-02/s"},"at":5,"aliasOf":"x"}',
    );
  });

  it('writes the message type first, then the version and the items', () => {
    expect(encodeMessage(stateOf([dayItem()]))).toMatch(/^\{"type":"state","version":4,"items":\[\{"key":/);
  });

  it('reads a message with unknown fields', async () => {
    const secret = newSecret();
    const raw = '{"type":"invite","code":"tawa-sync:1:x","extra":[1,2]}';
    expect(await openMessage(secret, await seal(secret, text(raw)))).toEqual({
      type: 'invite',
      code: 'tawa-sync:1:x',
    });
  });

  it('reads a newer version as an empty state, which is not written over anything', async () => {
    const secret = newSecret();
    const raw = '{"type":"state","version":5,"items":[{"something":"new"}]}';
    expect(await openMessage(secret, await seal(secret, text(raw)))).toEqual({
      type: 'state',
      version: 5,
      items: [],
    });
  });

  it('refuses an unknown kind, an unknown message type and an unknown content type', async () => {
    const secret = newSecret();
    const kind = '{"type":"state","version":4,"items":[{"key":{"kind":"NOPE","practice":"p"},"at":1}]}';
    const message = '{"type":"nope","version":4}';
    const content =
      '{"type":"state","version":4,"items":[{"key":{"kind":"SLOT","practice":"p"},"at":1,"content":{"type":"x"}}]}';
    for (const raw of [kind, message, content]) {
      await expect(openMessage(secret, await seal(secret, text(raw)))).rejects.toThrow();
    }
  });

  it('refuses a required field that is missing', async () => {
    const secret = newSecret();
    const raw = '{"type":"state","version":4}';
    await expect(openMessage(secret, await seal(secret, text(raw)))).rejects.toThrow();
  });

  it('refuses text that is not JSON', async () => {
    const secret = newSecret();
    await expect(openMessage(secret, await seal(secret, text('not json')))).rejects.toThrow(SyntaxError);
  });

  it('a message of another code is an UnreadableMessage, not a JSON error', async () => {
    const sealed = await sealMessage(newSecret(), stateOf([]));
    await expect(openMessage(newSecret(), sealed)).rejects.toBeInstanceOf(UnreadableMessage);
  });

  it('a hello and an invite round trip', async () => {
    const secret = newSecret();
    const hello = { type: 'hello' as const, version: 4, fingerprint: 'abc' };
    const invite = { type: 'invite' as const, code: 'tawa-sync:1:x' };
    expect(await openMessage(secret, await sealMessage(secret, hello))).toEqual(hello);
    expect(await openMessage(secret, await sealMessage(secret, invite))).toEqual(invite);
  });
});

const dayItem = (): SyncItem => ({
  key: dayKey('p', '2026-01-02', 'd'),
  at: 1,
  content: { type: 'amount', amount: 2 },
  aliasOf: null,
});

describe('the items of a state', () => {
  it('refuses an item this app cannot use', () => {
    const wrongKind: SyncItem = { ...practice('p'), key: dayKey('p', '2026-01-01', 'd') };
    expect(() => toState(stateOf([wrongKind]))).toThrow();
    const badDay: SyncItem = { ...dayItem(), key: dayKey('p', '2026-02-30', 'd') };
    expect(() => toState(stateOf([badDay]))).toThrow();
    const badGoal = practice('p');
    if (badGoal.content?.type === 'practice') badGoal.content.dailyGoal = 0;
    expect(() => toState(stateOf([badGoal]))).toThrow();
  });

  it('a removed item and a changed item are valid', () => {
    expect(() => toState(stateOf([removedItem(practice('p'))]))).not.toThrow();
    expect(() => toState(stateOf([changedItem(dayItem(), null, 9)]))).not.toThrow();
  });

  it('the later of two items with one key wins', () => {
    const state = toState(stateOf([practice('p'), { ...practice('p'), at: 9 }]));
    expect(state.get(keyId(practiceKey('p')))?.at).toBe(9);
  });

  it('extra keys are unique per act', () => {
    const entry = { type: 'entry' as const, date: '2026-01-02', status: 'COMPLETED', value: null, answeredAt: '2026-01-02T10:00:00Z', source: 'IN_APP', minutes: 3, minuteOfDay: null, note: null };
    expect(extraKey('p', entry, 1).uid).toBe('2026-01-02/2026-01-02T10:00:00Z/1');
  });
});

describe('the fingerprint', () => {
  it('does not depend on the order the items come in', async () => {
    const a = toState(stateOf([practice('a'), practice('b'), dayItem()]));
    const b = toState(stateOf([dayItem(), practice('b'), practice('a')]));
    expect(await fingerprint(a)).toBe(await fingerprint(b));
  });

  it('changes when anything changes', async () => {
    const before: SyncState = toState(stateOf([practice('a')]));
    const after: SyncState = toState(stateOf([changedItem(practice('a'), practice('a').content, 0)]));
    expect(await fingerprint(before)).not.toBe(await fingerprint(after));
  });

  it('is 64 hex characters for an empty state', async () => {
    expect(await fingerprint(new Map())).toMatch(/^[0-9a-f]{64}$/);
  });
});
