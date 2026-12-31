<script lang="ts">
  // The route switching of TawaApp.kt: which page is shown, and which of them have the navigation.
  // The feature screens are placeholders here, except the practice list, the practice editor and the sitting timer.
  import MainNavigation from './ui/MainNavigation.svelte';
  import MoreScreen from './ui/MoreScreen.svelte';
  import MenuPage from './ui/components/MenuPage.svelte';
  import PageWidth from './ui/components/PageWidth.svelte';
  import Snackbar from './ui/components/Snackbar.svelte';
  import PracticePage from './ui/page/PracticePage.svelte';
  import PracticeEditor from './ui/practice/PracticeEditor.svelte';
  import PracticeList from './ui/practice/PracticeList.svelte';
  import SittingScreen from './ui/sitting/SittingScreen.svelte';
  import FreeTimerPage from './ui/sitting/FreeTimerPage.svelte';
  import { restoreSitting, sittingView, startPracticeSitting } from './ui/sitting/sitting.svelte';
  import StatisticsScreen from './ui/history/StatisticsScreen.svelte';
  import TodayScreen from './ui/today/TodayScreen.svelte';
  import { dbStatus } from './data/app-db.svelte';
  import { t } from './ui/i18n.svelte';
  import { back, go, nav } from './ui/nav.svelte';
  import { HOME, SCREEN_LABELS, isUnderMore, type MainScreen, type Route } from './ui/routes';
  import { untrack } from 'svelte';

  const route = $derived(nav.route);
  const MORE: Route = { name: 'more' };
  const select = (screen: MainScreen) => go({ name: 'main', screen });
  const more = () => go(MORE);

  // A sitting that was running when the page went away goes on, once the data is open (it is recorded from there).
  $effect(() => {
    if (dbStatus() === 'ready') untrack(restoreSitting);
  });
</script>

{#if dbStatus() === 'opening'}
  <!-- The data is being opened: nothing of the pages is shown yet, so that no screen reads an empty database. -->
  <div class="state" aria-busy="true">
    <progress></progress>
  </div>
{:else if dbStatus() === 'taken'}
  <div class="state">
    <p role="alert">{t('web_other_tab')}</p>
  </div>
{:else if dbStatus() === 'failed'}
  <div class="state">
    <p role="alert">{t('web_database_failed')}</p>
  </div>
{:else if sittingView.active}
  <!-- A sitting covers the page: it runs, or its end is on the screen. The page under it stays where it is. -->
  <SittingScreen />
{:else if route.name === 'main' && route.screen === 'practices'}
  <MainNavigation selected="practices" onSelect={select} onMore={more}>
    <PageWidth>
      <PracticeList />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'main' && route.screen === 'reminders'}
  <MainNavigation selected="reminders" onSelect={select} onMore={more}>
    <PageWidth>
      <TodayScreen />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'main' && route.screen === 'statistics'}
  <MainNavigation selected="statistics" onSelect={select} onMore={more}>
    <PageWidth>
      <StatisticsScreen />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'main'}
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
  {#key route}
    <MainNavigation selected="practices" onSelect={select} onMore={more} swipes={false}>
      <PageWidth>
        <PracticePage practiceId={route.practiceId} from={route.from} onBeginSitting={(id) => void startPracticeSitting(id)} />
      </PageWidth>
    </MainNavigation>
  {/key}
{:else if route.name === 'freeTimer'}
  <MainNavigation selected="practices" onSelect={select} onMore={more} swipes={false}>
    <PageWidth>
      <FreeTimerPage onBack={() => back(HOME)} />
    </PageWidth>
  </MainNavigation>
{:else if route.name === 'start'}
  <PageWidth>
    <MenuPage title={t('start_title')} onBack={() => back(HOME)} />
  </PageWidth>
{:else if route.name === 'editor'}
  {#key route}
    <PageWidth>
      <PracticeEditor practiceId={route.practiceId} from={route.from} addsReminder={route.addsReminder} />
    </PageWidth>
  {/key}
{/if}

<Snackbar />

<style>
  .state {
    display: grid;
    place-items: center;
    min-height: 100dvh;
    padding: var(--space-lg);
    box-sizing: border-box;
    background: var(--background);
    color: var(--on-surface);
    text-align: center;
  }

  .state p {
    max-width: 28rem;
    margin: 0;
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .state progress {
    width: 2.5rem;
  }
</style>
