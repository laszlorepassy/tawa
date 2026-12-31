<script lang="ts">
  import { untrack } from 'svelte';
  import type { PracticePageData } from '../../data/practice-page';
  import { MAX_TIMER_MINUTES, MIN_TIMER_MINUTES } from '../../domain/model';
  import { isSettledToday } from '../../domain/today';
  import { openSlotOf } from '../today/today-data';
  import { t } from '../i18n.svelte';
  import { addOneMala, finishToday, saveTimerLength, takeBackToday } from './page-actions';
  import { mantraSummary, sittingsTodaySentence } from './page-texts';
  import type { Runner } from './runner.svelte';

  // What is done with the practice today: the timer's length and the begin (the sitting itself is a later task), the
  // malas to count, or the "Done" of a practice that is only done or not. Every change is one write, a second tap waits.
  let { page, runner, onBeginSitting, onCounter, onDays, onMalas, onFinished }: {
    page: PracticePageData;
    runner: Runner;
    onBeginSitting: (practiceId: number) => void;
    onCounter: () => void;
    onDays: () => void;
    onMalas: () => void;
    onFinished: (slotId: number) => void;
  } = $props();

  const practice = $derived(page.practice);
  const row = $derived(page.row);

  let lengthText = $state(untrack(() => String(page.practice.timerMinutes)));
  let notice = $state<string | null>(null);

  const lengthValue = $derived(Number(lengthText));
  const lengthValid = $derived(
    lengthText.trim() !== '' && Number.isInteger(lengthValue) && lengthValue >= MIN_TIMER_MINUTES && lengthValue <= MAX_TIMER_MINUTES,
  );
  const lengthChanged = $derived(lengthText.trim() !== String(practice.timerMinutes));

  const dailyGoal = $derived(row.goal.target > 1 ? row.goal.target : null);

  const doneText = $derived(
    row.goal.target > 1 ? `${row.done} / ${row.goal.target}` : row.done > 0 ? t('practice_done') : t('practice_not_done'),
  );
  const settled = $derived(isSettledToday(row));

  const saveLength = () => {
    if (!lengthValid || runner.busy) return;
    const minutes = lengthValue;
    void runner.run(() => saveTimerLength(practice.id, minutes));
  };

  const begin = () => {
    onBeginSitting(practice.id);
    notice = t('web_timer_later');
  };

  const addMala = () => void runner.run(() => addOneMala(practice.id, page.today));

  const finish = () => {
    const open = openSlotOf(row);
    void runner.run(async () => {
      const slotId = await finishToday(practice.id, page.today, open);
      onFinished(slotId);
    });
  };

  const takeBack = () => void runner.run(() => takeBackToday(practice.id, page.today, row.slots));
</script>

{#if practice.practiceType === 'TIMED'}
  <form
    class="timer"
    onsubmit={(event) => {
      event.preventDefault();
      saveLength();
    }}
  >
    <label class="field">
      <span>{t('timer_length_field')}</span>
      <input
        type="number"
        inputmode="numeric"
        min={MIN_TIMER_MINUTES}
        max={MAX_TIMER_MINUTES}
        step="1"
        value={lengthText}
        disabled={runner.busy}
        aria-invalid={lengthText.trim() !== '' && !lengthValid}
        oninput={(event) => (lengthText = event.currentTarget.value)}
      />
    </label>
    <button type="submit" class="secondary" disabled={runner.busy || !lengthChanged || !lengthValid}>{t('mala_count_save')}</button>
  </form>
  <button type="button" class="primary" disabled={runner.busy} onclick={begin}>{t('timer_begin')}</button>
  {#if notice}<p class="hint">{notice}</p>{/if}
  <p class="hint">{sittingsTodaySentence(row.done, row.goal.target)}</p>
{:else if practice.practiceType === 'COUNT' && page.mantra}
  <p class="sentence">{mantraSummary(page.mantra, dailyGoal, page.today)}</p>
  <div class="actions">
    <button type="button" class="primary" disabled={runner.busy} onclick={addMala}>{t('mantras_add_one')}</button>
    <button type="button" class="secondary" disabled={runner.busy} onclick={onMalas}>{t('mantras_change')}</button>
  </div>
  <div class="actions">
    <button type="button" class="secondary" onclick={onCounter}>{t('mantras_counter')}</button>
    <button type="button" class="secondary" onclick={onDays}>{t('mantras_days')}</button>
  </div>
{:else}
  <p class="sentence">{t('practice_today', doneText)}</p>
  <div class="actions">
    <button type="button" class="primary" disabled={runner.busy || settled} onclick={finish}>{t('practice_finish')}</button>
    {#if row.done > 0}
      <button type="button" class="link" disabled={runner.busy} onclick={takeBack}>{t('mantras_undo')}</button>
    {/if}
  </div>
{/if}

<style>
  .timer {
    display: flex;
    align-items: end;
    gap: var(--space-sm);
  }

  .field {
    display: grid;
    flex: 1;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .field input {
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

  .sentence {
    margin: 0;
    font-size: var(--type-title-medium);
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-sm);
  }

  .primary,
  .secondary,
  .link {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border-radius: 999px;
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }

  .primary {
    flex: 1;
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }

  .secondary {
    border: 1px solid var(--outline);
    background: none;
    color: var(--primary);
  }

  .link {
    border: 0;
    background: none;
    color: var(--primary);
  }

  button:disabled {
    opacity: 0.38;
    cursor: default;
  }
</style>
