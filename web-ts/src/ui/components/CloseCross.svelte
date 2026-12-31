<script lang="ts">
  import Icon from '../Icon.svelte';
  import { t } from '../i18n.svelte';

  // The way to close a window that is only read: a cross at its top right. A window that asks keeps its buttons below.
  let { onclick }: { onclick?: () => void } = $props();
</script>

<button type="button" class="cross" aria-label={t('action_dismiss')} title={t('action_dismiss')} {onclick}>
  <Icon name="Close" size="1.25rem" />
</button>

<style>
  .cross {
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
</style>
