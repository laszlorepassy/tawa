<script lang="ts">
  // A timer alone, for who does not want to keep a record (FreeTimerPage.kt): nothing of what is sat here is recorded,
  // and the length chosen is the one it starts at next time.
  import MenuPage from '../components/MenuPage.svelte';
  import { t } from '../i18n.svelte';
  import TimerSetupCard from './TimerSetupCard.svelte';
  import { startFreeSitting, freeTimerMinutes } from './sitting.svelte';
  import { FREE_SETUP_KEY, rememberFreeMinutes } from './sitting-settings';

  let { onBack }: { onBack: () => void } = $props();

  let minutes = $state(freeTimerMinutes());

  const choose = (next: number) => {
    minutes = next;
    rememberFreeMinutes(next);
  };
</script>

<MenuPage title={t('timer_open_practice')} {onBack}>
  <div class="free">
    <p class="unrecorded">{t('free_timer_unrecorded')}</p>
    <TimerSetupCard setupKey={FREE_SETUP_KEY} {minutes} onMinutes={choose} onBegin={() => startFreeSitting(minutes)} />
  </div>
</MenuPage>

<style>
  .free {
    display: grid;
    gap: var(--space-xl);
    padding: var(--space-lg);
    max-width: 32rem;
  }

  .unrecorded {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }
</style>
