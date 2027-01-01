import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const source = (path: string): string => readFileSync(new URL(path, import.meta.url), 'utf8').replace(/\r\n/g, '\n');

describe('what can be selected', () => {
  const theme = source('./theme.css');

  it('is nothing of the app by itself, so that a tap does not select a word', () => {
    expect(theme).toMatch(/body \{\n  -webkit-user-select: none;\n  user-select: none;\n\}/);
  });

  it('is what is typed and what is marked to be copied', () => {
    expect(theme).toMatch(/input,\ntextarea,\n\.selectable \{\n  -webkit-user-select: text;\n  user-select: text;\n\}/);
  });

  it.each([
    './page/DayCard.svelte',
    './page/NotesView.svelte',
    './page/PracticePage.svelte',
    './today/AnswerDialog.svelte',
    './sync/SyncLogSheet.svelte',
  ])('keeps the written words of %s to be copied', (path) => {
    expect(source(path)).toMatch(/class="[^"]*selectable/);
  });
});
