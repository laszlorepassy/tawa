<script lang="ts">
  import Icon from '../Icon.svelte';
  import type { IconName } from '../iconName';

  // One Settings row that opens something: with an [href] it is a link, otherwise a button.
  let { title, onclick, href, subtitle, icon }: {
    title: string;
    onclick?: () => void;
    href?: string;
    subtitle?: string;
    icon?: IconName;
  } = $props();
</script>

{#snippet content()}
  {#if icon}<span class="glyph"><Icon name={icon} /></span>{/if}
  <span class="text">
    <span class="title">{title}</span>
    {#if subtitle}<span class="subtitle">{subtitle}</span>{/if}
  </span>
  <span class="chevron" aria-hidden="true"><Icon name="ChevronEnd" size="1.25rem" /></span>
{/snippet}

{#if href}
  <a class="row" {href} target="_blank" rel="noopener noreferrer">{@render content()}</a>
{:else}
  <button type="button" class="row" {onclick}>{@render content()}</button>
{/if}

<style>
  .row {
    display: flex;
    align-items: center;
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-settings-row);
    padding: var(--space-md) var(--space-lg);
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    text-align: start;
    text-decoration: none;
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

  .chevron {
    display: flex;
    flex: none;
    margin-inline-start: var(--space-md);
    color: var(--on-surface-variant);
  }
</style>
