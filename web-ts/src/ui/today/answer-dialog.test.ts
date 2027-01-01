import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const source = (path: string): string => readFileSync(new URL(path, import.meta.url), 'utf8').replace(/\r\n/g, '\n');

describe('the answer of a reminder time', () => {
  const dialog = source('./AnswerDialog.svelte');

  it('has every button in one shape, the note and the minutes too', () => {
    const buttons = dialog.match(/<button[^>]*?class="[^"]*"/g) ?? [];
    expect(buttons.length).toBeGreaterThan(0);
    for (const button of buttons) expect(button).toMatch(/class="choice( filled)?"/);
  });

  it('offers more practice once done, only today, on the page of the practice', () => {
    expect(dialog).toContain("const again = $derived(done && !isPastDay);");
    expect(source('./TodayScreen.svelte')).toMatch(/choice === 'more'[\s\S]{0,200}open\(target\.practiceId\)/);
  });
});

describe('the dot of a reminder row', () => {
  it('opens the practice as its name does', () => {
    expect(source('./TodayRow.svelte')).toMatch(/class="dot-link"[^>]*onclick=\{onOpen\}/);
  });
});
