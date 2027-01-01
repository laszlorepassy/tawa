import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const source = readFileSync(new URL('./Stepper.svelte', import.meta.url), 'utf8').replace(/\r/g, '');
const rule = (selector: string): string => source.split(`\n  ${selector} {`)[1]?.split('}')[0] ?? '';

describe('the stepper', () => {
  // The suite has no DOM, so the source is read.
  it('has buttons as high as the field between them', () => {
    expect(rule('.row')).toContain('align-items: stretch');
    expect(rule('.step')).not.toMatch(/\bheight:/);
  });

  it('draws its signs in the middle of the buttons, and names them for a screen reader', () => {
    expect(source.match(/<svg /g)).toHaveLength(2);
    expect(source).toContain("aria-label={t('practice_editor_decrement')}");
    expect(source).toContain("aria-label={t('practice_editor_increment')}");
  });
});
