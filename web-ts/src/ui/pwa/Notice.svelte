<script lang="ts">
  import type { Snippet } from 'svelte';

  // One note over the app: the text, and its buttons under it. The buttons are under the text, not beside it, so that a
  // narrow phone or large text does not squeeze the text. The note does not block the app underneath.
  let { message, children }: { message: string; children: Snippet } = $props();
</script>

<section class="notice">
  <p class="message">{message}</p>
  <div class="buttons">{@render children()}</div>
</section>

<style>
  .notice {
    pointer-events: auto;
    box-sizing: border-box;
    width: min(100%, 36rem);
    padding: var(--space-md) var(--space-sm) var(--space-xs) var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
    box-shadow: 0 1px 6px color-mix(in srgb, var(--scrim) 25%, transparent);
  }

  .message {
    margin: 0 var(--space-sm) 0 0;
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  .buttons {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--space-xs);
  }

  .buttons :global(button) {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-sm);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-size: var(--type-label-large);
    font-weight: 400;
    cursor: pointer;
  }
</style>
