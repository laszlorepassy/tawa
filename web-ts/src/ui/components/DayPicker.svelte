<script lang="ts">
  import { onMount, untrack } from 'svelte';
  import { t } from '../i18n.svelte';

  // Asks for a day as YYYY-MM-DD; no day after `lastDay`. Cancel and Escape dismiss it.
  let { initial, lastDay, onPick, onDismiss }: {
    initial: string;
    lastDay: string;
    onPick: (day: string) => void;
    onDismiss: () => void;
  } = $props();

  let value = $state(untrack(() => initial));
  let picked = false;
  let dialog: HTMLDialogElement;

  onMount(() => dialog.showModal());

  function confirm() {
    if (!value) return;
    picked = true;
    onPick(value);
    dialog.close();
  }
</script>

<dialog bind:this={dialog} class="picker" onclose={() => !picked && onDismiss()}>
  <input type="date" bind:value max={lastDay} />
  <div class="buttons">
    <button type="button" onclick={() => dialog.close()}>{t('action_cancel')}</button>
    <button type="button" onclick={confirm}>{t('action_ok')}</button>
  </div>
</dialog>

<style>
  .picker {
    box-sizing: border-box;
    max-width: min(90vw, 360px);
    padding: var(--space-xl);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .picker::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  input {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface-container-highest);
    color: var(--on-surface);
    font: inherit;
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
    gap: var(--space-sm);
    margin-top: var(--space-lg);
  }

  .buttons button {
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
