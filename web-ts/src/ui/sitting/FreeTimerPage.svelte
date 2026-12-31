<script lang="ts">
  // A timer alone, for who does not want to keep a record (FreeTimerPage.kt): nothing of what is sat here is recorded,
  // and the length chosen is the one it starts at next time.
  import MenuPage from '../components/MenuPage.svelte';
  import PrimaryPillButton from '../components/PrimaryPillButton.svelte';
  import { t } from '../i18n.svelte';
  import { MAX_TIMER_MINUTES, MIN_TIMER_MINUTES } from '../../domain/model';
  import Stepper from '../page/Stepper.svelte';
  import { startFreeSitting, freeTimerMinutes } from './sitting.svelte';

  let { onBack }: { onBack: () => void } = $props();

  let minutes = $state(freeTimerMinutes());
</script>

<MenuPage title={t('timer_open_practice')} {onBack}>
  <div class="free">
    <p class="unrecorded">{t('free_timer_unrecorded')}</p>
    <div class="length">
      <Stepper
        label={t('timer_length_field')}
        value={minutes}
        min={MIN_TIMER_MINUTES}
        max={MAX_TIMER_MINUTES}
        onChange={(next) => (minutes = next)}
      />
    </div>
    <PrimaryPillButton text={t('timer_begin')} onclick={() => startFreeSitting(minutes)} />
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

  .length {
    display: flex;
    justify-content: center;
  }
</style>
