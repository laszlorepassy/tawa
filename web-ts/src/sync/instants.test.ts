import { describe, expect, it } from 'vitest';
import { setupKeyOf } from './instants';

describe('the setup key of a practice', () => {
  it('is the creation text as stored, with no fraction', () => {
    expect(setupKeyOf('2026-01-01T08:00:00Z')).toBe('2026-01-01T08:00:00Z');
  });

  it('is the creation text as stored, with three fraction digits (milliseconds)', () => {
    expect(setupKeyOf('2026-01-01T08:00:00.120Z')).toBe('2026-01-01T08:00:00.120Z');
  });

  it('keeps seven fraction digits unchanged, not cut to milliseconds', () => {
    expect(setupKeyOf('2026-01-01T08:00:00.1234567Z')).toBe('2026-01-01T08:00:00.1234567Z');
  });

  it('keeps nine fraction digits unchanged, as Kotlin writes a nanosecond creation', () => {
    expect(setupKeyOf('2026-01-01T08:00:00.123456789Z')).toBe('2026-01-01T08:00:00.123456789Z');
  });
});
