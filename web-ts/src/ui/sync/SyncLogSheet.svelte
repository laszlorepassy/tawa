<script lang="ts">
  import { language, t } from '../i18n.svelte';
  import { showMessage } from '../snackbar.svelte';
  import type { SyncLogEntry } from '../../sync/sync-log';
  import SyncSheet from './SyncSheet.svelte';
  import { LOG_TEXT } from './sync-texts';

  // The newest first. The copy, for a report, goes oldest first, as the Kotlin app copies it.
  let { entries, onClear, onDismiss }: { entries: SyncLogEntry[]; onClear: () => void; onDismiss: () => void } = $props();

  const when = (time: number): string =>
    new Intl.DateTimeFormat(language(), { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }).format(time);
  const repeats = (count: number): string => (count > 1 ? ` · ${count}×` : '');
  const line = (entry: SyncLogEntry): string =>
    `${when(entry.time)} ${t(LOG_TEXT[entry.kind])}${entry.detail ? ` (${entry.detail})` : ''}${repeats(entry.count)}`;

  const copy = async () => {
    const text = [...entries].reverse().map(line).join('\n');
    try {
      await navigator.clipboard.writeText(text);
      showMessage(t('sync_log_copied'));
    } catch {
      showMessage(t('web_sync_copy_failed'));
    }
  };
</script>

<SyncSheet title={t('sync_log_title')} onClose={onDismiss}>
  <div class="entries">
    {#if entries.length === 0}
      <p class="empty">{t('sync_log_empty')}</p>
    {/if}
    {#each [...entries].reverse() as entry (entry.time + entry.kind + entry.count)}
      <div class="entry">
        <p class="when">{when(entry.time)}{repeats(entry.count)}</p>
        <p class="what">{t(LOG_TEXT[entry.kind])}</p>
        {#if entry.detail}<p class="detail">{entry.detail}</p>{/if}
      </div>
    {/each}
  </div>
  <div class="buttons">
    <button type="button" class="text" onclick={onClear} disabled={entries.length === 0}>{t('sync_log_clear')}</button>
    <button type="button" class="text" onclick={copy} disabled={entries.length === 0}>{t('sync_log_copy')}</button>
    <button type="button" class="text" onclick={onDismiss}>{t('timer_close')}</button>
  </div>
</SyncSheet>

<style>
  .entries {
    display: flex;
    flex-direction: column;
    gap: var(--space-md);
    min-height: 0;
    overflow-y: auto;
  }

  .entry p {
    margin: 0;
    overflow-wrap: anywhere;
  }

  .when,
  .detail {
    color: var(--on-surface-variant);
    font-size: var(--type-body-small);
  }

  .what {
    font-size: var(--type-body-medium);
  }

  .empty {
    color: var(--on-surface-variant);
  }

  .buttons {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--space-sm);
  }

  .buttons .text {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 999px;
    background: none;
    color: var(--primary);
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }

  .buttons .text:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
