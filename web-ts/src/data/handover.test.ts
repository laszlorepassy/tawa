// The newest page gets the data: the page that holds it hands it over, and only that one.
import { describe, expect, it } from 'vitest';
import { askToTakeOver, clearMoved, listenForTakeOver, wasMoved, type Channel } from './handover';

const store = () => {
  const items = new Map<string, string>();
  return {
    getItem: (key: string) => items.get(key) ?? null,
    setItem: (key: string, value: string) => void items.set(key, value),
    removeItem: (key: string) => void items.delete(key),
  };
};

/** Two ends of one channel: what one posts, the other receives, as with BroadcastChannel. */
const pair = (): [Channel, Channel] => {
  const a: Channel = { onmessage: null, postMessage: (data) => void b.onmessage?.({ data } as MessageEvent) };
  const b: Channel = { onmessage: null, postMessage: (data) => void a.onmessage?.({ data } as MessageEvent) };
  return [a, b];
};

const page = (holds: boolean) => {
  const [mine, other] = pair();
  const tab = store();
  let reloads = 0;
  listenForTakeOver(mine, () => holds, tab, () => reloads++);
  return { other, tab, reloads: () => reloads };
};

describe('handover', () => {
  it('the page with the data marks its tab and reloads when a newer page asks', () => {
    const old = page(true);
    askToTakeOver(old.other);
    expect(old.reloads()).toBe(1);
    expect(wasMoved(old.tab)).toBe(true);
    clearMoved(old.tab);
    expect(wasMoved(old.tab)).toBe(false);
  });

  it('a page without the data stays as it is', () => {
    const waiting = page(false);
    askToTakeOver(waiting.other);
    expect(waiting.reloads()).toBe(0);
    expect(wasMoved(waiting.tab)).toBe(false);
  });

  it('other messages are not a takeover', () => {
    const old = page(true);
    old.other.postMessage('something else');
    expect(old.reloads()).toBe(0);
  });
});
