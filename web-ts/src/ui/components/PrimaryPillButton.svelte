<script lang="ts">
  // The one primary action of a screen, over its full width.
  let { text, onclick, enabled = true }: { text: string; onclick: () => void; enabled?: boolean } = $props();
</script>

<button type="button" class="pill" disabled={!enabled} {onclick}>{text}</button>

<style>
  .pill {
    display: block;
    width: 100%;
    height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border: 0;
    border-radius: 999px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-size: var(--type-label-large);
    font-weight: 500;
    cursor: pointer;
  }

  .pill:disabled {
    background: color-mix(in srgb, var(--on-surface) 12%, transparent);
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
