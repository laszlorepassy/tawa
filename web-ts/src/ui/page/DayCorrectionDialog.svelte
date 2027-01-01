<script lang="ts">
  import type { Snippet } from 'svelte';
  import { untrack } from 'svelte';
  import { MAX_SITTING_MINUTES, MAX_TIMES, amountFromText } from '../../data/entries';
  import type { LocalDate } from '../../domain/model';
  import { completedOf, type DoneSitting, type MantraStats, type PracticeOfDay } from '../../domain/stats';
  import { t } from '../i18n.svelte';
  import TodayDialog from '../today/TodayDialog.svelte';
  import ChangeMalasDialog from './ChangeMalasDialog.svelte';
  import { removeSittings, saveSittingMinutes, saveSittingNotes, setMalasOfDay, setTimesOf } from './page-actions';
  import { dayTitle, sittingName } from './page-texts';
  import type { Runner } from './runner.svelte';
  import Stepper from './Stepper.svelte';

  // What was done on a day, corrected: the minutes and notes of the sittings of a timed practice, the number of times of
  // one that is not timed, the malas of a counted one. Each save writes its changes in turn; a failure keeps what is
  // typed, and nothing is closed until the whole is written.
  let { practice, date, mantra, runner, onDone }: {
    practice: PracticeOfDay;
    date: LocalDate;
    mantra: MantraStats | null;
    runner: Runner;
    onDone: () => void;
  } = $props();

  const sittings: DoneSitting[] = untrack(() => practice.sittings);
  const multiple = sittings.length > 1;
  const startTimes = untrack(() => completedOf(practice));
  const timesMax = Math.max(MAX_TIMES, startTimes);

  const byId = <T,>(make: (s: DoneSitting) => T): Record<number, T> => {
    const out: Record<number, T> = {};
    for (const s of sittings) out[s.slotId] = make(s);
    return out;
  };

  let notes = $state<Record<number, string>>(untrack(() => byId((s) => s.note ?? '')));
  let minutes = $state<Record<number, string>>(untrack(() => byId((s) => (s.minutes === null ? '' : String(s.minutes)))));
  let removed = $state<number[]>([]);
  let times = $state(untrack(() => startTimes));

  /** The notes that changed, by slot id; a removed sitting has none to keep. */
  const changedNotes = (): Map<number, string> => {
    const changes = new Map<number, string>();
    for (const s of sittings) {
      if (removed.includes(s.slotId)) continue;
      const text = (notes[s.slotId] ?? '').trim();
      if (text !== (s.note ?? '').trim()) changes.set(s.slotId, text);
    }
    return changes;
  };

  /** The lengths that changed, by slot id; `invalid` when one of them cannot be saved. */
  const changedMinutes = (): { values: Map<number, number>; invalid: boolean } => {
    const values = new Map<number, number>();
    let invalid = false;
    if (practice.type !== 'TIMED') return { values, invalid };
    for (const s of sittings) {
      if (removed.includes(s.slotId)) continue;
      const text = minutes[s.slotId] ?? '';
      if (text.trim() === (s.minutes === null ? '' : String(s.minutes))) continue;
      const amount = amountFromText('TIMED', text);
      if (amount === null) invalid = true;
      else values.set(s.slotId, amount);
    }
    return { values, invalid };
  };

  const minuteChanges = $derived(changedMinutes());
  const dirty = $derived(
    changedNotes().size > 0 || minuteChanges.values.size > 0 || removed.length > 0 || times !== startTimes,
  );
  const minuteProblem = $derived(minuteChanges.invalid);

  const noteLabel = (s: DoneSitting): string => {
    const name = multiple ? sittingName(s) : null;
    return name === null ? t('practice_note_title') : `${t('practice_note_title')} (${name})`;
  };

  const toggleRemoved = (slotId: number) => {
    removed = removed.includes(slotId) ? removed.filter((id) => id !== slotId) : [...removed, slotId];
  };

  /** The day's sittings are written in order: their notes first, as a change of the day may move them. */
  const saveTimed = () =>
    runner.run(async () => {
      const notesChanged = changedNotes();
      if (notesChanged.size > 0) await saveSittingNotes(practice.practiceId, date, notesChanged);
      if (minuteChanges.values.size > 0) await saveSittingMinutes(practice.practiceId, date, minuteChanges.values);
      if (removed.length > 0) await removeSittings(practice.practiceId, date, removed);
      onDone();
    });

  const saveUntimed = () =>
    runner.run(async () => {
      const notesChanged = changedNotes();
      if (notesChanged.size > 0) await saveSittingNotes(practice.practiceId, date, notesChanged);
      if (times !== startTimes) await setTimesOf(practice.practiceId, date, times);
      onDone();
    });

  /** The malas of the day, asked for by the malas dialog; its notes are kept when it is the same day. */
  const saveCounted = async (day: LocalDate, malas: number) => {
    if (day === date) {
      const notesChanged = changedNotes();
      if (notesChanged.size > 0) await saveSittingNotes(practice.practiceId, date, notesChanged);
    }
    await setMalasOfDay(practice.practiceId, day, malas);
    onDone();
  };
</script>

{#snippet noteFields()}
  {#each sittings as sitting (sitting.slotId)}
    {#if !removed.includes(sitting.slotId)}
      <label class="field">
        <span>{noteLabel(sitting)}</span>
        <textarea
          rows="3"
          disabled={runner.busy}
          value={notes[sitting.slotId] ?? ''}
          oninput={(event) => (notes[sitting.slotId] = event.currentTarget.value)}
        ></textarea>
      </label>
    {/if}
  {/each}
{/snippet}

{#if practice.type === 'COUNT' && mantra}
  <ChangeMalasDialog {mantra} initial={date} title={practice.name} {runner} onSave={saveCounted} {onDone}>
    {#snippet extra()}
      {@render noteFields()}
    {/snippet}
  </ChangeMalasDialog>
{:else if practice.type === 'TIMED'}
  <TodayDialog
    title={practice.name}
    subtitle={dayTitle(date)}
    locked={runner.busy || dirty}
    busy={runner.busy}
    failure={runner.failure}
    {onDone}
  >
    {#each sittings as sitting (sitting.slotId)}
      <div class={['sitting', removed.includes(sitting.slotId) && 'gone']}>
        <p class="name">{sittingName(sitting) ?? t('stats_extra')}</p>
        {#if !removed.includes(sitting.slotId)}
          <label class="field">
            <span>{t('stats_minutes')}</span>
            <input
              type="number"
              inputmode="numeric"
              min="1"
              max={MAX_SITTING_MINUTES}
              step="1"
              disabled={runner.busy}
              value={minutes[sitting.slotId] ?? ''}
              oninput={(event) => (minutes[sitting.slotId] = event.currentTarget.value)}
            />
          </label>
        {/if}
        <button type="button" class="link" disabled={runner.busy} onclick={() => toggleRemoved(sitting.slotId)}>
          {removed.includes(sitting.slotId) ? t('mantras_undo') : t('practice_list_delete')}
        </button>
      </div>
    {/each}
    {#if removed.length > 0}<p class="hint">{t('stats_deleted_on_save')}</p>{/if}
    {#if minuteProblem}<p class="problem" role="alert">{t('web_today_minutes_range')}</p>{/if}
    {@render noteFields()}
    {#snippet actions()}
      <button type="button" class="save" disabled={runner.busy || minuteProblem} onclick={saveTimed}>{t('mala_count_save')}</button>
    {/snippet}
  </TodayDialog>
{:else}
  <TodayDialog
    title={practice.name}
    subtitle={dayTitle(date)}
    locked={runner.busy || dirty}
    busy={runner.busy}
    failure={runner.failure}
    {onDone}
  >
    <Stepper label={t('stats_times_done')} value={times} min={0} max={timesMax} disabled={runner.busy} onChange={(next) => (times = next)} />
    {#if times === 0 && sittings.some((s) => s.note !== null)}<p class="hint">{t('stats_note_lost')}</p>{/if}
    {@render noteFields()}
    {#snippet actions()}
      <button type="button" class="save" disabled={runner.busy} onclick={saveUntimed}>{t('mala_count_save')}</button>
    {/snippet}
  </TodayDialog>
{/if}

<style>
  .sitting {
    display: grid;
    grid-template-columns: 1fr auto;
    gap: var(--space-sm);
    align-items: end;
  }

  .sitting.gone .name {
    text-decoration: line-through;
  }

  .name {
    grid-column: 1 / -1;
    margin: 0;
    color: var(--on-surface);
    font-size: var(--type-body-large);
  }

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
    min-height: var(--dimen-field);
    padding: var(--space-sm) var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  .field textarea {
    resize: vertical;
  }

  .link {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--error);
    font: inherit;
    cursor: pointer;
    border-radius: 8px;
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .problem {
    margin: 0;
    color: var(--error);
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
