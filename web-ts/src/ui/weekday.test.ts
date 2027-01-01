import { describe, expect, it } from 'vitest';
import { weekdayName } from './weekday';

const friday = new Date('2027-01-01T12:00:00');

describe('the name of a weekday', () => {
  it.each(['long', 'short', 'narrow'] as const)('starts with a small letter in Hungarian (%s)', (weekday) => {
    const name = weekdayName(friday, 'hu', { weekday });
    expect(name[0]).toBe('p');
  });

  it('keeps the capital of English', () => {
    expect(weekdayName(friday, 'en', { weekday: 'long' })).toBe('Friday');
    expect(weekdayName(friday, 'en', { weekday: 'short' })).toBe('Fri');
  });
});
