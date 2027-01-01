import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const source = (name: string): string => readFileSync(new URL(name, import.meta.url), 'utf8');
const rule = (css: string, selector: string): string => css.split(`\n  ${selector} {`)[1]?.split('}')[0] ?? '';

describe('the permission dialog', () => {
  // The suite has no DOM, so the style is read: without this the buttons cannot be clicked or hovered.
  it('takes the pointer back from the stack of the notes around it', () => {
    expect(rule(source('./PwaNotices.svelte'), '.stack')).toContain('pointer-events: none');
    expect(rule(source('./PermissionDialog.svelte'), '.permission')).toContain('pointer-events: auto');
  });

  it('tells a refused storage in the same dialog, not in a note at the bottom', () => {
    const branch = source('./PwaNotices.svelte').split("persistNotice.kind === 'REFUSED'}")[1]?.split('{:else if')[0] ?? '';
    expect(branch).toContain('<PermissionDialog');
    expect(branch).not.toContain('<Notice');
  });

  it('offers the installation in the covering dialog too', () => {
    const page = source('./PwaNotices.svelte');
    const install = page.slice(page.indexOf('{#if installAsk()'), page.indexOf('{:else if comeBack.shown}'));
    const offer = page.slice(page.indexOf("{:else if installNotice() === 'PROMPT'}"), page.indexOf('{/if}\n</div>'.replace('\n', page.includes('\r') ? '\r\n' : '\n')));
    for (const part of [install, offer]) {
      expect(part).toContain('<PermissionDialog');
      expect(part).not.toContain('<Notice');
    }
  });
});
