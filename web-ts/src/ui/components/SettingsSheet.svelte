<script lang="ts">
  import { onMount, type Snippet } from 'svelte';
  import SectionHeader from './SectionHeader.svelte';

  // A few settings over the screen they belong to. Escape closes it.
  let { title, onClose, children }: { title: string; onClose: () => void; children: Snippet } = $props();
  let dialog: HTMLDialogElement;

  onMount(() => dialog.showModal());
</script>

<dialog bind:this={dialog} class="sheet" aria-label={title} onclose={onClose}>
  <SectionHeader {title} />
  {@render children()}
</dialog>

<style>
  .sheet {
    box-sizing: border-box;
    width: 100%;
    max-width: 840px;
    max-height: 85dvh;
    margin: auto auto 0;
    padding: 0 0 var(--space-lg);
    border: 0;
    border-radius: 28px 28px 0 0;
    background: var(--surface-container-low);
    color: var(--on-surface);
    overflow-y: auto;
  }

  .sheet::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }
</style>
