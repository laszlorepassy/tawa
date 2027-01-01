<script lang="ts">
  // The route switching of TawaApp.kt: which page is shown, and which of them have the navigation.
  // The feature screens are placeholders here, except the practice list, the practice editor and the sitting timer.
  import MainNavigation from './ui/MainNavigation.svelte';
  import MoreScreen from './ui/MoreScreen.svelte';
  import MenuPage from './ui/components/MenuPage.svelte';
  import PageWidth from './ui/components/PageWidth.svelte';
  import Snackbar from './ui/components/Snackbar.svelte';
  import PwaNotices from './ui/pwa/PwaNotices.svelte';
  import PracticePage from './ui/page/PracticePage.svelte';
  import PracticeEditor from './ui/practice/PracticeEditor.svelte';
  import PracticeList from './ui/practice/PracticeList.svelte';
  import SittingScreen from './ui/sitting/SittingScreen.svelte';
  import FreeTimerPage from './ui/sitting/FreeTimerPage.svelte';
  import { restoreSitting, sittingView, startPracticeSitting } from './ui/sitting/sitting.svelte';
  import StatisticsScreen from './ui/history/StatisticsScreen.svelte';
  import TodayScreen from './ui/today/TodayScreen.svelte';
  import SettingsScreen from './ui/settings/SettingsScreen.svelte';
  import AboutScreen from './ui/settings/AboutScreen.svelte';
  import BackupScreen from './ui/backup/BackupScreen.svelte';
  import StartScreen from './ui/start/StartScreen.svelte';
  import { applyAppearance } from './ui/settings/settings-store';
  import { startFolderBackups } from './ui/backup/folder-backup.svelte';
  import { startWeeklyChecks } from './ui/backup/weekly-download.svelte';
  import { startReminders } from './pwa/reminders.svelte';
  import { startSync } from './ui/sync/sync-service.svelte';
  import SyncScreen from './ui/sync/SyncScreen.svelte';
  import JoinSyncScreen from './ui/sync/JoinSyncScreen.svelte';
  import { showStartOn } from './ui/start/welcome';
  import { takeQuietReload } from './pwa/updates.svelte';
  import { dbStatus, retryOpen, useHere } from './data/app-db.svelte';
  import { onSettingsNotSaved } from './data/settings';
  import ReminderQuestion from './ui/pwa/ReminderQuestion.svelte';
  import UnassignedSittingDialog from './ui/sitting/UnassignedSittingDialog.svelte';
  import { showMessage } from './ui/snackbar.svelte';
  import { t } from './ui/i18n.svelte';
  import { back, go, nav, startAt } from './ui/nav.svelte';
  import { takeShortcut } from './ui/shortcuts';
  import { HOME, SCREEN_LABELS, isUnderMore, type MainScreen, type Route } from './ui/routes';
  import { untrack } from 'svelte';

  const route = $derived(nav.route);
  const MORE: Route = { name: 'more' };
  const select = (screen: MainScreen) => go({ name: 'main', screen });
  const more = () => go(MORE);

  // The language, the theme and the text size are applied before the first page is drawn.
  applyAppearance();
  // A setting the browser has no room for is said so, rather than dropped without a word.
  onSettingsNotSaved(() => showMessage(t('web_settings_not_saved')));
  // The start screen is shown at every start, until it is turned off on it or in the settings. A reload by a quiet update
  // is not a start. A shortcut of the icon (ui/shortcuts.ts) opens its page at once, without the start screen.
  const quietReload = takeQuietReload();
  const shortcut = takeShortcut();
  if (shortcut) startAt(shortcut);
  else if (!quietReload && showStartOn()) go({ name: 'start' });

  // A sitting that was running when the page went away goes on, once the data is open (it is recorded from there).
  // The weekly backup is checked then too.
  $effect(() => {
    if (dbStatus() === 'ready')
      untrack(() => {
        restoreSitting();
        startWeeklyChecks();
        startFolderBackups();
        startReminders();
        // The sync runs while the page is visible, so that the pairings made by the released app go on by themselves.
        startSync();
      });
  });
</script>

{#snippet pages()}
  {#if dbStatus() === 'opening'}
    <!-- The data is being opened: nothing of the pages is shown yet, so that no screen reads an empty database. -->
    <div class="state" aria-busy="true">
      <progress></progress>
    </div>
  {:else if dbStatus() === 'moved'}
    <div class="state">
      <p role="alert">{t('web_moved')}</p>
      <p>{t('web_moved_hint')}</p>
      <button type="button" class="retry" onclick={useHere}>{t('web_moved_use_here')}</button>
    </div>
  {:else if dbStatus() === 'taken'}
    <div class="state">
      <p role="alert">{t('web_other_tab')}</p>
      <p>{t('web_database_taken_hint')}</p>
      <button type="button" class="retry" onclick={() => void retryOpen()}>{t('web_retry')}</button>
    </div>
  {:else if dbStatus() === 'failed'}
    <div class="state">
      <p role="alert">{t('web_database_failed')}</p>
      <button type="button" class="retry" onclick={() => void retryOpen()}>{t('web_retry')}</button>
    </div>
  {:else if route.name === 'main' && route.screen === 'settings'}
    <MainNavigation selected={null} onSelect={select} onMore={more}>
      <PageWidth>
        <SettingsScreen onBack={() => back(MORE)} />
      </PageWidth>
    </MainNavigation>
  {:else if route.name === 'main' && route.screen === 'backup'}
    <MainNavigation selected={null} onSelect={select} onMore={more}>
      <PageWidth>
        <BackupScreen onBack={() => back(MORE)} />
      </PageWidth>
    </MainNavigation>
  {:else if route.name === 'main' && route.screen === 'about'}
    <MainNavigation selected={null} onSelect={select} onMore={more}>
      <PageWidth>
        <AboutScreen onBack={() => back(MORE)} />
      </PageWidth>
    </MainNavigation>
  {:else if route.name === 'main' && route.screen === 'sync'}
    <MainNavigation selected={null} onSelect={select} onMore={more}>
      <PageWidth>
        <SyncScreen onBack={() => back(MORE)} />
      </PageWidth>
    </MainNavigation>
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
        <JoinSyncScreen />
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
      <StartScreen
        onCreate={() => go({ name: 'editor', practiceId: null, from: HOME, addsReminder: false })}
        onLater={() => back(HOME)}
        onJoin={() => go({ name: 'joinSync' })}
        onRestore={() => go({ name: 'main', screen: 'backup' })}
        onBack={() => back(HOME)}
      />
    </PageWidth>
  {:else if route.name === 'editor'}
    {#key route}
      <PageWidth>
        <PracticeEditor practiceId={route.practiceId} from={route.from} addsReminder={route.addsReminder} />
      </PageWidth>
    {/key}
  {/if}
{/snippet}

<!-- A sitting covers the page: it runs, or its end is on the screen. The page under it stays as it was, so that what
     was being typed there is not lost. -->
<div class="pages" inert={sittingView.active}>
  {@render pages()}
</div>
{#if dbStatus() === 'ready' && sittingView.active}
  <div class="cover">
    <SittingScreen />
  </div>
{/if}

{#if dbStatus() === 'ready'}
  <ReminderQuestion />
  <UnassignedSittingDialog />
{/if}
{#if dbStatus() === 'ready' && !sittingView.active}
  <PwaNotices />
{/if}
<Snackbar />

<style>
  /* Only the sitting scrolls. */
  :global(html:has(.cover)) {
    overflow: hidden;
  }

  .cover {
    position: fixed;
    inset: 0;
    z-index: 5;
    overflow: auto;
    overscroll-behavior: contain;
    background: var(--background);
  }

  .state {
    display: grid;
    place-items: center;
    align-content: center;
    gap: var(--space-md);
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

  .state .retry {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-xl);
    border: 0;
    border-radius: 8px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }
</style>
