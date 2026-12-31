<script lang="ts">
  import { lookForUpdate, takeUpdate } from '../../pwa/updates.svelte';
  import MenuPage from '../components/MenuPage.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import { language, t, type TextKey } from '../i18n.svelte';
  import { showMessage } from '../snackbar.svelte';

  // The about page (AboutScreen.kt): the version, where the source is, where to write, the licences, the prayers, the
  // website in the language of the page, and the author.
  let { onBack }: { onBack: () => void } = $props();

  const REPOSITORY_URL = 'https://github.com/laszlorepassy/tawa';
  const FEEDBACK_URL = `${REPOSITORY_URL}/issues/new/choose`;
  const PRAYER_URL = 'https://lamalenateachings.com/drukpa-kargyu-lineage-prayer/';
  const WEBSITE_HU = 'https://repassylaszlo.hu/tawa/';
  const WEBSITE_EN = 'https://repassylaszlo.hu/en/tawa/';
  const website = $derived(language() === 'hu' ? WEBSITE_HU : WEBSITE_EN);
  // The version and the commit: a tap opens the commit, a right click or a long press copies the line.
  const versionLine = __BUILD_COMMIT__ ? `${__BUILD_VERSION__} · ${__BUILD_COMMIT__}` : __BUILD_VERSION__;
  const copyVersion = async (event: Event) => {
    event.preventDefault();
    try {
      await navigator.clipboard.writeText(versionLine);
      showMessage(t('about_version_copied'));
    } catch {
      showMessage(t('web_sync_copy_failed'));
    }
  };

  // Only the published page has a worker that can find a new version.
  const canLook = import.meta.env.PROD && 'serviceWorker' in navigator;
  let looking = $state(false);
  let found = $state<'LATEST' | 'NEWER' | 'FAILED' | null>(null);
  const FOUND_TEXT: Record<'LATEST' | 'NEWER' | 'FAILED', TextKey> = {
    LATEST: 'update_now_latest',
    NEWER: 'update_now_newer',
    FAILED: 'update_now_failed',
  };
  const look = async () => {
    looking = true;
    found = null;
    found = await lookForUpdate();
    looking = false;
  };

  const strip = (url: string): string => url.replace(/^https:\/\//, '');
</script>

<MenuPage title={t('menu_about')} {onBack}>
  <div class="content">
    <a
      class="fact version"
      href={__BUILD_COMMIT__ ? `${REPOSITORY_URL}/commit/${__BUILD_COMMIT__}` : REPOSITORY_URL}
      target="_blank"
      rel="noreferrer"
      title={`${t('about_version_open')} · ${t('about_version_copy')}`}
      oncontextmenu={copyVersion}
    >
      <span class="label">{t('about_version')}</span>
      <span class="value mono">{versionLine}</span>
    </a>
    {#if canLook}
      <div class="update">
        <button type="button" class="look" disabled={looking} onclick={look}>{t(looking ? 'update_now_looking' : 'update_now')}</button>
        {#if found}<p role="status">{t(FOUND_TEXT[found])}</p>{/if}
        {#if found === 'NEWER'}<button type="button" class="look" onclick={takeUpdate}>{t('update_banner_install')}</button>{/if}
      </div>
    {/if}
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

  .version {
    color: inherit;
    text-decoration: none;
  }

  .update {
    display: grid;
    justify-items: start;
    gap: var(--space-xs);
    padding: var(--space-sm) var(--space-lg);
  }

  .update p {
    margin: 0;
    font-size: var(--type-body-medium);
  }

  .look {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 1px solid var(--outline);
    border-radius: 999px;
    background: none;
    color: var(--primary);
    font: inherit;
    cursor: pointer;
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
