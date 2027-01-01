<script lang="ts">
  import { lookForUpdate, takeUpdate } from '../../pwa/updates.svelte';
  import MenuPage from '../components/MenuPage.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import { language, t, type TextKey } from '../i18n.svelte';
  import { showMessage } from '../snackbar.svelte';

  // The about page (AboutScreen.kt): the version, where the source and the licences are, where to write, the prayers, the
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
    <!-- The version, with the look for a newer one at its right. -->
    <div class="versions">
      <a
        class="fact version"
        href={__BUILD_COMMIT__ ? `${REPOSITORY_URL}/commit/${__BUILD_COMMIT__}` : REPOSITORY_URL}
        target="_blank"
        rel="noreferrer"
        title={`${t('about_version_open')} · ${t('about_version_copy')}`}
        oncontextmenu={copyVersion}
      >
        <span class="label">{t('about_version')}</span>
        <span class="value">{versionLine}</span>
      </a>
      {#if canLook}
        <button type="button" class="look" disabled={looking} onclick={look}>{t(looking ? 'update_now_looking' : 'update_now')}</button>
      {/if}
    </div>
    {#if found}
      <div class="update">
        <p role="status">{t(FOUND_TEXT[found])}</p>
        {#if found === 'NEWER'}<button type="button" class="look" onclick={takeUpdate}>{t('update_banner_install')}</button>{/if}
      </div>
    {/if}
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_source')} subtitle={strip(REPOSITORY_URL)} href={REPOSITORY_URL} />
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('about_feedback')} href={FEEDBACK_URL} />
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
    padding: var(--space-md) var(--space-lg);
  }

  .versions {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-md);
    padding-right: var(--space-lg);
  }

  .version {
    min-width: 0;
    color: inherit;
    text-decoration: none;
  }

  .update {
    display: grid;
    justify-items: end;
    gap: var(--space-xs);
    padding: 0 var(--space-lg) var(--space-md);
  }

  .update p {
    margin: 0;
    font-size: var(--type-body-medium);
  }

  .look {
    flex: none;
    min-height: 2rem;
    padding: 0 var(--space-md);
    color: var(--primary);
    font: inherit;
    font-size: var(--type-body-medium);
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  /* As the title and the subtitle of the other rows (SettingsNavigationRow). */
  .label {
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .value {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
    overflow-wrap: anywhere;
  }
</style>
