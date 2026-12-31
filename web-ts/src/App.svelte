<script lang="ts">
  // The route switching of TawaApp.kt: which page is shown, and which of them have the navigation.
  // The feature screens are placeholders here: each shows its title only.
  import MainNavigation from './ui/MainNavigation.svelte';
  import MoreScreen from './ui/MoreScreen.svelte';
  import MenuPage from './ui/components/MenuPage.svelte';
  import PageWidth from './ui/components/PageWidth.svelte';
  import Snackbar from './ui/components/Snackbar.svelte';
  import { t } from './ui/i18n.svelte';
  import { back, go, nav } from './ui/nav.svelte';
  import { HOME, SCREEN_LABELS, isUnderMore, type MainScreen, type Route } from './ui/routes';

  const route = $derived(nav.route);
  const MORE: Route = { name: 'more' };
  const select = (screen: MainScreen) => go({ name: 'main', screen });
  const more = () => go(MORE);
</script>

{#if route.name === 'main'}
  <MainNavigation selected={route.screen} onSelect={select} onMore={more}>
    <PageWidth>
      <MenuPage title={t(SCREEN_LABELS[route.screen])} onBack={isUnderMore(route.screen) ? () => back(MORE) : undefined} />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'more'}
  <MainNavigation selected={null} onSelect={select} onMore={more}>
    <PageWidth>
      <MoreScreen hasSync={true} onSelect={select} />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'joinSync'}
  <MainNavigation selected="sync" onSelect={select} onMore={more}>
    <PageWidth>
      <MenuPage title={t('sync_title')} />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'practice'}
  <MainNavigation selected="practices" onSelect={select} onMore={more} swipes={false}>
    <PageWidth>
      <MenuPage title={t('menu_practices')} onBack={() => back(route.from)} />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'freeTimer'}
  <MainNavigation selected="practices" onSelect={select} onMore={more} swipes={false}>
    <PageWidth>
      <MenuPage title={t('timer_open_practice')} onBack={() => back(HOME)} />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'start'}
  <PageWidth>
    <MenuPage title={t('start_title')} onBack={() => back(HOME)} />
  </PageWidth>
{:else if route.name === 'editor'}
  <PageWidth>
    <MenuPage
      title={t(route.practiceId === null ? 'practice_editor_title_create' : 'practice_editor_title_edit')}
      onBack={() => back(route.from)}
    />
  </PageWidth>
{/if}

<Snackbar />
