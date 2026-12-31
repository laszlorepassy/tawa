<script lang="ts">
  import { live } from '../../data/app-db.svelte';
  import { allPractices } from '../../data/queries';
  import { chooseFolder, folderBackup, folderBackupSupported } from '../backup/folder-backup.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { t } from '../i18n.svelte';
  import { setShowStart, showStartOn } from './welcome';

  // The start screen: a new practice, the way on, the daily backup of a computer, and the connection with another
  // device, which is quieter. It is shown at every start until its box at the top is cleared (see welcome.ts).
  let { onCreate, onLater, onJoin, onRestore, onBack }: {
    onCreate: () => void;
    onLater: () => void;
    onJoin: () => void;
    onRestore: () => void;
    onBack: () => void;
  } = $props();

  const practices = live((db) => allPractices(db.exec));
  const hasPractices = $derived((practices.value?.length ?? 0) > 0);
  let everyLaunch = $state(showStartOn());
  const onEveryLaunch = (on: boolean) => {
    setShowStart(on);
    everyLaunch = on;
  };
</script>

<ScreenTopBar title="" {onBack}>
  {#snippet actions()}
    <label class="every">
      <input type="checkbox" checked={everyLaunch} onchange={(event) => onEveryLaunch(event.currentTarget.checked)} />
      {t('start_every_launch')}
    </label>
  {/snippet}
</ScreenTopBar>
<section class="welcome">
  <h1 class="heading">{hasPractices ? t('start_title_again') : t('start_title')}</h1>
  <div class="actions">
    <button type="button" class="primary" onclick={onCreate}>+ {t('practice_list_add_practice')}</button>
    <button type="button" class="later" onclick={onLater}>{hasPractices ? t('start_continue') : t('start_later')}</button>
  </div>
  {#if folderBackupSupported()}
    <hr />
    <p class="supporting">
      {folderBackup.name === null ? t('web_folder_supporting') : t('web_folder_chosen', folderBackup.name)}
    </p>
    <button type="button" class="outlined" onclick={() => void chooseFolder()}>{t('web_folder_title')}</button>
  {/if}
  <hr />
  <p class="supporting">{t('start_join_supporting')}</p>
  <button type="button" class="outlined" onclick={onJoin}>{t('start_join')}</button>
  <button type="button" class="outlined" onclick={onRestore}>{t('start_restore')}</button>
</section>

<style>
  .welcome {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--space-lg);
    box-sizing: border-box;
    padding: var(--space-xl) var(--space-lg);
    text-align: center;
  }

  .every {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    padding-right: var(--space-sm);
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
    justify-content: center;
    gap: var(--space-md);
    width: 100%;
    max-width: 520px;
  }

  button {
    min-height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border-radius: 8px;
    font: inherit;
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
    background: var(--surface-container-highest);
    color: var(--on-surface-variant);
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
    border: 1px solid var(--outline);
    background: none;
    color: var(--primary);
  }
</style>
