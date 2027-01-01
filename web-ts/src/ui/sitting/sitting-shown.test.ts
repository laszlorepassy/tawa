import { describe, expect, it } from 'vitest';
import { isSittingShown, textAtEnd } from './sitting-shown';

describe('whether the sitting screen is shown', () => {
  it('is shown while a sitting runs, or its outcome is on the screen', () => {
    expect(isSittingShown({ sitting: {}, outcome: null, settling: false })).toBe(true);
    expect(isSittingShown({ sitting: null, outcome: {}, settling: false })).toBe(true);
  });

  // The sitting ended, and its outcome is not set yet: the screen must not drop out in between.
  it('is shown while the ended sitting is being recorded', () => {
    expect(isSittingShown({ sitting: null, outcome: null, settling: true })).toBe(true);
  });

  it('is hidden when nothing runs, nothing is shown and nothing is recorded', () => {
    expect(isSittingShown({ sitting: null, outcome: null, settling: false })).toBe(false);
  });
});

describe('the prayer at the end of a sitting', () => {
  it('stays when it is open, and opens when it has not been shown yet', () => {
    expect(textAtEnd({ open: 'DEDICATION', dedicationShown: true, hasDedication: true })).toBe('DEDICATION');
    expect(textAtEnd({ open: null, dedicationShown: false, hasDedication: true })).toBe('DEDICATION');
    expect(textAtEnd({ open: 'OPENING', dedicationShown: false, hasDedication: true })).toBe('DEDICATION');
  });

  it('does not come back once closed, and there is none where it is off', () => {
    expect(textAtEnd({ open: null, dedicationShown: true, hasDedication: true })).toBeNull();
    expect(textAtEnd({ open: null, dedicationShown: false, hasDedication: false })).toBeNull();
    expect(textAtEnd({ open: 'OPENING', dedicationShown: false, hasDedication: false })).toBeNull();
  });
});
