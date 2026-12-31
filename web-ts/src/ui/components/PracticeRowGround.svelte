<script lang="ts">
  import type { Snippet } from 'svelte';

  // The ground of a practice in a list: pale green once its daily goal is met, white until then (a grey in the dark).
  let { isDone = false, children }: { isDone?: boolean; children: Snippet } = $props();
</script>

<div class={["ground", isDone && "done"]}>{@render children()}</div>

<style>
  .ground {
    background: light-dark(var(--surface-container-lowest), var(--surface-container));
  }

  .ground.done {
    background: var(--secondary-container);
  }
</style>
