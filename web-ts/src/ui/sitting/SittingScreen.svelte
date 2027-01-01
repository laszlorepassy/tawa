<script lang="ts">
  // The screen of a sitting: while it runs, its countdown and its texts; once it has ended, what is recorded of it. It
  // covers the page under it, so the page cannot be used while a sitting runs (see the guard in sitting.svelte.ts).
  import CloseCross from '../components/CloseCross.svelte';
  import Icon from '../Icon.svelte';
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
  const TEXT_TITLE = { OPENING: 'sitting_opening', DEDICATION: 'sitting_dedication' } as const;
  // The focus goes to the button at the end, which would scroll a long prayer there; it opens at its beginning.
  const shown = (dialog: HTMLDialogElement) => {
    dialog.showModal();
    dialog.scrollTop = 0;
  };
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
      <!-- Always takes its line, so that nothing moves when the sitting is paused or goes on. -->
      <p class={['state', !paused && 'unseen']}>{t('web_sitting_paused')}</p>

      {#if texts.length > 0}
        <div class="texts">
          {#each texts as text (text)}
            <button type="button" class="link" aria-haspopup="dialog" onclick={() => toggleText(text)}>
              {t(TEXT_TITLE[text])}
            </button>
          {/each}
        </div>
      {/if}

      <div class="actions">
        <button
          type="button"
          class="outlined pause"
          aria-label={paused ? t('web_sitting_resume') : t('web_sitting_pause')}
          title={paused ? t('web_sitting_resume') : t('web_sitting_pause')}
          onclick={paused ? resume : pause}
        >
          <Icon name={paused ? 'Play' : 'Pause'} size="1.25rem" />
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

<!-- The prayer over the sitting, and over its end until it is closed, so that nothing moves under it; a tap anywhere, or Escape, closes it. -->
{#if sittingView.openText}
  {@const text = sittingView.openText}
  <dialog class="prayer" aria-label={t(TEXT_TITLE[text])} use:shown onclick={() => toggleText(text)} onclose={() => sittingView.openText === text && toggleText(text)}>
    <!-- A click on it reaches the dialog, which closes on any. -->
    <div class="corner"><CloseCross /></div>
    <p class="words">{textOf(text)}</p>
  </dialog>
{/if}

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

  .unseen {
    visibility: hidden;
  }

  .texts {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: var(--space-sm);
  }

  .link {
    min-height: var(--dimen-min-touch-target);
    padding: var(--space-sm) var(--space-md);
    border: 0;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-size: var(--type-label-large);
    cursor: pointer;
    border-radius: 8px;
  }

  .prayer {
    box-sizing: border-box;
    width: min(92vw, 32rem);
    max-height: 80vh;
    padding: var(--space-sm) var(--space-xl) var(--space-lg);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
    text-align: center;
  }

  .prayer::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  /* Stays in sight while a long prayer is scrolled. */
  .corner {
    position: sticky;
    top: 0;
    display: flex;
    justify-content: flex-end;
    margin-right: calc(var(--space-md) * -1);
    background: var(--surface-container-high);
  }

  .words {
    margin: 0 0 var(--space-md);
    white-space: pre-line;
    font-size: var(--type-body-large);
    line-height: 1.5;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: center;
    gap: var(--space-md);
  }

  .actions button {
    min-width: 8rem;
    height: var(--dimen-primary-button-height);
    padding: 0 var(--space-xl);
    border-radius: 8px;
    font: inherit;
    font-size: var(--type-label-large);
    cursor: pointer;
  }

  .outlined {
    color: var(--primary);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .actions .pause {
    display: grid;
    place-items: center;
    width: var(--dimen-min-touch-target);
    min-width: 0;
    height: var(--dimen-min-touch-target);
    padding: 0;
    border-radius: 50%;
  }

  .filled {
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }
</style>
