<script lang="ts">
  import { live, now, today } from '../../data/app-db.svelte';
  import { allPractices } from '../../data/queries';
  import { minuteReached } from '../../domain/today';
  import { chooseFolder, folderBackup, folderBackupSupported } from '../backup/folder-backup.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { syncView } from '../../sync/sync-status.svelte';
  import { plural, t } from '../i18n.svelte';
  import { timeText } from '../today/today-texts';
  import { readStartRows, summarizeToday } from './start-today';
  import { setShowStart, showStartOn } from './welcome';

  // The start screen, in two views: the first start (no practice yet), and the return, with today and the data. It is
  // shown at every start until its box at the bottom is cleared (see welcome.ts).
  let { onCreate, onLater, onJoin, onRestore, onBack }: {
    onCreate: () => void;
    onLater: () => void;
    onJoin: () => void;
    onRestore: () => void;
    onBack: () => void;
  } = $props();

  const practices = live((db) => allPractices(db.exec));
  const hasPractices = $derived((practices.value?.length ?? 0) > 0);
  const rows = live((db) => readStartRows(db, today()));
  const summary = $derived(summarizeToday(rows.value ?? [], minuteReached(today(), now())));
  const connected = $derived(syncView.pairing?.isConfirmed === true);

  let everyLaunch = $state(showStartOn());
  const onEveryLaunch = (on: boolean) => {
    setShowStart(on);
    everyLaunch = on;
  };
</script>

<ScreenTopBar title="" {onBack} />
{#if practices.value !== undefined}
  <section class="welcome">
    <div class="column">
      {#if hasPractices}
        <h1 class="heading">{t('start_title_again')}</h1>
        {#if summary.total > 0}
          <p class="supporting">{plural('start_today_done', summary.total, summary.done, summary.total)}</p>
          {#if summary.nextMinuteOfDay !== null}
            <p class="supporting">{t('start_next_reminder', timeText(summary.nextMinuteOfDay))}</p>
          {/if}
        {/if}
        <div class="actions">
          <button type="button" class="primary" onclick={onLater}>{t('start_continue')}</button>
          <button type="button" class="later" onclick={onCreate}>+ {t('practice_list_add_practice')}</button>
        </div>
        <hr />
        <h2 class="section">{t('start_data_title')}</h2>
        {#if folderBackupSupported()}
          <div class="row">
            <span>{t('start_backup_row', folderBackup.name ?? t('start_backup_none'))}</span>
            <button type="button" class="outlined" onclick={() => void chooseFolder()}>{t('web_folder_choose')}</button>
          </div>
        {/if}
        <div class="row">
          <span>{t('start_sync_row', connected ? t('start_sync_connected') : t('start_sync_none'))}</span>
          {#if !connected}
            <button type="button" class="outlined" onclick={onJoin}>{t('start_join')}</button>
          {/if}
        </div>
        <div class="row">
          <button type="button" class="outlined" onclick={onRestore}>{t('start_restore')}</button>
        </div>
      {:else}
        <h1 class="heading">{t('start_title')}</h1>
        <ol class="steps">
          <li>{t('start_step_1')}</li>
          <li>{t('start_step_2')}</li>
          <li>{t('start_step_3')}</li>
        </ol>
        <div class="actions">
          <button type="button" class="primary" onclick={onCreate}>+ {t('practice_list_add_practice')}</button>
          <button type="button" class="later" onclick={onLater}>{t('start_later')}</button>
        </div>
        <hr />
        <p class="supporting">{t('start_elsewhere')}</p>
        <div class="actions">
          <button type="button" class="outlined" onclick={onJoin}>{t('start_join')}</button>
          <button type="button" class="outlined" onclick={onRestore}>{t('start_restore')}</button>
        </div>
      {/if}
      <label class="every">
        <input type="checkbox" checked={everyLaunch} onchange={(event) => onEveryLaunch(event.currentTarget.checked)} />
        {t('start_every_launch_here')}
      </label>
    </div>
  </section>
{/if}

<style>
  .welcome {
    display: flex;
    justify-content: center;
    box-sizing: border-box;
    padding: var(--space-xl) var(--space-lg);
    /* Room to scroll the last line out from under a note at the bottom (PwaNotices). */
    padding-bottom: 12rem;
  }

  .column {
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: var(--space-lg);
    box-sizing: border-box;
    width: 100%;
    max-width: 520px;
    text-align: left;
  }

  .steps {
    display: flex;
    flex-direction: column;
    gap: var(--space-sm);
    margin: 0;
    padding-left: 1.5rem;
    color: var(--on-surface);
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .section {
    margin: 0;
    color: var(--primary);
    font-size: var(--type-title-medium);
    font-weight: 400;
  }

  .row {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-sm) var(--space-md);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .every {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    margin-top: var(--space-md);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    cursor: pointer;
  }

  .every input {
    width: 1.125rem;
    height: 1.125rem;
    accent-color: var(--primary);
  }

  .heading {
    margin: 0;
    color: var(--primary);
    font-size: var(--type-headline-medium);
    font-weight: 400;
    line-height: 2.25rem;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-md);
    width: 100%;
  }

  button {
    min-height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border-radius: 8px;
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .primary {
    flex: 1 1 12rem;
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }

  .later {
    flex: 1 1 8rem;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
    color: var(--primary);
  }

  hr {
    width: 100%;
    max-width: 520px;
    margin: var(--space-md) 0 0;
    border: 0;
    border-top: 1px solid var(--outline-variant);
  }

  .supporting {
    max-width: 520px;
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.5rem;
  }

  .outlined {
    color: var(--primary);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }
</style>
