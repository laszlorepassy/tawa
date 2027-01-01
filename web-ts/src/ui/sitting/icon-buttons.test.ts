import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const source = (name: string): string => readFileSync(new URL(name, import.meta.url), 'utf8').replace(/\r/g, '');
const rule = (css: string, selector: string): string => css.split(`\n  ${selector} {`)[1]?.split('}')[0] ?? '';

describe('the small and the secondary buttons', () => {
  // The suite has no DOM, so the style is read.
  it.each([
    ['./TimerQuickSettings.svelte', '.icon'],
    ['../page/TodayCard.svelte', '.pencil'],
    ['../page/TodayCard.svelte', '.more'],
    ['../page/Stepper.svelte', '.step'],
    ['../page/MantraCounter.svelte', '.icon'],
    ['../page/MantraCounter.svelte', '.reset'],
    ['../today/TodayDialog.svelte', 'button'],
    ['../backup/BackupScreen.svelte', '.choices button'],
    ['../history/StatisticsScreen.svelte', '.chip'],
    ['../page/ChangeMalasDialog.svelte', '.day'],
    ['../page/ChangeTimesDialog.svelte', '.day'],
    ['../page/DayCard.svelte', '.change'],
    ['../page/PracticeChart.svelte', '.chip'],
    ['../practice/PracticeEditor.svelte', '.templates-button'],
    ['../practice/ReminderTimes.svelte', '.add'],
    ['../pwa/ReminderDialog.svelte', '.outlined'],
    ['../settings/AboutScreen.svelte', '.look'],
    ['../sitting/SittingDone.svelte', '.outlined'],
    ['../sitting/SittingScreen.svelte', '.outlined'],
    ['../sitting/TimerSetupCard.svelte', '.chip'],
    ['../sitting/UnassignedSittingDialog.svelte', '.choice'],
    ['../start/StartScreen.svelte', '.outlined'],
    ['../start/StartScreen.svelte', '.later'],
    ['../sync/JoinSyncScreen.svelte', '.outlined,\n  .photo'],
    ['../today/TodayRow.svelte', '.quick,\n  .plain'],
  ])('%s has no frame and the corners of the other buttons', (file, selector) => {
    expect(rule(source(file), selector)).toContain('border: 0;');
    expect(rule(source(file), selector)).toContain('border-radius: 8px;');
  });

  it('shows the names of the sitting settings, not only their signs', () => {
    const markup = source('./TimerQuickSettings.svelte');
    expect(markup).toContain('<span>{signalLabel}</span>');
    expect(markup).toContain('<span>{textsLabel}</span>');
  });
});

describe('the buttons with words only', () => {
  it.each([
    ['../backup/BackupScreen.svelte', '.actions button'],
    ['../backup/MarkdownExportDialog.svelte', '.cancel'],
    ['../components/DayPicker.svelte', '.buttons button'],
    ['../page/DayCorrectionDialog.svelte', '.link'],
    ['../page/MalaRecords.svelte', '.link'],
    ['../practice/ConfirmDialog.svelte', 'button'],
    ['../practice/ReminderTimes.svelte', 'button'],
    ['../pwa/Notice.svelte', '.buttons :global(button)'],
    ['../pwa/PermissionDialog.svelte', '.later'],
    ['../pwa/ReminderDialog.svelte', '.text'],
    ['../settings/PwaSettings.svelte', '.action'],
    ['../sitting/SittingScreen.svelte', '.link'],
    ['../sitting/TimerQuickSettings.svelte', '.restore'],
    ['../sitting/UnassignedSittingDialog.svelte', '.text'],
    ['../sync/CodeSheet.svelte', '.text'],
    ['../sync/EnterCodeSheet.svelte', '.text'],
    ['../sync/SyncLogSheet.svelte', '.buttons .text'],
    ['../today/AnswerDialog.svelte', '.start'],
    ['../practice/PracticeList.svelte', '.add'],
  ])('%s shows them on a tinted ground', (file, selector) => {
    const rules = source(file).split(`  ${selector} {`).slice(1).map((part) => part.split('}')[0]);
    expect(rules.some((body) => body?.includes('currentColor 12%'))).toBe(true);
  });
});
