import { describe, expect, it } from 'vitest';
import { buildServiceWorker, cacheNameOf, precacheList } from './precache';

describe('the cache name', () => {
  it('is the tawa- prefix of the first twelve digits', () => {
    expect(cacheNameOf('0123456789abcdef')).toBe('tawa-0123456789ab');
  });
});

describe('the list of kept files', () => {
  it('keeps the page as its folder, sorted, without the worker and the source maps', () => {
    expect(
      precacheList(['sw.js', 'index.html', 'assets/index-a1.js', 'assets/index-a1.js.map', 'icons/icon-192.png', 'manifest.webmanifest']),
    ).toEqual(['./', 'assets/index-a1.js', 'icons/icon-192.png', 'manifest.webmanifest']);
  });
});

describe('the built worker', () => {
  const template = "const CACHE = '__TAWA_CACHE__';\nconst FILES = __TAWA_FILES__;\n";

  it('has the cache name and the list in place of the markers', () => {
    const built = buildServiceWorker(template, ['index.html', 'assets/a.js'], 'fedcba9876543210');
    expect(built).toContain("const CACHE = 'tawa-fedcba987654';");
    expect(built).toContain('const FILES = [\n  "./",\n  "assets/a.js"\n];');
    expect(built).not.toContain('__TAWA');
  });

  it('keeps special characters of the file names as they are', () => {
    const built = buildServiceWorker(template, ['a$&b.js'], '00');
    expect(built).toContain('"a$&b.js"');
  });

  it('refuses a template without its markers', () => {
    expect(() => buildServiceWorker('no markers', [], '00')).toThrow();
  });
});
