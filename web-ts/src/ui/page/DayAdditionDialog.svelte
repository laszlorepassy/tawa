<script lang="ts">
  import { untrack } from 'svelte';
  import { MAX_MALAS_PER_ANSWER, MAX_SITTING_MINUTES, MAX_TIMES, amountFromText } from '../../data/entries';
  import type { PracticeRow } from '../../data/rows';
  import type { LocalDate } from '../../domain/model';
  import { t } from '../i18n.svelte';
  import TodayDialog from '../today/TodayDialog.svelte';
  import { addToDayOf } from './page-actions';
  import { dayTitle } from './page-texts';
  import type { Runner } from './runner.svelte';
  import Stepper from './Stepper.svelte';

  // Adds what was forgotten on a day: the minutes of a sitting, the malas, or the times. A note goes with it.
  let { practice, date, runner, onDone, onSaved }: {
    practice: PracticeRow;
    date: LocalDate;
    runner: Runner;
    onDone: () => void;
    /** Called once the addition is written, before the dialog closes. */
    onSaved?: () => void;
  } = $props();

  const type = untrack(() => practice.practiceType);
  const startText = untrack(() => (type === 'TIMED' ? String(practice.timerMinutes) : ''));
  let text = $state(startText);
  let times = $state(1);
  let note = $state('');

  const amount = $derived(type === 'UNTIMED' ? (times >= 1 && times <= MAX_TIMES ? times : null) : amountFromText(type, text));
  const typedWrong = $derived(type !== 'UNTIMED' && text.trim() !== '' && amount === null);
  const dirty = $derived(text !== startText || times !== 1 || note.trim() !== '');

  const save = () => {
    if (amount === null || runner.busy) return;
    void runner.run(async () => {
      await addToDayOf(practice, date, amount, note);
      onSaved?.();
      onDone();
    });
  };
</script>

<TodayDialog
  title={practice.name}
  subtitle={dayTitle(date)}
  locked={runner.busy || dirty}
  busy={runner.busy}
  failure={runner.failure}
  {onDone}
>
  {#if type === 'TIMED'}
    <label class="field">
      <span>{t('stats_minutes_question')}</span>
      <input
        type="number"
        inputmode="numeric"
        min="1"
        max={MAX_SITTING_MINUTES}
        step="1"
        value={text}
        disabled={runner.busy}
        aria-invalid={typedWrong}
        oninput={(event) => (text = event.currentTarget.value)}
      />
    </label>
    {#if typedWrong}<p class="hint" role="alert">{t('web_today_minutes_range')}</p>{/if}
  {:else if type === 'COUNT'}
    <label class="field">
      <span>{t('mala_count_label')}</span>
      <input
        type="number"
        inputmode="numeric"
        min="1"
        max={MAX_MALAS_PER_ANSWER}
        step="1"
        value={text}
        disabled={runner.busy}
        aria-invalid={typedWrong}
        oninput={(event) => (text = event.currentTarget.value)}
      />
    </label>
    {#if typedWrong}<p class="hint" role="alert">{t('web_today_malas_range')}</p>{/if}
  {:else}
    <Stepper label={t('stats_times_done')} value={times} min={1} max={MAX_TIMES} disabled={runner.busy} onChange={(next) => (times = next)} />
  {/if}
  <label class="field">
    <span>{t('practice_note_title')}</span>
    <textarea rows="3" bind:value={note} disabled={runner.busy}></textarea>
  </label>
  {#snippet actions()}
    <button type="button" class="save" disabled={runner.busy || amount === null} onclick={save}>{t('mala_count_save')}</button>
  {/snippet}
</TodayDialog>

<style>
  .field {
    display: grid;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .field input,
  .field textarea {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: var(--space-sm) var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  .field input[aria-invalid='true'] {
    border-color: var(--error);
  }

  .field textarea {
    resize: vertical;
  }

  .hint {
    margin: 0;
    color: var(--error);
    font-size: var(--type-body-medium);
  }

  .save {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 999px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }

  .save:disabled {
    background: color-mix(in srgb, var(--on-surface) 12%, transparent);
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
