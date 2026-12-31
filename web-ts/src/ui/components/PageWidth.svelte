<script lang="ts">
  import type { Snippet } from 'svelte';

  // Wider than this the rows would be hard to follow from one end to the other.
  let { children }: { children: Snippet } = $props();
</script>

<div class="page">
  <div class="inner">{@render children()}</div>
</div>

<style>
  .page {
    display: flex;
    justify-content: center;
    min-height: 100%;
    background: var(--background);
  }

  .inner {
    width: 100%;
    max-width: 840px;
    min-width: 0;
  }
</style>
