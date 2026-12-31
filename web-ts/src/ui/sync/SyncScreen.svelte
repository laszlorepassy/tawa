<script lang="ts">
  import MenuPage from '../components/MenuPage.svelte';
  import PrimaryPillButton from '../components/PrimaryPillButton.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import ConfirmDialog from '../practice/ConfirmDialog.svelte';
  import { language, t } from '../i18n.svelte';
  import { go } from '../nav.svelte';
  import { syncView } from '../../sync/sync-status.svelte';
  import CodeSheet from './CodeSheet.svelte';
  import EnterCodeSheet from './EnterCodeSheet.svelte';
  import SyncLogSheet from './SyncLogSheet.svelte';
  import {
    clearLog,
    joinWithCode,
    offerCode,
    syncNow,
    syncNowView,
    unpairDevice,
    withdrawCode,
  } from './sync-service.svelte';
  import { STATUS_TEXT } from './sync-texts';

  // The sync of this device, as SyncScreen.kt has it, with "Sync now" first when the device is paired.
  let { onBack }: { onBack: () => void } = $props();

  type Sheet = 'code' | 'enter' | 'log' | 'disconnect';
  let sheet = $state<Sheet | null>(null);
  const close = () => (sheet = null);

  const pairing = $derived(syncView.pairing);
  const isPaired = $derived(pairing?.isConfirmed === true);
  // A code that waits for the first other device is shown until it is taken or cancelled.
  const isWaiting = $derived(pairing !== null && !pairing.isConfirmed);

  /** When the records last matched another device or the relay, as far as the log goes back. */
  const lastSynced = $derived.by(() => {
    const entry = [...syncView.log].reverse().find((item) => item.kind === 'IN_SYNC' || item.kind === 'STORED');
    return entry
      ? new Intl.DateTimeFormat(language(), { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }).format(entry.time)
      : null;
  });

  const showCode = () => {
    if (isPaired) sheet = 'code';
    else offerCode();
  };
  const enter = (code: string) => {
    close();
    void joinWithCode(code);
  };
</script>

<MenuPage title={t('sync_title')} {onBack}>
  {#if isPaired}
    <section class="now">
      <PrimaryPillButton
        text={syncNowView.running ? t('web_sync_running') : t('web_sync_now')}
        enabled={!syncNowView.running}
        onclick={() => void syncNow()}
      />
      {#if syncNowView.running}
        <progress class="progress" aria-label={t('web_sync_running')}></progress>
      {:else if syncNowView.outcome}
        <p class={['outcome', syncNowView.outcome.failed && 'failed']} role="status">{t(syncNowView.outcome.key)}</p>
      {/if}
    </section>
    <p class="status">{t(STATUS_TEXT[syncView.status])}</p>
    {#if lastSynced}<p class="status">{t('sync_status_last', lastSynced)}</p>{/if}
  {/if}

  <SettingsNavigationRow title={t('sync_show_code')} subtitle={t('sync_show_code_supporting')} onclick={showCode} />
  <SettingsRowDivider />
  <SettingsNavigationRow title={t('sync_scan')} subtitle={t('sync_scan_supporting')} onclick={() => go({ name: 'joinSync' })} />
  <SettingsRowDivider />
  <SettingsNavigationRow title={t('sync_enter_code')} subtitle={t('sync_enter_code_supporting')} onclick={() => (sheet = 'enter')} />
  <SettingsRowDivider />
  {#if isPaired || syncView.log.length > 0}
    <SettingsNavigationRow title={t('sync_log_title')} subtitle={t('sync_log_supporting')} onclick={() => (sheet = 'log')} />
    <SettingsRowDivider />
  {/if}
  {#if isPaired}
    <SettingsNavigationRow title={t('sync_disconnect')} onclick={() => (sheet = 'disconnect')} />
    <SettingsRowDivider />
  {/if}
</MenuPage>

{#if isWaiting && pairing}
  <CodeSheet code={pairing.code} waiting={true} onDismiss={withdrawCode} />
{:else if sheet === 'code' && isPaired && pairing}
  <CodeSheet code={pairing.code} waiting={false} onDismiss={close} />
{:else if sheet === 'enter'}
  <EnterCodeSheet onJoin={enter} onDismiss={close} />
{:else if sheet === 'log'}
  <SyncLogSheet entries={syncView.log} onClear={clearLog} onDismiss={close} />
{:else if sheet === 'disconnect'}
  <ConfirmDialog
    title={t('sync_disconnect_title')}
    body={t('sync_disconnect_body')}
    confirmLabel={t('sync_disconnect')}
    destructive={true}
    onConfirm={() => {
      close();
      unpairDevice();
    }}
    onCancel={close}
  />
{/if}

<style>
  .now {
    display: flex;
    flex-direction: column;
    gap: var(--space-sm);
    padding: var(--space-lg);
  }

  .progress {
    width: 100%;
  }

  .outcome,
  .status {
    margin: 0;
    padding: 0 var(--space-lg);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.5rem;
  }

  .outcome {
    padding: 0;
  }

  .outcome.failed {
    color: var(--error);
  }

  .status {
    padding: var(--space-xs) var(--space-lg) 0;
  }
</style>
