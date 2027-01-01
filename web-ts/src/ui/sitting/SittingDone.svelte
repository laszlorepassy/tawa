<script lang="ts">
  // What is left on the screen of a sitting that has ended (SittingDone.kt): that it is recorded, the closing prayer if
  // one is shown, the time sat on after its end, and a note. The note is kept as it is typed, and whatever leaves the
  // screen keeps what was typed last.
  import { onDestroy, untrack } from 'svelte';
  import { t } from '../i18n.svelte';
  import Icon from '../Icon.svelte';
  import { clockText } from './timing';
  import { addOvertime, closeOutcome, countIn, satThrough, saveNote, textOf } from './sitting.svelte';
  import type { SittingOutcome } from './sitting-types';

  let { outcome }: { outcome: SittingOutcome } = $props();

  const NOTE_PAUSE_MILLIS = 500;
  const TICK_MILLIS = 250;
  const MAX_OVERTIME_MILLIS = 2 * 60 * 60 * 1000;

  // The note of this entry; a change of the entry is a new component (see the caller's key).
  let text = $state(untrack(() => outcome.note ?? ''));
  let kept = $state(untrack(() => outcome.note ?? ''));
  let typing: ReturnType<typeof setTimeout> | undefined;

  const keep = async () => {
    clearTimeout(typing);
    typing = undefined;
    const next = text.trim();
    if (next === kept.trim()) return;
    kept = next;
    await saveNote(next);
  };

  const onInput = () => {
    clearTimeout(typing);
    typing = setTimeout(() => void keep(), NOTE_PAUSE_MILLIS);
  };

  onDestroy(() => {
    if (typing !== undefined) void keep();
  });

  // The clock the overtime counts with: the sitting's own loop has stopped by now.
  let clock = $state(Date.now());
  $effect(() => {
    if (outcome.overtimeSince === null) return;
    const id = setInterval(() => (clock = Date.now()), TICK_MILLIS);
    return () => clearInterval(id);
  });
  const overMillis = $derived(outcome.overtimeSince === null ? 0 : clock - outcome.overtimeSince);
  const showOvertime = $derived(outcome.overtimeSince !== null && overMillis < MAX_OVERTIME_MILLIS);
  const overMinutes = $derived(Math.max(0, Math.floor(overMillis / 60_000)));
  const lengthText = $derived(t('minutes_value', outcome.minutes));
  const dedication = $derived(outcome.setup.dedication ? textOf('DEDICATION') : null);
  const canCountIn = $derived(outcome.interrupted && outcome.slotId < 0 && !outcome.isFree);

  const close = async () => {
    await keep();
    closeOutcome();
  };
</script>

<section class="done" aria-labelledby="done-title">
  <div class="mark">
    {#if outcome.interrupted}
      <h1 id="done-title" class="stopped">{t('sitting_stopped')}</h1>
    {:else}
      <span class="check" role="img" aria-label={t('sitting_done')}><Icon name="Check" /></span>
      <h1 id="done-title" class="visually-hidden">{t('sitting_done')}</h1>
    {/if}
    <p class="length">
      {outcome.isFree ? lengthText : t('timer_recorded_for', `${outcome.name}, ${lengthText}`)}
    </p>
  </div>

  {#if canCountIn && outcome.fullMinutes}
    <div class="block">
      <p class="hint">{t('sitting_sat_through_question', outcome.fullMinutes)}</p>
      <button type="button" class="outlined" onclick={() => void satThrough()}>{t('sitting_sat_through')}</button>
    </div>
  {:else if canCountIn}
    <div class="block">
      <p class="hint">{t('sitting_stopped_counts')}</p>
      <button type="button" class="outlined" onclick={() => void countIn()}>{t('sitting_count_in')}</button>
    </div>
  {/if}

  {#if dedication !== null}
    <p class="words">{dedication}</p>
  {/if}

  {#if showOvertime}
    <div class="block">
      <p class="overtime">+{clockText(Math.floor(overMillis / 1000))}</p>
      {#if overMinutes > 0}
        <button type="button" class="outlined" onclick={() => void addOvertime(overMinutes)}>
          {t('sitting_add_overtime', overMinutes)}
        </button>
      {/if}
    </div>
  {/if}

  {#if !outcome.isFree}
    <label class="note">
      <span>{t('sitting_note')}</span>
      <textarea rows="3" bind:value={text} oninput={onInput} onblur={() => void keep()}></textarea>
    </label>
  {/if}

  <button type="button" class="pill" onclick={() => void close()}>{t('timer_close')}</button>
</section>

<style>
  .done {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--space-lg);
    min-height: 100%;
    box-sizing: border-box;
    padding: var(--space-lg);
    max-width: 32rem;
    margin: 0 auto;
    text-align: center;
    color: var(--on-surface);
  }

  .mark {
    display: grid;
    justify-items: center;
    gap: var(--space-sm);
  }

  .check {
    display: grid;
    place-items: center;
    width: 4.5rem;
    height: 4.5rem;
    border-radius: 8px;
    background: var(--primary-container);
    color: var(--on-primary-container);
  }

  .check :global(svg) {
    width: 2.25rem;
    height: 2.25rem;
  }

  .stopped,
  .length,
  .words,
  .overtime {
    margin: 0;
  }

  .stopped {
    font-size: var(--type-headline-medium);
    font-weight: 400;
  }

  .length {
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .words {
    margin: 0;
    white-space: pre-line;
    font-size: var(--type-title-large);
    line-height: 1.5;
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .overtime {
    font-size: var(--type-display-small);
    color: var(--on-surface-variant);
    font-variant-numeric: tabular-nums;
  }

  .block {
    display: grid;
    justify-items: center;
    gap: var(--space-sm);
  }

  .note {
    display: grid;
    gap: var(--space-xs);
    width: 100%;
    text-align: start;
    color: var(--on-surface-variant);
    font-size: var(--type-label-large);
  }

  textarea {
    width: 100%;
    box-sizing: border-box;
    padding: var(--space-sm);
    border: 1px solid var(--outline);
    border-radius: 1rem;
    background: var(--surface-container-low);
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
    resize: vertical;
  }

  .outlined {
    height: 2.75rem;
    padding: 0 var(--space-lg);
    color: var(--primary);
    font: inherit;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .outlined:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  .pill {
    height: var(--dimen-primary-button-height);
    min-width: 12rem;
    padding: 0 var(--space-xl);
    border: 0;
    border-radius: 8px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-size: var(--type-label-large);
    cursor: pointer;
  }

  .visually-hidden {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
    white-space: nowrap;
  }
</style>
