<script lang="ts">
  import type { Snippet } from 'svelte';

  // One thing of a page, set apart from the others. `low` is the quieter card of facts.
  let { low = false, children }: { low?: boolean; children: Snippet } = $props();
</script>

<section class={["card", low && "low"]}>{@render children()}</section>

<style>
  .card {
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--space-md);
    width: 100%;
    max-width: 520px;
    padding: var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container);
    color: var(--on-surface);
  }

  .card.low {
    background: var(--surface-container-low);
  }
</style>
