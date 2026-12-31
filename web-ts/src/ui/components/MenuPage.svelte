<script lang="ts">
  import type { Snippet } from 'svelte';
  import ScreenTopBar from './ScreenTopBar.svelte';

  // A main screen that is a list of rows, like the page "More": its top bar, then its content.
  let { title, onBack, children }: { title: string; onBack?: () => void; children?: Snippet } = $props();
</script>

<ScreenTopBar {title} {onBack} />
<div class="body">
  {#if children}{@render children()}{/if}
</div>

<style>
  .body {
    padding-bottom: var(--space-xl);
  }
</style>
