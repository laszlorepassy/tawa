<script lang="ts">
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { t } from '../i18n.svelte';

  // The welcome: the first screen without a practice. A new practice, a way to put the page off, and the connection with
  // another device, which is quieter. It is shown by the page itself, once (see welcome.ts).
  let { onCreate, onLater, onJoin, onRestore, onBack }: {
    onCreate: () => void;
    onLater: () => void;
    onJoin: () => void;
    onRestore: () => void;
    onBack: () => void;
  } = $props();
</script>

<ScreenTopBar title="" {onBack} />
<section class="welcome">
  <h1 class="heading">{t('start_title')}</h1>
  <div class="actions">
    <button type="button" class="primary" onclick={onCreate}>+ {t('practice_list_add_practice')}</button>
    <button type="button" class="later" onclick={onLater}>{t('start_later')}</button>
  </div>
  <hr />
  <p class="supporting">{t('start_join_supporting')}</p>
  <button type="button" class="outlined" onclick={onJoin}>{t('start_join')}</button>
  <button type="button" class="outlined" onclick={onRestore}>{t('start_restore')}</button>
</section>

<style>
  .welcome {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--space-lg);
    box-sizing: border-box;
    padding: var(--space-xl) var(--space-lg);
    text-align: center;
  }

  .heading {
    margin: 0;
    color: var(--primary);
    font-size: var(--type-headline-medium);
    font-weight: 400;
    line-height: 2.25rem;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: var(--space-md);
    width: 100%;
    max-width: 520px;
  }

  button {
    min-height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border-radius: 999px;
    font: inherit;
    cursor: pointer;
  }

  .primary {
    flex: 1 1 12rem;
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }

  .later {
    flex: 1 1 8rem;
    border: 0;
    background: var(--surface-container-highest);
    color: var(--on-surface-variant);
  }

  hr {
    width: 100%;
    max-width: 520px;
    margin: var(--space-md) 0 0;
    border: 0;
    border-top: 1px solid var(--outline-variant);
  }

  .supporting {
    max-width: 520px;
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.5rem;
  }

  .outlined {
    border: 1px solid var(--outline);
    background: none;
    color: var(--primary);
  }
</style>
