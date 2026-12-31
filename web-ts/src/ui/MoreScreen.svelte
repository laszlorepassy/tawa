<script lang="ts">
  import MenuPage from './components/MenuPage.svelte';
  import SettingsNavigationRow from './components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from './components/SettingsRowDivider.svelte';
  import { t } from './i18n.svelte';
  import { SCREEN_ICONS } from './screens';
  import { MAIN_SCREENS, SCREEN_LABELS, isUnderMore, type MainScreen } from './routes';

  // The page "More": the way to the screens that are not in the bar, and to where the app can be thanked for.
  let { hasSync, onSelect }: { hasSync: boolean; onSelect: (screen: MainScreen) => void } = $props();

  // COOKIE_URL of AboutScreen.kt.
  const COOKIE_URL = 'https://paypal.me/repassyl';
  const screens = $derived(MAIN_SCREENS.filter((screen) => isUnderMore(screen) && (hasSync || screen !== 'sync')));
</script>

<MenuPage title={t('menu_more')}>
  {#each screens as screen, index (screen)}
    {#if screen === 'about'}
      <SettingsNavigationRow title={t('about_cookie')} href={COOKIE_URL} icon="Cookie" />
      <SettingsRowDivider />
    {/if}
    <SettingsNavigationRow title={t(SCREEN_LABELS[screen])} onclick={() => onSelect(screen)} icon={SCREEN_ICONS[screen]} />
    {#if index < screens.length - 1}<SettingsRowDivider />{/if}
  {/each}
</MenuPage>
