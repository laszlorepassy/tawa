import { describe, expect, it } from 'vitest';
import { alreadySent, planFor, planText, pushAddressOf, randomHex, timesOf } from './push-rules';

const DAY = 24 * 60 * 60 * 1000;
const NOW = Date.UTC(2026, 0, 10, 12);
const ENDPOINT = 'https://web.push.apple.com/abc';

describe('whether the relay already has the times', () => {
  it('is false with nothing sent before, or for another subscription', () => {
    expect(alreadySent(null, ENDPOINT, [NOW + 1000], NOW)).toBe(false);
    expect(alreadySent({ endpoint: 'https://other', times: [NOW + 1000] }, ENDPOINT, [NOW + 1000], NOW)).toBe(false);
  });

  it('is true for the same times still to come', () => {
    const sent = { endpoint: ENDPOINT, times: [NOW + 1000, NOW + 5000] };
    expect(alreadySent(sent, ENDPOINT, [NOW + 1000, NOW + 5000], NOW)).toBe(true);
  });

  it('is false when a time still to come is taken away or moved, but not when a later one is added', () => {
    const sent = { endpoint: ENDPOINT, times: [NOW + 1000, NOW + 5000] };
    expect(alreadySent(sent, ENDPOINT, [NOW + 1000], NOW)).toBe(false);
    expect(alreadySent(sent, ENDPOINT, [NOW + 1000, NOW + 5000, NOW + 6000], NOW)).toBe(true);
    expect(alreadySent({ endpoint: ENDPOINT, times: [NOW + 1000] }, ENDPOINT, [NOW + 2000], NOW)).toBe(false);
  });

  it('ignores times that have passed', () => {
    const sent = { endpoint: ENDPOINT, times: [NOW - 1000, NOW + 5000] };
    expect(alreadySent(sent, ENDPOINT, [NOW + 5000], NOW)).toBe(true);
  });

  it('is false when the last time is two days or more after the last sent one', () => {
    const sent = { endpoint: ENDPOINT, times: [NOW + 1000] };
    expect(alreadySent(sent, ENDPOINT, [NOW + 1000, NOW + 3 * DAY], NOW)).toBe(false);
  });
});

describe('the ids and addresses', () => {
  it('makes the subscription id from bytes as lowercase hex', () => {
    expect(randomHex(new Uint8Array([0, 15, 255, 16]))).toBe('000fff10');
  });

  it('calls the relay on its web address', () => {
    expect(pushAddressOf('wss://tawa-sync.repassylaszlo.hu')).toBe('https://tawa-sync.repassylaszlo.hu');
  });
});

describe('the plan the worker reads', () => {
  it('sorts the reminders and gives their times in order', () => {
    const plan = planFor('It is time to practise.', [
      { at: NOW + 3000, name: 'B' },
      { at: NOW + 1000, name: 'A' },
    ]);
    expect(plan.reminders.map((r) => r.name)).toEqual(['A', 'B']);
    expect(timesOf(plan.reminders)).toEqual([NOW + 1000, NOW + 3000]);
  });

  it('is the same text for the same reminders, so an unchanged plan is recognised', () => {
    const reminders = [{ at: NOW + 1000, name: 'A' }];
    expect(planText(planFor('x', reminders))).toBe(planText(planFor('x', reminders)));
  });
});
