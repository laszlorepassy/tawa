import { describe, expect, it } from 'vitest';
import { persistBrowserOf, persistHintFor, persistNoticeFor, type PersistState } from './persist-rules';

const base: PersistState = {
  supported: true,
  persisted: false,
  dismissed: false,
  refused: false,
  browser: 'CHROMIUM',
  installed: false,
};

describe('the persistent storage notice', () => {
  it('asks when the storage is not kept and nothing was answered', () => {
    expect(persistNoticeFor(base)).toEqual({ kind: 'ASK', hint: 'CHROMIUM_AUTOMATIC' });
  });

  it('is hidden once the data is kept, whatever else is true', () => {
    expect(persistNoticeFor({ ...base, persisted: true, refused: true })).toEqual({ kind: 'HIDDEN' });
  });

  it('is hidden after the user chose Later, and a refusal of this visit still shows until its OK', () => {
    expect(persistNoticeFor({ ...base, dismissed: true })).toEqual({ kind: 'HIDDEN' });
    expect(persistNoticeFor({ ...base, dismissed: true, refused: true })).toEqual({
      kind: 'REFUSED',
      hint: 'CHROMIUM_AUTOMATIC',
    });
  });

  it('gives the advice only when the browser cannot be asked', () => {
    expect(persistNoticeFor({ ...base, supported: false })).toEqual({ kind: 'UNSUPPORTED' });
    expect(persistNoticeFor({ ...base, supported: false, dismissed: true })).toEqual({ kind: 'HIDDEN' });
  });
});

describe('the hint', () => {
  it('tells an iPhone to add the page to the Home Screen only while it is not there', () => {
    expect(persistHintFor('IOS', false)).toBe('IOS_ADD_TO_HOME_SCREEN');
    expect(persistHintFor('IOS', true)).toBe('NONE');
  });

  it('names Firefox and the other browsers', () => {
    expect(persistHintFor('FIREFOX', false)).toBe('FIREFOX_PROMPT');
    expect(persistHintFor('OTHER', false)).toBe('NONE');
  });
});

describe('the browser family', () => {
  it('reads iPhone, iPad and iPod as iOS, whatever the browser calls itself', () => {
    expect(persistBrowserOf('Mozilla/5.0 (iPhone; CPU iPhone OS 18_2) AppleWebKit/605.1.15 CriOS/120.0 Mobile/15E148 Safari/604.1')).toBe('IOS');
    expect(persistBrowserOf('Mozilla/5.0 (iPad; CPU OS 18_2) FxiOS/130.0')).toBe('IOS');
  });

  it('reads Firefox, Chromium-based browsers and the rest', () => {
    expect(persistBrowserOf('Mozilla/5.0 (X11; Linux x86_64; rv:130.0) Gecko/20100101 Firefox/130.0')).toBe('FIREFOX');
    expect(persistBrowserOf('Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 Chrome/130.0 Safari/537.36 Edg/130.0')).toBe('CHROMIUM');
    expect(persistBrowserOf('Mozilla/5.0 (Macintosh) AppleWebKit/605.1.15 Version/18.0 Safari/605.1.15')).toBe('OTHER');
  });
});
