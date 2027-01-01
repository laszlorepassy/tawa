import { describe, expect, it } from 'vitest';
import { HOME } from '../ui/routes';
import { isOnlyOpenTab, mayUpdateQuietly, onControllerChange, type PageState } from './update-rules';

const away: PageState = { hidden: true, ready: true, route: HOME, subView: false, sitting: false, dialog: false };

describe('a quiet update', () => {
  it('takes over when the app is in the background and nothing is going on', () => {
    expect(mayUpdateQuietly(away)).toBe(true);
    expect(mayUpdateQuietly({ ...away, route: { name: 'practice', practiceId: 1, from: HOME } })).toBe(true);
  });

  it('waits while the page is looked at, or has no data', () => {
    expect(mayUpdateQuietly({ ...away, hidden: false })).toBe(false);
    expect(mayUpdateQuietly({ ...away, ready: false })).toBe(false);
  });

  it('waits for a sitting, a dialog and a view of its own', () => {
    expect(mayUpdateQuietly({ ...away, sitting: true })).toBe(false);
    expect(mayUpdateQuietly({ ...away, dialog: true })).toBe(false);
    expect(mayUpdateQuietly({ ...away, subView: true })).toBe(false);
  });

  it('waits on the pages that hold something not yet saved', () => {
    const held: PageState['route'][] = [
      { name: 'editor', practiceId: null, from: HOME, addsReminder: false },
      { name: 'joinSync' },
      { name: 'main', screen: 'backup' },
      { name: 'main', screen: 'sync' },
    ];
    for (const route of held) expect(mayUpdateQuietly({ ...away, route })).toBe(false);
  });
});

describe('a takeover by a second tab', () => {
  // Bug: a tab opened while another was open took the waiting version at once, and the first tab reloaded.
  it('is allowed only when this is the one open tab of the app', () => {
    expect(isOnlyOpenTab(1)).toBe(true);
    expect(isOnlyOpenTab(2)).toBe(false);
    expect(isOnlyOpenTab(3)).toBe(false);
  });
});

describe('a controller change of a tab', () => {
  // Bug: a tab that did not ask (another tab took over) reloaded at once, mid-sitting or with a dialog open.
  it('reloads at once when it asked for the takeover itself, even on a visible page', () => {
    expect(onControllerChange(true, false)).toBe('reload');
  });

  it('reloads when it did not ask, but the page may be reloaded quietly', () => {
    expect(onControllerChange(false, true)).toBe('reload');
  });

  it('waits when it did not ask and the page is in use', () => {
    expect(onControllerChange(false, false)).toBe('wait');
  });
});
