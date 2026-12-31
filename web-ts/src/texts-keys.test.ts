import { readdirSync, readFileSync, statSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';
import texts from './texts.json';

// Every text key the code names must exist in both languages. Keys built at run time (`practice_color_…`,
// `sitting_text_…`) are not literals, so they are not listed here; the tests of their producers cover them.

const here = dirname(fileURLToPath(import.meta.url));
const KEY = /^[a-z][a-z0-9]*(?:_[a-z0-9]+)+$/;

const sourceFiles = (folder: string): string[] =>
  readdirSync(folder).flatMap((name) => {
    const path = join(folder, name);
    if (statSync(path).isDirectory()) return sourceFiles(path);
    return /\.(ts|svelte)$/.test(name) ? [path] : [];
  });

const files = sourceFiles(here).map((path) => ({
  name: relative(here, path).split('\\').join('/'),
  lines: readFileSync(path, 'utf8').split('\n'),
}));

const quoted = (line: string): string[] =>
  [...line.matchAll(/'([^'\\\n]*)'|"([^"\\\n]*)"|`([^`\\\n]*)`/g)]
    .map((match) => match[1] ?? match[2] ?? match[3] ?? '')
    .filter((text) => KEY.test(text));

// A call of t(…) or plural(…): the quoted keys on the same line are its arguments (ternaries included).
const CALL = /\b(?:t|plural)\(/;

// Snake-case strings in the code that are not text keys: setting names of the backup file, sound and table names.
const NOT_TEXT_KEYS = new Set([
  'update_check', 'update_automatic', 'text_size', 'come_back_after_days', 'mala_log', 'idx_occ_state',
  'large_bowl', 'temple_bell',
]);

const en = texts.en as Record<string, unknown>;
const hu = texts.hu as Record<string, unknown>;

describe('texts.json keys named in the code', () => {
  it('has the same keys in English and Hungarian', () => {
    expect(Object.keys(hu).sort()).toEqual(Object.keys(en).sort());
  });

  it('has every key that a t(…) or plural(…) call names', () => {
    const missing: string[] = [];
    for (const file of files) {
      file.lines.forEach((line, index) => {
        if (!CALL.test(line)) return;
        for (const key of quoted(line)) {
          if (!(key in en) || !(key in hu)) missing.push(`${file.name}:${index + 1} ${key}`);
        }
      });
    }
    expect(missing).toEqual([]);
  });

  it('has every key of a key table in both languages (a key in one language only is listed)', () => {
    // A table of keys (`Record<…, TextKey>`) is checked for a key missing from both by the type checker, since
    // TextKey is the keys of English; this catches the key that is in one language only.
    const oneLanguageOnly: string[] = [];
    for (const file of files) {
      file.lines.forEach((line, index) => {
        for (const key of quoted(line)) {
          if (NOT_TEXT_KEYS.has(key)) continue;
          if ((key in en) !== (key in hu)) oneLanguageOnly.push(`${file.name}:${index + 1} ${key}`);
        }
      });
    }
    expect(oneLanguageOnly).toEqual([]);
  });
});
