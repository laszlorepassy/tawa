<script lang="ts">
  import Icon from '../Icon.svelte';
  import type { IconName } from '../iconName';

  // A button with only an icon. Its label shows under the mouse or the focus, and is read out. `isOff` strikes it through.
  let { icon, label, isOff = false, onclick }: {
    icon: IconName;
    label: string;
    isOff?: boolean;
    onclick: () => void;
  } = $props();
</script>

<button type="button" class={["hinted", isOff && "off"]} aria-label={label} {onclick}>
  <span class="hint" aria-hidden="true">{label}</span>
  <Icon {icon} />
  {#if isOff}
    <svg class="strike" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true">
      <path d="M5 5L19 19" />
    </svg>
  {/if}
</button>

<style>
  .hinted {
    position: relative;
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

  .hinted.off {
    opacity: 0.55;
  }

  .strike {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
  }

  .hint {
    position: absolute;
    bottom: 100%;
    left: 50%;
    z-index: 10;
    display: none;
    padding: var(--space-xs) var(--space-sm);
    border-radius: 4px;
    background: var(--inverse-surface);
    color: var(--inverse-on-surface);
    font-size: var(--type-body-small);
    white-space: nowrap;
    translate: -50% 0;
    pointer-events: none;
  }

  .hinted:hover .hint,
  .hinted:focus-visible .hint {
    display: block;
  }
</style>
