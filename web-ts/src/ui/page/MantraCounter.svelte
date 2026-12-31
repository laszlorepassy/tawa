<script lang="ts">
  import { untrack } from 'svelte';
  import type { LocalDate } from '../../domain/model';
  import { MANTRAS_PER_MALA, malasOnDay, mantrasOf, type MantraStats } from '../../domain/stats';
  import Icon from '../Icon.svelte';
  import { malasText, numberText } from '../practice/practice-texts';
  import { t } from '../i18n.svelte';
  import { LIGHT_SCHEME, contrastingInk, parseHex, practiceFill, toHex } from '../theme';
  import { looseSentence, malasOfGoalText } from './page-texts';
  import { getBoolean, setBoolean } from '../../data/settings';

  // One mantra on the whole screen: a tap anywhere counts one, and the ring fills with the mala. Taps are never dropped:
  // each one counts, the writes wait in turn. A vibration tells when a mala is full, where the device can vibrate. The
  // screen stays on while it is open, where the browser allows it.
  let { mantra, today, dailyGoal, onCount, onReset, onBack }: {
    mantra: MantraStats;
    today: LocalDate;
    dailyGoal: number | null;
    onCount: () => Promise<void>;
    onReset: () => Promise<void>;
    onBack: () => void;
  } = $props();

  // Open by itself the first time, until it is closed.
  const HINT_SEEN = 'counter_hint_seen';
  let helpOpen = $state(getBoolean(HINT_SEEN) !== true);
  const toggleHelp = () => {
    if (helpOpen) setBoolean(HINT_SEEN, true);
    helpOpen = !helpOpen;
  };
  const closeOnEscape = (event: KeyboardEvent) => {
    if (helpOpen && event.key === 'Escape') toggleHelp();
  };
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

  const countOne = () => attempt(onCount);
  const attempt = async (change: () => Promise<void>) => {
    failure = null;
    try {
      await change();
    } catch (error) {
      console.error(error);
      failure = t('web_change_failed');
    }
  };
</script>

<svelte:window onkeydown={closeOnEscape} />

<div class="counter" style:--fill={fillHex} style:--ink={inkHex}>
  <header class="top">
    <button type="button" class="icon" aria-label={t('action_back')} onclick={onBack}>
      <Icon name="ChevronStart" />
    </button>
    <h2 class="name">{mantra.name}</h2>
    <div class="help">
      <button type="button" class="icon" aria-label={t('mantras_counter_help')} aria-expanded={helpOpen} onclick={toggleHelp}>
        <Icon name="Help" size="1.75rem" />
      </button>
      {#if helpOpen}
        <div class="popup" role="dialog" aria-label={t('mantras_counter_help')}>
          <p>{t('mantras_counter_hint_tap')}</p>
          <button type="button" class="dismiss" onclick={toggleHelp}>{t('action_dismiss')}</button>
        </div>
      {/if}
    </div>
  </header>
  {#if helpOpen}
    <!-- A tap anywhere else only closes the help: it does not count a mantra. -->
    <button type="button" class="backdrop" tabindex="-1" aria-label={t('action_dismiss')} onclick={toggleHelp}></button>
  {/if}
  <div class="stage">
    <!-- Covers the stage; what is drawn over it lets the taps through, except the reset. -->
    <button type="button" class="count" aria-label={t('mantras_count_one')} aria-describedby="loose-sentence" onclick={countOne}></button>
    <div class="ring" style:--progress={`${progress}%`}>
      <span class="loose">{mantra.looseMantras}</span>
      {#if mantra.looseMantras > 0}
        <button type="button" class="reset" aria-label={t('mantras_reset_mala')} title={t('mantras_reset_mala')} onclick={() => attempt(onReset)}>
          <Icon name="Close" size="1rem" />
        </button>
      {/if}
    </div>
    <span class="today">{todayText}</span>
    <span class="total">{totalText}</span>
    <span class="hidden" id="loose-sentence">{looseSentence(mantra.looseMantras)}</span>
  </div>
  {#if failure}<p class="failure" role="alert">{failure}</p>{/if}
</div>

<style>
  .counter {
    /* The whole screen, over the navigation bar too. */
    position: fixed;
    inset: 0;
    z-index: 2;
    overflow: auto;
    display: flex;
    flex-direction: column;
    gap: var(--space-md);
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

  .icon {
    min-height: var(--dimen-min-touch-target);
    border: 1px solid currentColor;
    background: none;
    color: inherit;
    font: inherit;
    cursor: pointer;
  }

  .icon {
    display: grid;
    flex: none;
    place-items: center;
    width: var(--dimen-min-touch-target);
    padding: 0;
    border-radius: 50%;
  }

  .help {
    position: relative;
    z-index: 2;
    flex: none;
  }

  .popup {
    position: absolute;
    top: calc(100% + var(--space-sm));
    right: 0;
    box-sizing: border-box;
    width: min(20rem, calc(100vw - 2 * var(--space-lg)));
    padding: var(--space-lg) var(--space-lg) var(--space-sm);
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
    box-shadow: 0 4px 16px color-mix(in srgb, var(--scrim) 30%, transparent);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  .popup p {
    margin: 0;
  }

  .backdrop {
    position: fixed;
    inset: 0;
    z-index: 1;
    border: 0;
    background: transparent;
  }

  .dismiss {
    display: block;
    margin-left: auto;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-sm);
    border: 0;
    background: none;
    color: var(--primary);
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }

  .stage {
    position: relative;
    display: flex;
    flex: 1;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: var(--space-md);
    width: 100%;
    padding: var(--space-lg);
    box-sizing: border-box;
    text-align: center;
  }

  .count {
    position: absolute;
    inset: 0;
    width: 100%;
    border: 0;
    background: none;
    cursor: pointer;
  }

  .stage > :not(.count) {
    position: relative;
    pointer-events: none;
  }

  .reset {
    position: absolute;
    bottom: 17%;
    display: grid;
    place-items: center;
    width: 1.75rem;
    height: 1.75rem;
    padding: 0;
    border: 1px solid currentColor;
    border-radius: 50%;
    background: none;
    color: inherit;
    pointer-events: auto;
    cursor: pointer;
  }

  /* A larger target than what is drawn. */
  .reset::after {
    content: '';
    position: absolute;
    inset: -0.5rem;
  }

  .ring {
    display: grid;
    place-items: center;
    width: min(70vw, 240px);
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

  .total {
    font-size: var(--type-body-medium);
    opacity: 0.85;
  }

  .hidden {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }

  .failure {
    margin: 0;
    padding: var(--space-md);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
  }
</style>
