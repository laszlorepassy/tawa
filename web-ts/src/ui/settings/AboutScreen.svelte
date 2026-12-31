<script lang="ts">
  import MenuPage from '../components/MenuPage.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import { language, t } from '../i18n.svelte';

  // The about page (AboutScreen.kt): the version, where the source is, where to write, the licences, the prayers, the
  // website in the language of the page, and the author.
  let { onBack }: { onBack: () => void } = $props();

  const REPOSITORY_URL = 'https://github.com/laszlorepassy/tawa';
  const FEEDBACK_URL = `${REPOSITORY_URL}/issues/new/choose`;
  const PRAYER_URL = 'https://lamalenateachings.com/drukpa-kargyu-lineage-prayer/';
  const WEBSITE_HU = 'https://repassylaszlo.hu/tawa/';
  const WEBSITE_EN = 'https://repassylaszlo.hu/en/tawa/';
  const website = $derived(language() === 'hu' ? WEBSITE_HU : WEBSITE_EN);
  const strip = (url: string): string => url.replace(/^https:\/\//, '');
</script>

<MenuPage title={t('menu_about')} {onBack}>
  <div class="content">
    <div class="fact">
      <span class="label">{t('about_version')}</span>
      <span class="value mono">{__BUILD_VERSION__}</span>
    </div>
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_source')} subtitle={strip(REPOSITORY_URL)} href={REPOSITORY_URL} />
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_feedback')} subtitle={t('about_feedback_supporting')} href={FEEDBACK_URL} />
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_licences')} subtitle={t('about_licences_supporting')} href={REPOSITORY_URL} />
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_prayers')} href={PRAYER_URL} />
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_website')} subtitle={strip(website)} href={website} />
    <SettingsRowDivider />
    <div class="fact">
      <span class="label">{t('about_author')}</span>
      <span class="value">{t('about_author_name')}</span>
    </div>
  </div>
</MenuPage>

<style>
  .content {
    display: flex;
    flex-direction: column;
    padding-bottom: var(--space-xl);
  }

  .fact {
    display: flex;
    flex-direction: column;
    gap: var(--space-xs);
    padding: var(--space-md) var(--space-lg);
  }

  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .value {
    font-size: var(--type-body-large);
    overflow-wrap: anywhere;
  }

  .mono {
    font-family: ui-monospace, monospace;
    color: var(--on-surface-variant);
  }
</style>
