<script lang="ts">
  import { t } from '../i18n.svelte';

  // One notice. The buttons are on a line of their own: beside the message, a narrow phone or large text would leave
  // the message only a few letters.
  let { message, action, onAction, onDismiss }: {
    message: string;
    action?: string;
    onAction?: () => void;
    onDismiss?: () => void;
  } = $props();
</script>

<section class="banner">
  <p class="message">{message}</p>
  <div class="buttons">
    {#if onDismiss}<button type="button" onclick={onDismiss}>{t('action_dismiss')}</button>{/if}
    {#if action && onAction}<button type="button" onclick={onAction}>{action}</button>{/if}
  </div>
</section>

<style>
  .banner {
    margin: var(--space-xs) var(--space-lg);
    padding: var(--space-lg) var(--space-sm) var(--space-xs) var(--space-lg);
    border-radius: 12px;
    background: var(--surface-container);
  }

  .message {
    margin: 0 var(--space-sm) 0 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
  }

  .buttons button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-sm);
    border: 0;
    border-radius: 999px;
    background: none;
    color: var(--primary);
    font: inherit;
    font-size: var(--type-label-large);
    font-weight: 500;
    cursor: pointer;
  }
</style>
