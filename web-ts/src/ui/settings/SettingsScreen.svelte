<script lang="ts">
  import MenuPage from '../components/MenuPage.svelte';
  import SectionHeader from '../components/SectionHeader.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import { language, t, type TextKey } from '../i18n.svelte';
  import type { MainScreen } from '../routes';
  import { playSound } from '../sitting/sitting-sound';
  import { EVERY_MINUTES, type GongSound, type IntervalGong, type SittingSignal, type SittingText } from '../sitting/sitting-types';
  import { TEXT_SIZE_STEPS } from '../theme';
  import { weeklyBackupOn, setWeeklyBackupOn } from '../backup/weekly-download.svelte';
  import PwaSettings from './PwaSettings.svelte';
  import {
    COME_BACK_CHOICES,
    LANGUAGE_CHOICES,
    MAX_WORDING_LENGTH,
    THEME_CHOICES,
    comeBackDays,
    languageChoice,
    ownWording,
    sittingChoices,
    setComeBackDays,
    setIntervalGong,
    setLanguageChoice,
    setOwnWording,
    setSignal,
    setSound,
    setTextShown,
    setTextSizeChoice,
    setThemeChoice,
    textSizeChoice,
    themeChoice,
    wordingPreview,
    type LanguageChoice,
  } from './settings-store';
  import type { ThemeChoice } from '../theme';

  // The Settings screen: the general choices, the backup and the about page, then how a sitting is signalled and
  // what it shows. Every choice is saved when it is changed; the sittings read them when they start.
  let { onBack, onSelect }: { onBack: () => void; onSelect: (screen: MainScreen) => void } = $props();

  let languageValue = $state<LanguageChoice>(languageChoice());
  let themeValue = $state<ThemeChoice>(themeChoice());
  let textSize = $state(textSizeChoice());
  let comeBack = $state(comeBackDays());
  let weekly = $state(weeklyBackupOn());
  let setup = $state(sittingChoices());

  const LANGUAGE_LABEL: Record<LanguageChoice, TextKey> = {
    SYSTEM: 'settings_language_system',
    ENGLISH: 'settings_language_english',
    HUNGARIAN: 'settings_language_hungarian',
  };
  const THEME_LABEL: Record<'light' | 'dark' | 'system', TextKey> = {
    system: 'settings_theme_system',
    light: 'settings_theme_light',
    dark: 'settings_theme_dark',
  };
  const SIGNAL_LABEL: Record<SittingSignal, TextKey> = {
    CHIME: 'settings_sitting_signal_chime',
    VIBRATION: 'settings_sitting_signal_vibration',
    CHIME_AND_VIBRATION: 'settings_sitting_signal_both',
  };
  const SOUND_LABEL: Record<GongSound, TextKey> = {
    SMALL_BOWL: 'gong_sound_small_bowl',
    LARGE_BOWL: 'gong_sound_large_bowl',
    GONG: 'gong_sound_gong',
    TEMPLE_BELL: 'gong_sound_temple_bell',
    TINGSHA: 'gong_sound_tingsha',
  };
  const SOUNDS: GongSound[] = ['SMALL_BOWL', 'LARGE_BOWL', 'GONG', 'TEMPLE_BELL', 'TINGSHA'];
  const SIGNALS: SittingSignal[] = ['CHIME', 'VIBRATION', 'CHIME_AND_VIBRATION'];
  const INTERVALS: IntervalGong[] = ['OFF', 'HALFWAY', 'EVERY_5', 'EVERY_10', 'EVERY_15', 'EVERY_20', 'EVERY_30', 'EVERY_60'];

  const intervalLabel = (interval: IntervalGong): string => {
    if (interval === 'OFF') return t('settings_off');
    if (interval === 'HALFWAY') return t('settings_sitting_interval_halfway');
    return t('settings_sitting_interval_every', EVERY_MINUTES[interval] ?? 0);
  };
  const comeBackLabel = (days: number | null): string =>
    days === null ? t('settings_come_back_off') : t('settings_come_back_after', days);
  const percent = (value: number): string => new Intl.NumberFormat(language(), { style: 'percent' }).format(value / 100);

  const onLanguage = (value: string) => {
    languageValue = value as LanguageChoice;
    setLanguageChoice(languageValue);
  };
  const onTheme = (value: string) => {
    themeValue = value === 'light' || value === 'dark' ? value : null;
    setThemeChoice(themeValue);
  };
  const onTextSize = (value: string) => {
    textSize = Number(value);
    setTextSizeChoice(textSize);
  };
  const onComeBack = (value: string) => {
    comeBack = value === '' ? null : Number(value);
    setComeBackDays(comeBack);
  };
  const onWeekly = (on: boolean) => {
    setWeeklyBackupOn(on);
    weekly = on;
  };

  const onSignal = (value: string) => {
    setup = { ...setup, signal: value as SittingSignal };
    setSignal(setup.signal);
  };
  const onSound = (moment: 'START' | 'END', value: string) => {
    const sound = value as GongSound;
    setup = moment === 'START' ? { ...setup, startSound: sound } : { ...setup, endSound: sound };
    setSound(moment, sound);
    playSound(sound);
  };
  const onInterval = (value: string) => {
    setup = { ...setup, intervalGong: value as IntervalGong };
    setIntervalGong(setup.intervalGong);
  };
  const onShown = (text: SittingText, shown: boolean) => {
    setup = text === 'OPENING' ? { ...setup, opening: shown } : { ...setup, dedication: shown };
    setTextShown(text, shown);
  };

  // The wording of the refuge and the dedication: a dialog with the text, and the traditional one to go back to.
  const TRADITIONAL: Record<SittingText, TextKey> = { OPENING: 'sitting_opening_default', DEDICATION: 'sitting_dedication_default' };
  const WORDING_TITLE: Record<SittingText, TextKey> = { OPENING: 'settings_opening_text', DEDICATION: 'settings_dedication_text' };
  const TEXT_TITLE: Record<SittingText, TextKey> = { OPENING: 'settings_opening', DEDICATION: 'settings_dedication' };
  const TEXT_SUPPORT: Record<SittingText, TextKey> = {
    OPENING: 'settings_opening_supporting',
    DEDICATION: 'settings_dedication_supporting',
  };

  let wordings = $state<Record<SittingText, string | null>>({ OPENING: ownWording('OPENING'), DEDICATION: ownWording('DEDICATION') });
  let editing = $state<SittingText | null>(null);
  let draft = $state('');
  let editor: HTMLDialogElement;

  const traditional = (text: SittingText): string => t(TRADITIONAL[text]);
  const shownText = (text: SittingText): string => wordingPreview(wordings[text] ?? traditional(text));

  const openEditor = (text: SittingText) => {
    editing = text;
    draft = wordings[text] ?? traditional(text);
    editor.showModal();
  };
  const closeEditor = () => {
    editor.close();
    editing = null;
  };
  const saveWording = () => {
    if (editing === null) return;
    const text = editing;
    setOwnWording(text, draft.slice(0, MAX_WORDING_LENGTH), traditional(text));
    wordings = { ...wordings, [text]: ownWording(text) };
    closeEditor();
  };

  const anyShown = $derived(setup.opening || setup.dedication);
  const TEXTS: SittingText[] = ['OPENING', 'DEDICATION'];
</script>

<MenuPage title={t('menu_settings')} {onBack}>
  <div class="content">
    <SectionHeader title={t('settings_general_section_title')} />
    <label class="row">
      <span class="name">{t('settings_language')}</span>
      <select value={languageValue} onchange={(event) => onLanguage(event.currentTarget.value)}>
        {#each LANGUAGE_CHOICES as choice (choice)}
          <option value={choice}>{t(LANGUAGE_LABEL[choice])}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />
    <label class="row">
      <span class="name">{t('settings_theme')}</span>
      <select value={themeValue ?? 'system'} onchange={(event) => onTheme(event.currentTarget.value)}>
        {#each THEME_CHOICES as choice (choice ?? 'system')}
          <option value={choice ?? 'system'}>{t(THEME_LABEL[choice ?? 'system'])}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />
    <label class="row">
      <span class="name">{t('settings_text_size')}</span>
      <select value={String(textSize)} onchange={(event) => onTextSize(event.currentTarget.value)}>
        {#each TEXT_SIZE_STEPS as step (step)}
          <option value={String(step)}>{percent(step)}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />
    <label class="row">
      <span class="name">
        {t('settings_come_back')}
      </span>
      <select value={comeBack === null ? '' : String(comeBack)} onchange={(event) => onComeBack(event.currentTarget.value)}>
        {#each COME_BACK_CHOICES as choice (choice ?? 'off')}
          <option value={choice === null ? '' : String(choice)}>{comeBackLabel(choice)}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('export_title')} subtitle={t('portability_export_supporting')} onclick={() => onSelect('backup')} />
    <SettingsRowDivider />
    <label class="row">
      <span class="name">{t('web_weekly_title')}</span>
      <input type="checkbox" checked={weekly} onchange={(event) => onWeekly(event.currentTarget.checked)} />
    </label>
    <SettingsRowDivider />
    <PwaSettings />

    <SectionHeader title={t('web_settings_sitting_title')} />
    <label class="row">
      <span class="name">{t('settings_sitting_signal')}</span>
      <select value={setup.signal} onchange={(event) => onSignal(event.currentTarget.value)}>
        {#each SIGNALS as signal (signal)}
          <option value={signal}>{t(SIGNAL_LABEL[signal])}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />
    <label class="row">
      <span class="name">{t('settings_sitting_sound_start')}</span>
      <select value={setup.startSound} onchange={(event) => onSound('START', event.currentTarget.value)}>
        {#each SOUNDS as sound (sound)}
          <option value={sound}>{t(SOUND_LABEL[sound])}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />
    <label class="row">
      <span class="name">{t('settings_sitting_sound_end')}</span>
      <select value={setup.endSound} onchange={(event) => onSound('END', event.currentTarget.value)}>
        {#each SOUNDS as sound (sound)}
          <option value={sound}>{t(SOUND_LABEL[sound])}</option>
        {/each}
      </select>
    </label>
    <p class="note">{t('settings_sitting_sound_hint')}</p>
    <SettingsRowDivider />
    <label class="row">
      <span class="name">{t('settings_sitting_interval')}</span>
      <select value={setup.intervalGong} onchange={(event) => onInterval(event.currentTarget.value)}>
        {#each INTERVALS as interval (interval)}
          <option value={interval}>{intervalLabel(interval)}</option>
        {/each}
      </select>
    </label>
    <SettingsRowDivider />

    {#if anyShown}<p class="note">{t('sitting_settings_common_wording')}</p>{/if}
    {#each TEXTS as text (text)}
      <label class="row toggle">
        <span class="name">
          {t(TEXT_TITLE[text])}
          <span class="support">{t(TEXT_SUPPORT[text])}</span>
        </span>
        <input type="checkbox" checked={text === 'OPENING' ? setup.opening : setup.dedication} onchange={(event) => onShown(text, event.currentTarget.checked)} />
      </label>
      <SettingsRowDivider />
      {#if text === 'OPENING' ? setup.opening : setup.dedication}
        <button type="button" class="wording" onclick={() => openEditor(text)}>
          <span class="name">{t(WORDING_TITLE[text])}</span>
          <span class="support preview">{shownText(text)}</span>
        </button>
        <SettingsRowDivider />
      {/if}
    {/each}
  </div>
</MenuPage>

<dialog bind:this={editor} class="wording-dialog" aria-labelledby="wording-title" onclose={() => (editing = null)}>
  <h2 id="wording-title" class="dialog-title">{editing ? t(WORDING_TITLE[editing]) : ''}</h2>
  <textarea bind:value={draft} rows="6" maxlength={MAX_WORDING_LENGTH} autocapitalize="sentences"></textarea>
  <div class="dialog-buttons">
    <button type="button" class="text-button" disabled={editing === null || draft === traditional(editing)} onclick={() => editing && (draft = traditional(editing))}>
      {t('settings_text_restore')}
    </button>
    <span class="spacer"></span>
    <button type="button" class="text-button" onclick={closeEditor}>{t('action_cancel')}</button>
    <button type="button" class="filled" onclick={saveWording}>{t('mala_count_save')}</button>
  </div>
</dialog>

<style>
  .content {
    display: flex;
    flex-direction: column;
    padding-bottom: var(--space-xl);
  }

  .row,
  .wording {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-md);
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-settings-row);
    padding: var(--space-md) var(--space-lg);
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    text-align: start;
  }

  .name {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .support {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  .preview {
    white-space: pre-line;
  }

  .note {
    margin: 0;
    padding: var(--space-sm) var(--space-lg);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  select {
    max-width: 55%;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-sm);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface);
    color: var(--on-surface);
    font: inherit;
  }

  input[type='checkbox'] {
    flex: none;
    width: 1.5rem;
    height: 1.5rem;
    margin: 0;
    accent-color: var(--primary);
  }

  .wording {
    cursor: pointer;
  }

  .wording-dialog {
    box-sizing: border-box;
    width: min(92vw, 36rem);
    padding: var(--space-xl);
    border: 0;
    border-radius: 28px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .wording-dialog::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .dialog-title {
    margin: 0 0 var(--space-md);
    font-size: var(--type-headline-small);
    font-weight: 400;
  }

  textarea {
    box-sizing: border-box;
    width: 100%;
    padding: var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface);
    color: var(--on-surface);
    font: inherit;
    resize: vertical;
  }

  .dialog-buttons {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    margin-top: var(--space-lg);
  }

  .spacer {
    flex: 1;
  }

  .dialog-buttons button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 999px;
    font: inherit;
    cursor: pointer;
  }

  .dialog-buttons button:disabled {
    opacity: 0.5;
    cursor: default;
  }

  .text-button {
    background: none;
    color: var(--primary);
  }

  .filled {
    background: var(--primary);
    color: var(--on-primary);
  }
</style>
