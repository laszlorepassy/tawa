<script lang="ts">
  import { untrack } from 'svelte';
  import { MAX_TIMES } from '../../data/entries';
  import type { LocalDate } from '../../domain/model';
  import type { PracticeDay } from '../../domain/stats';
  import DayPicker from '../components/DayPicker.svelte';
  import NoteField from '../components/NoteField.svelte';
  import { t } from '../i18n.svelte';
  import TodayDialog from '../today/TodayDialog.svelte';
  import { dayTitle } from './page-texts';
  import type { Runner } from './runner.svelte';
  import Stepper from './Stepper.svelte';
  import { noteOnDay, timesOnDay } from './today-count';

  // Changes how many times a practice that is done or not was done on a day, today or an earlier one. As the dialog of the
  // malas (ChangeMalasDialog), with times for malas. The day's note is written and changed here too.
  let { days, practiceId, today, title, runner, onSave, onDone }: {
    days: PracticeDay[];
    practiceId: number;
    today: LocalDate;
    title: string;
    runner: Runner;
    /** `note` is `null` when it was not touched. */
    onSave: (date: LocalDate, times: number, note: string | null) => Promise<void>;
    onDone: () => void;
  } = $props();

  let date = $state<LocalDate>(untrack(() => today));
  // `null` until the number of the day is changed.
  let changed = $state<number | null>(null);
  let typed = $state<string | null>(null);
  let choosing = $state(false);

  const times = $derived(changed ?? timesOnDay(days, practiceId, date));
  const saved = $derived(noteOnDay(days, practiceId, date));
  const note = $derived(typed ?? saved);

  const save = () => {
    if (runner.busy) return;
    void runner.run(() => onSave(date, times, times > 0 ? typed : null));
  };
</script>

<TodayDialog {title} locked={runner.busy || changed !== null || typed !== null} busy={runner.busy} failure={runner.failure} {onDone}>
  <button type="button" class="day" disabled={runner.busy} onclick={() => (choosing = true)}>
    {t('mala_count_day', date === today ? t('mala_count_today') : dayTitle(date))}
  </button>
  <Stepper label={t('stats_times_done')} value={times} min={0} max={MAX_TIMES} disabled={runner.busy} onChange={(next) => (changed = next)} />
  {#if times === 0 && saved !== ''}<p class="hint">{t('stats_note_lost')}</p>{/if}
  <NoteField value={note} disabled={runner.busy || times === 0} onChange={(text) => (typed = text)} />
  {#snippet actions()}
    <button type="button" class="save" disabled={runner.busy} onclick={save}>{t('mala_count_save')}</button>
  {/snippet}
</TodayDialog>

{#if choosing}
  <DayPicker
    initial={date}
    lastDay={today}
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
    cursor: pointer;
  }

  .save:disabled {
    background: color-mix(in srgb, var(--on-surface) 12%, transparent);
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
