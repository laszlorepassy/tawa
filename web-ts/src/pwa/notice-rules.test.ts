import { describe, expect, it } from 'vitest';
import {
  LOOK_PERIOD_MS,
  installGuideDue,
  installOptionOf,
  isIphoneAgent,
  isLookDue,
  notificationOfferDue,
  notificationStatusOf,
  shouldNotify,
} from './notice-rules';

describe('the install guide', () => {
  it('is due on an iPhone that has not the page on its Home Screen, until dismissed', () => {
    expect(installGuideDue({ iphone: true, installed: false, dismissed: false })).toBe(true);
    expect(installGuideDue({ iphone: true, installed: true, dismissed: false })).toBe(false);
    expect(installGuideDue({ iphone: true, installed: false, dismissed: true })).toBe(false);
    expect(installGuideDue({ iphone: false, installed: false, dismissed: false })).toBe(false);
  });

  it('recognises an iPhone or iPod whatever the browser is', () => {
    expect(isIphoneAgent('Mozilla/5.0 (iPod touch; CPU iPhone OS 18_2 like Mac OS X) CriOS/130')).toBe(true);
    expect(isIphoneAgent('Mozilla/5.0 (Windows NT 10.0) Chrome/130')).toBe(false);
  });

  it('offers the browser prompt where there is one, the guide on an iPhone, and nothing else', () => {
    expect(installOptionOf({ installed: false, canPrompt: true, iphone: false })).toBe('PROMPT');
    expect(installOptionOf({ installed: false, canPrompt: false, iphone: true })).toBe('GUIDE');
    expect(installOptionOf({ installed: false, canPrompt: false, iphone: false })).toBe('NONE');
    expect(installOptionOf({ installed: true, canPrompt: true, iphone: true })).toBe('INSTALLED');
  });
});

describe('the notifications', () => {
  it('says the four states of the browser', () => {
    expect(notificationStatusOf('granted')).toBe('ON');
    expect(notificationStatusOf('denied')).toBe('DENIED');
    expect(notificationStatusOf('default')).toBe('OFF');
    expect(notificationStatusOf('unsupported')).toBe('UNSUPPORTED');
  });

  it('is offered while the browser was not asked, unless put off for this visit', () => {
    expect(notificationOfferDue('default', false)).toBe(true);
    expect(notificationOfferDue('default', true)).toBe(false);
    expect(notificationOfferDue('granted', false)).toBe(false);
  });

  it('is shown only when the page is not in use', () => {
    expect(shouldNotify({ visible: true, focused: true })).toBe(false);
    expect(shouldNotify({ visible: true, focused: false })).toBe(true);
    expect(shouldNotify({ visible: false, focused: false })).toBe(true);
  });
});

describe('the look for a new version', () => {
  it('is due after the period, and not before', () => {
    const last = 1_000;
    expect(isLookDue(last, last + LOOK_PERIOD_MS - 1)).toBe(false);
    expect(isLookDue(last, last + LOOK_PERIOD_MS)).toBe(true);
  });

  it('is two hours, as the released app has it', () => {
    expect(LOOK_PERIOD_MS).toBe(7_200_000);
  });
});
