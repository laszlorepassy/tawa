<script module lang="ts">
  // One thing behind the three dots.
  export type MoreItem = { label: string; isDestructive?: boolean; onClick: () => void };
</script>

<script lang="ts">
  import { t } from '../i18n.svelte';

  // The three dots. A single item runs at once, and the button is called what that item is; otherwise a menu opens.
  let { items }: { items: MoreItem[] } = $props();

  let open = $state(false);
  const single = $derived(items.length === 1 ? items[0] : undefined);

  function press() {
    if (single) single.onClick();
    else open = !open;
  }

  function leave(event: FocusEvent) {
    if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) open = false;
  }

  function choose(item: MoreItem) {
    open = false;
    item.onClick();
  }
</script>

<svelte:window onkeydown={(event) => event.key === 'Escape' && (open = false)} />

<div class="more" onfocusout={leave}>
  <button
    type="button"
    class="dots"
    aria-label={single?.label ?? t('practice_list_more_options')}
    aria-haspopup={single ? undefined : 'menu'}
    aria-expanded={single ? undefined : open}
    onclick={press}
  >
    <svg viewBox="0 0 24 24" width="24" height="24" fill="currentColor" aria-hidden="true">
      <circle cx="12" cy="5" r="2" /><circle cx="12" cy="12" r="2" /><circle cx="12" cy="19" r="2" />
    </svg>
  </button>
  {#if open && !single}
    <ul class="menu" role="menu">
      {#each items as item (item.label)}
        <li role="none">
          <button
            type="button"
            role="menuitem"
            class={item.isDestructive ? "destructive" : undefined}
            onclick={() => choose(item)}
          >{item.label}</button>
        </li>
      {/each}
    </ul>
  {/if}
</div>

<style>
  .more {
    position: relative;
    display: inline-block;
  }

  .dots {
    display: grid;
    place-items: center;
    width: var(--dimen-compact-icon-button);
    height: var(--dimen-compact-icon-button);
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface-variant);
    cursor: pointer;
  }

  .menu {
    position: absolute;
    top: 100%;
    inset-inline-end: 0;
    z-index: 10;
    min-width: 12rem;
    margin: var(--space-xs) 0 0;
    padding: var(--space-sm) 0;
    list-style: none;
    border-radius: 4px;
    background: var(--surface-container-high);
    box-shadow: 0 2px 8px color-mix(in srgb, var(--scrim) 30%, transparent);
  }

  .menu button {
    display: block;
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
    text-align: start;
    cursor: pointer;
  }

  .menu button.destructive {
    color: var(--error);
  }
</style>
