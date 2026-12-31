<script lang="ts">
  import Icon from '../Icon.svelte';
  import type { IconName } from '../iconName';

  // One Settings on/off row. The whole row is the switch, so a tap anywhere on it flips the value.
  let { title, checked, onchange, subtitle, icon }: {
    title: string;
    checked: boolean;
    onchange: (checked: boolean) => void;
    subtitle?: string;
    icon?: IconName;
  } = $props();
</script>

<label class="row">
  {#if icon}<span class="glyph"><Icon name={icon} /></span>{/if}
  <span class="text">
    <span class="title">{title}</span>
    {#if subtitle}<span class="subtitle">{subtitle}</span>{/if}
  </span>
  <input
    class="switch"
    type="checkbox"
    role="switch"
    {checked}
    onchange={(event) => onchange(event.currentTarget.checked)}
  />
</label>

<style>
  .row {
    display: flex;
    align-items: center;
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-settings-row);
    padding: var(--space-md) var(--space-lg);
    color: var(--on-surface);
    cursor: pointer;
  }

  .glyph {
    display: flex;
    flex: none;
    margin-inline-end: var(--space-lg);
    color: var(--primary);
  }

  .text {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
  }

  .title {
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .subtitle {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  .switch {
    appearance: none;
    position: relative;
    flex: none;
    width: 3.25rem;
    height: 2rem;
    margin: 0 0 0 var(--space-md);
    border: 2px solid var(--outline);
    border-radius: 1rem;
    background: var(--surface-container-highest);
    cursor: pointer;
  }

  .switch::before {
    content: '';
    position: absolute;
    top: 50%;
    left: 0.375rem;
    width: 1rem;
    height: 1rem;
    border-radius: 50%;
    background: var(--outline);
    translate: 0 -50%;
    transition: left 0.15s;
  }

  .switch:checked {
    border-color: var(--primary);
    background: var(--primary);
  }

  .switch:checked::before {
    left: 1.5rem;
    background: var(--on-primary);
  }
</style>
