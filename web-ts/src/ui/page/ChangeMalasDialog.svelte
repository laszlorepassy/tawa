<script lang="ts">
  import { untrack } from 'svelte';
  import { MAX_MALAS_PER_ANSWER } from '../../data/entries';
  import type { LocalDate } from '../../domain/model';
  import { malasOnDay, totalWith, type MantraStats, type PracticeDay } from '../../domain/stats';
  import DayPicker from '../components/DayPicker.svelte';
  import NoteField from '../components/NoteField.svelte';
  import { plural, t } from '../i18n.svelte';
  import { numberText } from '../practice/practice-texts';
  import TodayDialog from '../today/TodayDialog.svelte';
  import { dayTitle } from './page-texts';
  import type { Runner } from './runner.svelte';
  import Stepper from './Stepper.svelte';
  import { noteOnDay } from './today-count';

  // Changes how many malas a day had in all. The number can be typed or stepped; the total it makes is shown. Nothing
  // typed is lost on a failed save. The day's note is written and changed here too.
  let { mantra, days, initial, title, runner, onSave, onDone }: {
    mantra: MantraStats;
    /** The days with something done, for their notes. */
    days: PracticeDay[];
    initial: LocalDate;
    title: string;
    runner: Runner;
    /** `note` is `null` when it was not touched. */
    onSave: (date: LocalDate, malas: number, note: string | null) => Promise<void>;
    onDone: () => void;
  } = $props();

  const lastDay = $derived(mantra.days.at(-1)?.date ?? initial);
  const start = untrack(() => initial);
  let date = $state<LocalDate>(start);
  // `null` until the number of the day is changed.
  let changed = $state<number | null>(null);
  let typed = $state<string | null>(null);
  let choosing = $state(false);

  const malas = $derived(changed ?? malasOnDay(mantra, date));
  const total = $derived(totalWith(mantra, date, malas));
  const isDirty = $derived(changed !== null || typed !== null);
  const saved = $derived(noteOnDay(days, mantra.practiceId, date));

  const save = () => {
    if (runner.busy) return;
    void runner.run(() => onSave(date, malas, malas > 0 ? typed : null));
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
  {#if malas === 0 && saved !== ''}<p class="hint">{t('stats_note_lost')}</p>{/if}
  <NoteField value={typed ?? saved} disabled={runner.busy || malas === 0} onChange={(text) => (typed = text)} />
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
      typed = null;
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

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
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
