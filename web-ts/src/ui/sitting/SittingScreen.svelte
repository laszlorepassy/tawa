<script lang="ts">
  // The screen of a sitting: while it runs, its countdown and its texts; once it has ended, what is recorded of it. It
  // covers the page under it, so the page cannot be used while a sitting runs (see the guard in sitting.svelte.ts).
  import { t } from '../i18n.svelte';
  import CountdownRing from './CountdownRing.svelte';
  import SittingDone from './SittingDone.svelte';
  import { pause, resume, sittingView, stopEarly, textOf, toggleText } from './sitting.svelte';
  import { countdownFraction, countdownText, leftAt } from './timing';
  import type { SittingText } from './sitting-types';

  const sitting = $derived(sittingView.sitting);
  const outcome = $derived(sittingView.outcome);
  const paused = $derived(sitting !== null && sitting.pausedAt !== null);
  const left = $derived(sitting ? leftAt(sitting, sittingView.now) : 0);
  const fraction = $derived(sitting ? countdownFraction(left, sitting.minutes) : 0);
  const time = $derived(left > 0 ? countdownText(left) : t('timer_done'));
  const texts = $derived<SittingText[]>(
    sitting ? (['OPENING', 'DEDICATION'] as const).filter((text) => sitting.setup[text === 'OPENING' ? 'opening' : 'dedication']) : [],
  );
  /** A new outcome is a new entry: its note and its controls start afresh. */
  const outcomeKey = $derived(
    outcome ? `${outcome.practiceId}|${outcome.date}|${outcome.slotId}|${outcome.interrupted}|${outcome.isFree}` : '',
  );
</script>

<div class="screen">
  {#if sitting}
    <section class="sitting" aria-labelledby="sitting-name">
      {#if sitting.name}
        <h1 id="sitting-name" class="name">{sitting.name}</h1>
      {/if}

      <CountdownRing {fraction} text={time} />
      {#if paused}
        <p class="state">{t('web_sitting_paused')}</p>
      {/if}

      {#if texts.length > 0}
        <div class="texts">
          {#each texts as text (text)}
            <button
              type="button"
              class="link"
              aria-expanded={sittingView.openText === text}
              onclick={() => toggleText(text)}
            >
              {t(text === 'OPENING' ? 'sitting_opening' : 'sitting_dedication')}
            </button>
            {#if sittingView.openText === text}
              <p class="words">{textOf(text)}</p>
            {/if}
          {/each}
        </div>
      {/if}

      <div class="actions">
        <button type="button" class="outlined" onclick={paused ? resume : pause}>
          {paused ? t('web_sitting_resume') : t('web_sitting_pause')}
        </button>
        <button type="button" class="filled" onclick={() => void stopEarly()}>{t('timer_stop')}</button>
      </div>
    </section>
  {:else if outcome}
    {#key outcomeKey}
      <SittingDone {outcome} />
    {/key}
  {/if}
</div>

<style>
  .screen {
    position: fixed;
    inset: 0;
    z-index: 20;
    overflow-y: auto;
    background: var(--background);
    color: var(--on-surface);
  }

  .sitting {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: var(--space-xl);
    min-height: 100%;
    box-sizing: border-box;
    padding: var(--space-lg);
    text-align: center;
  }

  .name {
    margin: 0;
    font-size: var(--type-title-large);
    font-weight: 400;
    color: var(--on-surface-variant);
  }

  .state {
    margin: calc(var(--space-sm) * -1) 0 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .texts {
    display: grid;
    justify-items: center;
    gap: var(--space-sm);
    max-width: 32rem;
  }

  .link {
    padding: var(--space-sm) var(--space-md);
    border: 0;
    background: transparent;
    color: var(--primary);
    font: inherit;
    font-size: var(--type-label-large);
    cursor: pointer;
  }

  .words {
    margin: 0;
    max-height: 40vh;
    overflow-y: auto;
    white-space: pre-line;
    font-size: var(--type-title-large);
    line-height: 1.5;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: var(--space-md);
  }

  .actions button {
    min-width: 8rem;
    height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border-radius: 999px;
    font: inherit;
    font-size: var(--type-label-large);
    cursor: pointer;
  }

  .outlined {
    border: 1px solid var(--outline);
    background: transparent;
    color: var(--primary);
  }

  .filled {
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }
</style>
