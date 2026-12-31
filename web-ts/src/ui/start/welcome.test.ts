import { describe, expect, it } from 'vitest';
import { welcomeDue } from './welcome';
import { wordingPreview } from '../settings/settings-store';

describe('when the welcome is due', () => {
  it('is due at the first opening in the browser', () => {
    expect(welcomeDue({ onboardingDone: false, installedShown: false }, false)).toBe(true);
  });

  it('is not due again in the browser once it was shown', () => {
    expect(welcomeDue({ onboardingDone: true, installedShown: false }, false)).toBe(false);
  });

  it('is due once more the first time the app runs installed, even if seen in the browser', () => {
    expect(welcomeDue({ onboardingDone: true, installedShown: false }, true)).toBe(true);
  });

  it('is not due installed after it was shown installed', () => {
    expect(welcomeDue({ onboardingDone: true, installedShown: true }, true)).toBe(false);
  });
});

describe('the wording preview', () => {
  it('shows the first two lines with content, then an ellipsis', () => {
    expect(wordingPreview('one\n\ntwo\nthree')).toBe('one\ntwo\u2026');
  });

  it('shows a short text whole', () => {
    expect(wordingPreview('one\ntwo')).toBe('one\ntwo');
  });
});
