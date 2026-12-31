<script lang="ts">
  import { untrack } from 'svelte';
  import type { LocalDate } from '../../domain/model';
  import { MANTRAS_PER_MALA, malasOnDay, mantrasOf, type MantraStats } from '../../domain/stats';
  import Icon from '../Icon.svelte';
  import { malasText, numberText } from '../practice/practice-texts';
  import { t } from '../i18n.svelte';
  import { LIGHT_SCHEME, contrastingInk, parseHex, practiceFill, toHex } from '../theme';
  import { looseSentence, malasOfGoalText } from './page-texts';

  // One mantra on the whole screen: a tap anywhere counts one, and the ring fills with the mala. Taps are never dropped:
  // each one counts, the writes wait in turn. A vibration tells when a mala is full, where the device can vibrate. The
  // screen stays on while it is open, where the browser allows it.
  let { mantra, today, dailyGoal, onCount, onBack }: {
    mantra: MantraStats;
    today: LocalDate;
    dailyGoal: number | null;
    onCount: () => Promise<void>;
    onBack: () => void;
  } = $props();

  let helpOpen = $state(false);
  let failure = $state<string | null>(null);

  const fill = $derived(practiceFill(mantra.colorArgb, parseHex(LIGHT_SCHEME.surfaceContainer)));
  const fillHex = $derived(toHex(fill));
  const inkHex = $derived(toHex(contrastingInk(fill)));
  const progress = $derived((mantra.looseMantras / MANTRAS_PER_MALA) * 100);
  const count = $derived(numberText(mantrasOf(mantra)));
  const ofGoal = $derived(mantra.mantraGoal === null ? count : `${count} / ${numberText(mantra.mantraGoal)}`);
  const todayText = $derived(t('mantra_today', malasOfGoalText(malasOnDay(mantra, today), dailyGoal)));
  const totalText = $derived(t('mantra_total', malasText(mantra.total), ofGoal));

  let known = untrack(() => mantra.total);
  $effect(() => {
    if (mantra.total > known) navigator.vibrate?.(40);
    known = mantra.total;
  });

  $effect(() => {
    let lock: { release(): Promise<void> } | null = null;
    let cancelled = false;
    const wakeLock = (navigator as Navigator & {
      wakeLock?: { request(type: 'screen'): Promise<{ release(): Promise<void> }> };
    }).wakeLock;
    wakeLock?.request('screen').then(
      (acquired) => {
        if (cancelled) void acquired.release();
        else lock = acquired;
      },
      () => {},
    );
    return () => {
      cancelled = true;
      void lock?.release().catch(() => {});
    };
  });

  const countOne = async () => {
    failure = null;
    try {
      await onCount();
    } catch (error) {
      console.error(error);
      failure = t('web_change_failed');
    }
  };
</script>

<div class="counter" style:--fill={fillHex} style:--ink={inkHex}>
  <header class="top">
    <button type="button" class="icon" aria-label={t('action_back')} onclick={onBack}>
      <Icon name="ChevronStart" />
    </button>
    <h2 class="name">{mantra.name}</h2>
    <button type="button" class="help" aria-pressed={helpOpen} onclick={() => (helpOpen = !helpOpen)}>
      {t('mantras_counter_help')}
    </button>
  </header>
  {#if helpOpen}
    <p class="help-text">{t('mantras_counter_hint_tap')}</p>
  {/if}
  <button type="button" class="count" aria-describedby="loose-sentence" onclick={countOne}>
    <span class="ring" style:--progress={`${progress}%`}>
      <span class="loose">{mantra.looseMantras}</span>
    </span>
    <span class="today">{todayText}</span>
    <span class="total">{totalText}</span>
    <span class="sentence" id="loose-sentence">{looseSentence(mantra.looseMantras)}</span>
    <span class="tap">{t('mantras_count_one')}</span>
  </button>
  {#if failure}<p class="failure" role="alert">{failure}</p>{/if}
</div>

<style>
  .counter {
    display: flex;
    flex-direction: column;
    gap: var(--space-md);
    min-height: 100dvh;
    padding: var(--space-sm) var(--space-lg) var(--space-lg);
    box-sizing: border-box;
    background: var(--fill);
    color: var(--ink);
  }

  .top {
    display: flex;
    align-items: center;
    gap: var(--space-xs);
  }

  .name {
    flex: 1;
    min-width: 0;
    margin: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: var(--type-title-large);
    font-weight: 400;
  }

  .icon,
  .help {
    min-height: var(--dimen-min-touch-target);
    border: 1px solid currentColor;
    background: none;
    color: inherit;
    font: inherit;
    cursor: pointer;
  }

  .icon {
    display: grid;
    place-items: center;
    width: var(--dimen-min-touch-target);
    border-radius: 50%;
  }

  .help {
    padding: 0 var(--space-md);
    border-radius: 999px;
  }

  .help[aria-pressed='true'] {
    background: color-mix(in srgb, currentColor 18%, transparent);
  }

  .help-text {
    margin: 0;
    font-size: var(--type-body-medium);
  }

  .count {
    display: flex;
    flex: 1;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: var(--space-md);
    width: 100%;
    padding: var(--space-lg);
    border: 0;
    background: none;
    color: inherit;
    font: inherit;
    text-align: center;
    cursor: pointer;
  }

  .ring {
    display: grid;
    place-items: center;
    width: min(70vw, 260px);
    aspect-ratio: 1;
    border-radius: 50%;
    background: conic-gradient(var(--ink) var(--progress), color-mix(in srgb, var(--ink) 18%, transparent) 0);
  }

  .loose {
    display: grid;
    place-items: center;
    width: 86%;
    height: 86%;
    border-radius: 50%;
    background: var(--fill);
    font-size: var(--type-display-large);
  }

  .today {
    font-size: var(--type-headline-small);
  }

  .total,
  .sentence,
  .tap {
    font-size: var(--type-body-medium);
    opacity: 0.85;
  }

  .failure {
    margin: 0;
    padding: var(--space-md);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
  }
</style>
