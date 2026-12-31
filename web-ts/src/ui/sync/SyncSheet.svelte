<script lang="ts">
  import type { Snippet } from 'svelte';
  import { onMount } from 'svelte';

  // A modal sheet of the sync: Escape closes it through onClose, and a click on the backdrop too unless it is held open.
  let { title, onClose, holdOpen = false, children }: {
    title: string;
    onClose: () => void;
    holdOpen?: boolean;
    children: Snippet;
  } = $props();

  let dialog: HTMLDialogElement;

  onMount(() => dialog.showModal());
</script>

<dialog bind:this={dialog} class="sheet" aria-labelledby="sheet-title" onclose={onClose} oncancel={(event) => holdOpen && event.preventDefault()}>
  <div class="inner">
    <h2 id="sheet-title" class="title">{title}</h2>
    {@render children()}
  </div>
</dialog>

<style>
  .sheet {
    box-sizing: border-box;
    width: min(92vw, 460px);
    max-height: 88dvh;
    padding: 0;
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .sheet::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .inner {
    display: flex;
    flex-direction: column;
    gap: var(--space-lg);
    max-height: inherit;
    box-sizing: border-box;
    padding: var(--space-xl);
    overflow-y: auto;
  }

  .title {
    margin: 0;
    font-size: var(--type-headline-small);
    font-weight: 400;
    line-height: 2rem;
  }
</style>
