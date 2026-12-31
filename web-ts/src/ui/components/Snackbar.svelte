<script lang="ts">
  import { snackbar } from '../snackbar.svelte';
</script>

{#if snackbar.text}
  <div class="snackbar" role="status">{snackbar.text}</div>
{/if}

<style>
  .snackbar {
    position: fixed;
    bottom: 5.5rem;
    left: 50%;
    z-index: 20;
    box-sizing: border-box;
    max-width: min(90vw, 560px);
    padding: var(--space-md) var(--space-lg);
    border-radius: 4px;
    background: var(--inverse-surface);
    color: var(--inverse-on-surface);
    font-size: var(--type-body-medium);
    translate: -50% 0;
  }

  @media (min-width: 600px) {
    .snackbar {
      bottom: 1.5rem;
    }
  }
</style>
