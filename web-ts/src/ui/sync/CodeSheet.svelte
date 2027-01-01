<script lang="ts">
  import { t } from '../i18n.svelte';
  import { canShareText, share } from '../share';
  import { showMessage } from '../snackbar.svelte';
  import SyncSheet from './SyncSheet.svelte';
  import QrPicture from './QrPicture.svelte';

  // The code of this device, for another one to join with: a picture for a phone, and the text for a PC. While it is
  // [waiting] for the other device, the sheet stays open, and closing it takes the code back.
  let { code, waiting, onDismiss }: { code: string; waiting: boolean; onDismiss: () => void } = $props();

  // The share sheet where there is one, so that the code can be sent straight away; else the clipboard.
  const copy = async () => {
    if (canShareText() && (await share({ text: code }))) return;
    try {
      await navigator.clipboard.writeText(code);
      showMessage(t('web_sync_code_copied'));
    } catch {
      showMessage(t('web_sync_copy_failed'));
    }
  };
</script>

<SyncSheet title={t('sync_show_code')} onClose={onDismiss} holdOpen={waiting}>
  <p class="body">{t('sync_code_body')}</p>
  {#if waiting}<p class="body">{t('sync_code_keep_open')}</p>{/if}
  <QrPicture text={code} label={t('sync_code_image')} />
  <p class="code">{code}</p>
  <div class="buttons">
    <button type="button" class="text" onclick={copy}>{t('sync_copy_code')}</button>
    <button type="button" class="text" onclick={onDismiss}>{t(waiting ? 'action_cancel' : 'timer_close')}</button>
  </div>
</SyncSheet>

<style>
  .body {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.5rem;
  }

  .code {
    margin: 0;
    overflow-wrap: anywhere;
    color: var(--on-surface-variant);
    font-family: var(--font-mono, monospace);
    font-size: var(--type-body-small);
    -webkit-user-select: all;
    user-select: all;
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
    gap: var(--space-sm);
  }

  .text {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }
</style>
