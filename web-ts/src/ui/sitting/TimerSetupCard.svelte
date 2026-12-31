<script lang="ts">
  import { MAX_TIMER_MINUTES, MIN_TIMER_MINUTES } from '../../domain/model';
  import PrimaryPillButton from '../components/PrimaryPillButton.svelte';
  import Icon from '../Icon.svelte';
  import { t } from '../i18n.svelte';
  import Stepper from '../page/Stepper.svelte';
  import TodayDialog from '../today/TodayDialog.svelte';
  import CountdownRing from './CountdownRing.svelte';
  import TimerQuickSettings from './TimerQuickSettings.svelte';
  import { clockText } from './timing';

  // The next sitting, as TimerSetup.kt: its length in the ring, which is also the button that changes it, the icons of
  // its settings, and the button that begins it. What is chosen counts at once.
  let { setupKey, minutes, disabled = false, onMinutes, onBegin }: {
    minutes: number;
    disabled?: boolean;
    onMinutes: (minutes: number) => void;
    onBegin: () => void;
  } = $props();

  const QUICK_MINUTES = [5, 10, 15, 20, 25, 30, 45, 60, 120, 180];
  let choosing = $state(false);

  const quickText = (quick: number): string => (quick % 60 === 0 ? t('hours_value', quick / 60) : String(quick));
  const pick = (quick: number) => {
    onMinutes(quick);
    choosing = false;
  };
</script>

<div class="setup">
  <button type="button" class="choose" aria-label={`${t('timer_length')}: ${t('minutes_value', minutes)}`} {disabled} onclick={() => (choosing = true)}>
    <CountdownRing fraction={1} text={clockText(minutes * 60)} />
    <span class="down"><Icon name="ChevronDown" /></span>
  </button>
  <TimerQuickSettings {setupKey} />
  <PrimaryPillButton text={t('timer_begin')} onclick={onBegin} />
</div>

{#if choosing}
  <TodayDialog title={t('timer_length')} locked={false} busy={false} failure={null} cancelLabel="timer_length_done" onDone={() => (choosing = false)}>
    <div class="quick">
      {#each QUICK_MINUTES as quick (quick)}
        <button type="button" class="chip" aria-pressed={quick === minutes} onclick={() => pick(quick)}>{quickText(quick)}</button>
      {/each}
    </div>
    <Stepper label={t('timer_length_field')} value={minutes} min={MIN_TIMER_MINUTES} max={MAX_TIMER_MINUTES} onChange={onMinutes} />
  </TodayDialog>
{/if}

<style>
  .setup {
    display: grid;
    justify-items: center;
    gap: var(--space-lg);
  }

  .setup > :global(:last-child) {
    justify-self: stretch;
  }

  .choose {
    position: relative;
    max-width: 100%;
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface-variant);
    font: inherit;
    cursor: pointer;
  }

  .choose > :global(.ring) {
    width: min(13.75rem, 100%);
    min-width: min(13.75rem, 60vw);
  }

  .down {
    position: absolute;
    bottom: 18%;
    left: 50%;
    translate: -50% 0;
  }

  .quick {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: var(--space-sm);
  }

  .chip {
    min-width: var(--dimen-min-touch-target);
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 999px;
    background: none;
    color: var(--on-surface);
    font: inherit;
    cursor: pointer;
  }

  .chip[aria-pressed='true'] {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }
</style>
