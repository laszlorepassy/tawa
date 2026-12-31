<script lang="ts">
  import type { Snippet } from 'svelte';
  import Icon from '../Icon.svelte';
  import { t } from '../i18n.svelte';

  let { title, onBack, actions }: { title: string; onBack?: () => void; actions?: Snippet } = $props();
</script>

<header class="bar">
  {#if onBack}
    <button type="button" class="back" onclick={onBack} aria-label={t('action_back')}>
      <Icon name="ChevronStart" />
    </button>
  {/if}
  <h1 class="title">{title}</h1>
  {#if actions}<div class="actions">{@render actions()}</div>{/if}
</header>

<style>
  .bar {
    display: flex;
    align-items: center;
    gap: var(--space-xs);
    min-height: 4rem;
    padding: 0 var(--space-sm);
    background: var(--surface);
    color: var(--on-surface);
  }

  .back {
    display: grid;
    place-items: center;
    flex: none;
    width: var(--dimen-compact-icon-button);
    height: var(--dimen-compact-icon-button);
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface-variant);
    cursor: pointer;
  }

  .title {
    flex: 1;
    min-width: 0;
    margin: 0;
    padding: 0 var(--space-xs);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: var(--type-title-large);
    font-weight: 400;
    line-height: 1.75rem;
  }

  .actions {
    display: flex;
    align-items: center;
    flex: none;
  }
</style>
