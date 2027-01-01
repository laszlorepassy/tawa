<script lang="ts">
  import type { Snippet } from 'svelte';
  import { onMount } from 'svelte';
  import { t, type TextKey } from '../i18n.svelte';
  import { guardLeaving } from '../nav.svelte';

  // A native dialog for one question of the Today screen. It is open while it is mounted; closing it, by its own
  // button or by Escape, is `onDone`. While it is `locked` (typed words not saved yet, or a save running) Escape and
  // the browser's Back leave it as it is, so that nothing typed is lost by accident.
  let {
    title,
    subtitle,
    locked = false,
    busy = false,
    failure = null,
    cancelLabel = 'action_cancel',
    onDone,
    children,
    actions,
  }: {
    title: string;
    subtitle?: string;
    locked?: boolean;
    busy?: boolean;
    failure?: string | null;
    cancelLabel?: TextKey;
    onDone: () => void;
    children: Snippet;
    actions?: Snippet;
  } = $props();

  let dialog: HTMLDialogElement;

  onMount(() => dialog.showModal());

  $effect(() => {
    if (!locked) return;
    return guardLeaving(() => false);
  });
</script>

<dialog
  bind:this={dialog}
  class="sheet"
  aria-labelledby="today-dialog-title"
  aria-busy={busy}
  oncancel={(event) => {
    if (locked) event.preventDefault();
  }}
  onclose={onDone}
>
  <h2 id="today-dialog-title" class="title">{title}</h2>
  {#if subtitle}<p class="subtitle">{subtitle}</p>{/if}
  <div class="content">{@render children()}</div>
  {#if failure}<p class="failure" role="alert">{failure}</p>{/if}
  <div class="footer">
    <button type="button" class="text" disabled={busy} onclick={() => dialog.close()}>{t(cancelLabel)}</button>
    {#if actions}{@render actions()}{/if}
  </div>
</dialog>

<style>
  .sheet {
    box-sizing: border-box;
    width: min(92vw, 440px);
    max-height: 88dvh;
    margin: auto;
    padding: var(--space-xl);
    overflow-y: auto;
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .sheet::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .title {
    margin: 0 0 var(--space-xs);
    font-size: var(--type-headline-small);
    font-weight: 400;
    line-height: 2rem;
    overflow-wrap: anywhere;
  }

  .subtitle {
    margin: 0 0 var(--space-md);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .content {
    display: grid;
    gap: var(--space-md);
  }

  .failure {
    margin: var(--space-md) 0 0;
    padding: var(--space-md);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
    font-size: var(--type-body-medium);
  }

  .footer {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--space-sm);
    margin-top: var(--space-xl);
  }

  button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  button:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
