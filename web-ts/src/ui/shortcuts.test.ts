import { readFileSync } from 'node:fs';
import { describe, expect, test } from 'vitest';
import { readShortcutAddress, SHORTCUT_ROUTES, shortcutRoute } from './shortcuts';
import { HOME, TODAY } from './routes';

const manifest = JSON.parse(
  readFileSync(new URL('../../public/manifest.webmanifest', import.meta.url), 'utf8'),
) as { shortcuts?: { name: string; short_name?: string; url: string }[] };

describe('shortcutRoute', () => {
  test('opens the practice list, the reminders and a new practice', () => {
    expect(shortcutRoute('practices')).toEqual(HOME);
    expect(shortcutRoute('reminders')).toEqual(TODAY);
    expect(shortcutRoute('new-practice')).toEqual({ name: 'editor', practiceId: null, from: HOME, addsReminder: false });
  });

  test('no route for an unknown or missing name', () => {
    expect(shortcutRoute('backup')).toBeNull();
    expect(shortcutRoute('')).toBeNull();
    expect(shortcutRoute(null)).toBeNull();
  });
});

describe('readShortcutAddress', () => {
  test('reads the route and takes the parameter off the address', () => {
    expect(readShortcutAddress('https://tawa.example/?shortcut=reminders')).toEqual({
      route: TODAY,
      href: 'https://tawa.example/',
    });
  });

  test('keeps the other parameters and the hash', () => {
    expect(readShortcutAddress('https://tawa.example/?x=1&shortcut=practices&y=2#top')).toEqual({
      route: HOME,
      href: 'https://tawa.example/?x=1&y=2#top',
    });
  });

  test('an unknown name is taken off too, with no route', () => {
    expect(readShortcutAddress('https://tawa.example/?shortcut=nope')).toEqual({
      route: null,
      href: 'https://tawa.example/',
    });
  });

  test('no shortcut parameter, no reading', () => {
    expect(readShortcutAddress('https://tawa.example/?x=1')).toBeNull();
    expect(readShortcutAddress('https://tawa.example/')).toBeNull();
  });
});

describe('the manifest shortcuts', () => {
  const shortcuts = manifest.shortcuts ?? [];

  test('there are the three shortcuts, each with a name', () => {
    expect(shortcuts.map((s) => s.name)).toHaveLength(3);
    for (const s of shortcuts) expect(s.name.length).toBeGreaterThan(0);
  });

  test('every shortcut address is one of the app addresses the page opens', () => {
    const names = shortcuts.map((s) => new URL(s.url, 'https://tawa.example/app/manifest.webmanifest'));
    for (const url of names) {
      expect(url.pathname).toBe('/app/');
      const read = readShortcutAddress(url.href);
      expect(read?.route).not.toBeNull();
    }
    expect(new Set(names.map((u) => u.searchParams.get('shortcut')))).toEqual(new Set(SHORTCUT_ROUTES.keys()));
  });
});
