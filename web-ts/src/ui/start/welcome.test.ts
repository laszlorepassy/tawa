import { describe, expect, it } from 'vitest';
import { welcomeDue } from './welcome';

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
