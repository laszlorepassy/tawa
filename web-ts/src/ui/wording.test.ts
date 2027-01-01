import { describe, expect, it } from 'vitest';
import texts from '../texts.json';

const hu = texts.hu as Record<string, unknown>;
const en = texts.en as Record<string, unknown>;
const using = (all: Record<string, unknown>, word: RegExp): string[] =>
  Object.keys(all).filter((key) => word.test(String(all[key])));

describe('one name for one thing', () => {
  it('calls restoring a backup the same on the start screen and on the backup page', () => {
    expect(hu.portability_import_action).toBe(hu.start_restore);
    expect(en.portability_import_action).toBe(en.start_restore);
  });

  // Exporting stays only for the Markdown table, which cannot be restored from.
  it.each([
    [hu, /import|adatok export|közvetítő|appnál|appot| mala /i],
    [en, /\bimport|export data|sync relay/i],
  ])('does not use the other names', (all, word) => {
    expect(using(all as Record<string, unknown>, word)).toEqual([]);
  });
});
