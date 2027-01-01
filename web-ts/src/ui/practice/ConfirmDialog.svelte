<script lang="ts">
  import { onMount } from 'svelte';
  import { t } from '../i18n.svelte';

  // A question that must be answered before a change: Cancel and Escape leave everything as it was. Mounted when the
  // question is asked; the dialog is shown at once, and it is gone when the answer is given.
  let { title, body, confirmLabel, destructive = false, confirmDisabled = false, onConfirm, onCancel }: {
    title: string;
    body?: string;
    confirmLabel: string;
    destructive?: boolean;
    confirmDisabled?: boolean;
    onConfirm: () => void;
    onCancel: () => void;
  } = $props();

  let dialog: HTMLDialogElement;
  let answered = false;

  onMount(() => dialog.showModal());

  function confirm() {
    if (confirmDisabled || answered) return;
    answered = true;
    dialog.close();
    onConfirm();
  }
</script>

<dialog bind:this={dialog} class="question" aria-labelledby="question-title" onclose={() => !answered && onCancel()}>
  <h2 id="question-title" class="title">{title}</h2>
  {#if body}<p class="body">{body}</p>{/if}
  <div class="buttons">
    <button type="button" class="cancel" onclick={() => dialog.close()}>{t('action_cancel')}</button>
    <button type="button" class={[destructive && "destructive"]} onclick={confirm} disabled={confirmDisabled}>{confirmLabel}</button>
  </div>
</dialog>

<style>
  .question {
    box-sizing: border-box;
    width: min(90vw, 420px);
    padding: var(--space-xl);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .question::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .title {
    margin: 0 0 var(--space-md);
    font-size: var(--type-headline-small);
    font-weight: 400;
    line-height: 2rem;
  }

  .body {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
    gap: var(--space-sm);
    margin-top: var(--space-xl);
  }

  button {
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

  button.destructive {
    color: var(--error);
  }

  button:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
