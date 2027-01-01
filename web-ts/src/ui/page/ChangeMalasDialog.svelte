<script lang="ts">
  import type { Snippet } from 'svelte';
  import { untrack } from 'svelte';
  import { MAX_MALAS_PER_ANSWER } from '../../data/entries';
  import type { LocalDate } from '../../domain/model';
  import { malasOnDay, totalWith, type MantraStats } from '../../domain/stats';
  import DayPicker from '../components/DayPicker.svelte';
  import { plural, t } from '../i18n.svelte';
  import { numberText } from '../practice/practice-texts';
  import TodayDialog from '../today/TodayDialog.svelte';
  import { dayTitle } from './page-texts';
  import type { Runner } from './runner.svelte';
  import Stepper from './Stepper.svelte';

  // Changes how many malas a day had in all. The number can be typed or stepped; the total it makes is shown. Nothing
  // typed is lost on a failed save. `extra` is shown while the day is the one it was opened for.
  let { mantra, initial, title, runner, onSave, onDone, extra }: {
    mantra: MantraStats;
    initial: LocalDate;
    title: string;
    runner: Runner;
    onSave: (date: LocalDate, malas: number) => Promise<void>;
    onDone: () => void;
    extra?: Snippet<[LocalDate]>;
  } = $props();

  const lastDay = $derived(mantra.days.at(-1)?.date ?? initial);
  const start = untrack(() => initial);
  let date = $state<LocalDate>(start);
  // `null` until the number of the day is changed.
  let changed = $state<number | null>(null);
  let choosing = $state(false);

  const malas = $derived(changed ?? malasOnDay(mantra, date));
  const total = $derived(totalWith(mantra, date, malas));
  const isDirty = $derived(changed !== null);

  const save = () => {
    if (runner.busy) return;
    void runner.run(() => onSave(date, malas));
  };
</script>

<TodayDialog {title} locked={runner.busy || isDirty} busy={runner.busy} failure={runner.failure} {onDone}>
  <button type="button" class="day" disabled={runner.busy} onclick={() => (choosing = true)}>
    {t('mala_count_day', date === lastDay ? t('mala_count_today') : dayTitle(date))}
  </button>
  <Stepper
    label={date === lastDay ? t('practice_facts_today') : t('mala_count_on_day')}
    value={malas}
    min={0}
    max={MAX_MALAS_PER_ANSWER}
    disabled={runner.busy}
    blankAtZero={true}
    onChange={(next) => (changed = next)}
  />
  <p class="total">{t('mantras_new_total', plural('mantras_malas', total, numberText(total)))}</p>
  {#if extra && date === start}{@render extra(date)}{/if}
  {#snippet actions()}
    <button type="button" class="save" disabled={runner.busy} onclick={save}>{t('mala_count_save')}</button>
  {/snippet}
</TodayDialog>

{#if choosing}
  <DayPicker
    initial={date}
    {lastDay}
    onPick={(picked) => {
      date = picked;
      changed = null;
      choosing = false;
    }}
    onDismiss={() => (choosing = false)}
  />
{/if}

<style>
  .day {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    color: var(--on-surface);
    font: inherit;
    text-align: start;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .day:disabled {
    cursor: default;
  }

  .total {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .save {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .save:disabled {
    background: color-mix(in srgb, var(--on-surface) 12%, transparent);
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
