<script lang="ts">
  import MenuPage from '../components/MenuPage.svelte';
  import SectionHeader from '../components/SectionHeader.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import { language, t, type TextKey } from '../i18n.svelte';
  import type { MainScreen } from '../routes';
  import { TEXT_SIZE_STEPS } from '../theme';
  import { weeklyBackupOn, setWeeklyBackupOn } from '../backup/weekly-download.svelte';
  import PwaSettings from './PwaSettings.svelte';
  import {
    COME_BACK_CHOICES,
    LANGUAGE_CHOICES,
    THEME_CHOICES,
    comeBackDays,
    languageChoice,
    setComeBackDays,
    setLanguageChoice,
    setTextSizeChoice,
    setThemeChoice,
    textSizeChoice,
    themeChoice,
    type LanguageChoice,
  } from './settings-store';
  import type { ThemeChoice } from '../theme';

  // The Settings screen: the general choices, the backup and the app's own rows. Every choice is saved when it is
  // changed. How a sitting is signalled and what it shows is set at its timer, practice by practice.
  let { onBack, onSelect }: { onBack: () => void; onSelect: (screen: MainScreen) => void } = $props();

  let languageValue = $state<LanguageChoice>(languageChoice());
  let themeValue = $state<ThemeChoice>(themeChoice());
  let textSize = $state(textSizeChoice());
  let comeBack = $state(comeBackDays());
  let weekly = $state(weeklyBackupOn());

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
  </div>
</MenuPage>

<style>
  .content {
    display: flex;
    flex-direction: column;
    padding-bottom: var(--space-xl);
  }

  .row {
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

  select {
    flex: none;
    width: min(15rem, 60%);
    text-overflow: ellipsis;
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
</style>
