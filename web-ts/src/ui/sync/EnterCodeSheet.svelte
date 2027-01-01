<script lang="ts">
  import { t } from '../i18n.svelte';
  import SyncSheet from './SyncSheet.svelte';

  // The text another device shows under "Connect another device", typed or pasted.
  let { onJoin, onDismiss }: { onJoin: (code: string) => void; onDismiss: () => void } = $props();

  let code = $state('');
  const submit = (event: SubmitEvent) => {
    event.preventDefault();
    const text = code.trim();
    if (text) onJoin(text);
  };
</script>

<SyncSheet title={t('sync_enter_code')} onClose={onDismiss}>
  <form class="form" onsubmit={submit}>
    <label class="field">
      <span class="label">{t('sync_code_label')}</span>
      <input type="text" bind:value={code} autocomplete="off" autocapitalize="off" spellcheck="false" />
      <span class="supporting">{t('sync_enter_code_supporting')}</span>
    </label>
    <div class="buttons">
      <button type="button" class="text" onclick={onDismiss}>{t('action_cancel')}</button>
      <button type="submit" class="text" disabled={code.trim() === ''}>{t('action_ok')}</button>
    </div>
  </form>
</SyncSheet>

<style>
  .form {
    display: flex;
    flex-direction: column;
    gap: var(--space-lg);
    margin: 0;
  }

  .field {
    display: flex;
    flex-direction: column;
    gap: var(--space-xs);
  }

  .label,
  .supporting {
    color: var(--on-surface-variant);
    font-size: var(--type-body-small);
  }

  input {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface);
    color: var(--on-surface);
    font: inherit;
    font-family: var(--font-mono, monospace);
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

  .text:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
