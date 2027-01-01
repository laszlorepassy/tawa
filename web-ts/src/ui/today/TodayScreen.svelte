<script lang="ts">
  // The Reminders screen: the reminder times of the day, practice by practice, in the order of Today (what waits now
  // first). Port of TodayScreen.kt and TodayViewModel.kt. Every answer is one database write; a second one waits for
  // the first, a failure is said, and what was typed stays in its dialog.
  import { live, now, today } from '../../data/app-db.svelte';
  import { NO_SLOT } from '../../data/rows';
  import { DEFAULT_TIMER_MINUTES, type LocalDate } from '../../domain/model';
  import { addDays } from '../../domain/dates';
  import { minuteReached, type TodayPracticeRow, type TodaySlot } from '../../domain/today';
  import Icon from '../Icon.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { t } from '../i18n.svelte';
  import { go } from '../nav.svelte';
  import { TODAY } from '../routes';
  import AnswerDialog, { type AnswerChoice } from './AnswerDialog.svelte';
  import MalaDialog from './MalaDialog.svelte';
  import MinutesDialog from './MinutesDialog.svelte';
  import NoteDialog from './NoteDialog.svelte';
  import TodayDialog from './TodayDialog.svelte';
  import TodayRow from './TodayRow.svelte';
  import { addUntimedTime, answerTime, clearTime, saveMalas, saveMinutes, saveNote, type Target } from './today-answers';
  import { openSlotOf, orderedRows, readToday, type QuickAction, type TodayData } from './today-data';
  import { dayLabel } from './today-texts';
  import { startPracticeSitting } from '../sitting/sitting.svelte';

  /** The question open now, if any; each holds what it is about, as it was when it was opened. */
  type Dialog =
    | { kind: 'answer'; target: Target }
    | { kind: 'malas'; target: Target }
    | { kind: 'minutes'; target: Target }
    | { kind: 'note'; practiceId: number; practiceName: string; date: LocalDate; slotId: number; text: string }
    | { kind: 'choose' };

  /** The day shown, when it is not today; `null` is today. */
  let navigated = $state<LocalDate | null>(null);
  const viewed = $derived<LocalDate>(navigated ?? today());
  const isPastDay = $derived(navigated !== null);

  let loadFailed = $state(false);
  // Reads the day shown: `viewed` is read before any `await`, so the query runs again when the day changes.
  const data = live((db) =>
    readToday(db, viewed).then(
      (result) => {
        loadFailed = false;
        return result;
      },
      (failure) => {
        loadFailed = true;
        throw failure;
      },
    ),
  );
  // The rows are shown only for the day they were read for, so a day that has just been changed shows no old rows.
  const shown = $derived<TodayData | undefined>(data.value?.date === viewed ? data.value : undefined);
  const rows = $derived<TodayPracticeRow[]>(shown ? orderedRows(shown, now()) : []);
  const minuteNow = $derived(minuteReached(viewed, now()));

  let expanded = $state<number[]>([]);
  let dialog = $state.raw<Dialog | null>(null);
  let busy = $state(false);
  let failure = $state<string | null>(null);

  const timerOf = (practiceId: number): number =>
    data.value?.active.find((p) => p.id === practiceId)?.timerMinutes ?? DEFAULT_TIMER_MINUTES;

  const targetOf = (row: TodayPracticeRow, slot: TodaySlot): Target => ({
    practiceId: row.practiceId,
    practiceName: row.practiceName,
    type: row.goal.type,
    timerMinutes: timerOf(row.practiceId),
    date: viewed,
    slot,
  });

  const noteOf = (target: Target): Dialog => ({
    kind: 'note',
    practiceId: target.practiceId,
    practiceName: target.practiceName,
    date: target.date,
    slotId: target.slot.slotId ?? NO_SLOT,
    text: target.slot.note ?? '',
  });

  /** Runs one change. A second one waits until the first is done; a failure is said, and nothing typed is lost. */
  async function run(work: () => Promise<Dialog | null>): Promise<void> {
    if (busy) return;
    busy = true;
    failure = null;
    try {
      dialog = await work();
    } catch (error) {
      console.error(error);
      failure = t('web_change_failed');
    } finally {
      busy = false;
    }
  }

  const close = () => (dialog = null);

  // What each question is about, while it is the one open.
  const answerTarget = $derived(dialog?.kind === 'answer' ? dialog.target : null);
  const malasTarget = $derived(dialog?.kind === 'malas' ? dialog.target : null);
  const minutesTarget = $derived(dialog?.kind === 'minutes' ? dialog.target : null);
  const noteDialog = $derived(dialog?.kind === 'note' ? dialog : null);

  function open(practiceId: number) {
    go({ name: 'practice', practiceId, from: TODAY });
  }

  /** A timed sitting is begun at its reminder time: it answers that time when it ends. */
  function begin(target: Target) {
    dialog = null;
    void startPracticeSitting(target.practiceId, { practiceId: target.practiceId, slotId: target.slot.slotId });
  }

  function openAnswer(row: TodayPracticeRow, slot: TodaySlot) {
    failure = null;
    dialog = { kind: 'answer', target: targetOf(row, slot) };
  }

  function chooseAnswer(target: Target, choice: AnswerChoice) {
    if (choice === 'begin') {
      begin(target);
    } else if (choice === 'minutes') {
      failure = null;
      dialog = { kind: 'minutes', target };
    } else if (choice === 'more') {
      // To the practice's page, where the next time is begun or counted.
      dialog = null;
      open(target.practiceId);
    } else if (choice === 'note') {
      failure = null;
      dialog = noteOf(target);
    } else if (choice === 'clear') {
      void run(async () => {
        await clearTime(target);
        return null;
      });
    } else if (choice === 'COMPLETED' && target.type === 'COUNT') {
      failure = null;
      dialog = { kind: 'malas', target };
    } else {
      void run(async () => {
        await answerTime(target, choice);
        // A "Yes" is followed by the question what was practised.
        return choice === 'COMPLETED' ? noteOf(target) : null;
      });
    }
  }

  /** The button of a row: begin, count the malas, say it is done, or add a time to an untimed practice. */
  function quick(row: TodayPracticeRow, action: Exclude<QuickAction, null>) {
    if (action === 'extra') {
      void run(async () => {
        const slotId = await addUntimedTime(row.practiceId, viewed);
        return { kind: 'note', practiceId: row.practiceId, practiceName: row.practiceName, date: viewed, slotId, text: '' };
      });
      return;
    }
    const slot = openSlotOf(row);
    if (!slot) return;
    const target = targetOf(row, slot);
    if (action === 'begin') {
      begin(target);
    } else if (action === 'malas') {
      failure = null;
      dialog = { kind: 'malas', target };
    } else {
      void run(async () => {
        await answerTime(target, 'COMPLETED');
        return noteOf(target);
      });
    }
  }

  function toggle(practiceId: number) {
    expanded = expanded.includes(practiceId) ? expanded.filter((id) => id !== practiceId) : [...expanded, practiceId];
  }

  function showDay(date: LocalDate | null) {
    expanded = [];
    failure = null;
    navigated = date;
  }

  const previousDay = () => showDay(addDays(viewed, -1));
  const nextDay = () => {
    const next = addDays(viewed, 1);
    showDay(next >= today() ? null : next);
  };

  function addReminder() {
    failure = null;
    const active = data.value?.active;
    if (!active) return;
    if (active.length === 0) {
      go({ name: 'editor', practiceId: null, from: TODAY, addsReminder: true });
    } else {
      dialog = { kind: 'choose' };
    }
  }

  function addReminderTo(practiceId: number) {
    dialog = null;
    go({ name: 'editor', practiceId, from: TODAY, addsReminder: true });
  }
</script>

<ScreenTopBar title={t('menu_reminders')}>
  {#snippet actions()}
    <button type="button" class="add" aria-label={t('today_add_reminder')} title={t('today_add_reminder')} onclick={addReminder}><Icon name="Add" /></button>
  {/snippet}
</ScreenTopBar>

<nav class="days" aria-label={t('menu_reminders')}>
  <button type="button" class="step" aria-label={t('today_previous_day')} onclick={previousDay}>
    <Icon name="ChevronStart" />
  </button>
  <div class="day">
    <p class="day-name">{dayLabel(viewed)}</p>
    {#if isPastDay}
      <button type="button" class="today-button" onclick={() => showDay(null)}>{t('today_back_to_today')}</button>
    {/if}
  </div>
  <button type="button" class="step" aria-label={t('today_next_day')} disabled={!isPastDay} onclick={nextDay}>
    <Icon name="ChevronEnd" />
  </button>
</nav>

{#if failure && !dialog}<p class="message" role="alert">{failure}</p>{/if}

{#if !shown}
  {#if loadFailed}
    <p class="message" role="alert">{t('web_load_failed')}</p>
  {:else}
    <progress class="loading" aria-label={t('menu_reminders')}></progress>
  {/if}
{:else if rows.length === 0}
  <div class="empty">
    <p>{isPastDay ? t('today_empty_past') : t('today_empty')}</p>
    {#if !isPastDay}
      <button type="button" class="primary" onclick={addReminder}>{t('today_add_reminder')}</button>
    {/if}
  </div>
{:else}
  <ul class="list">
    {#each rows as row (row.practiceId)}
      <TodayRow
        {row}
        {isPastDay}
        expanded={expanded.includes(row.practiceId)}
        {minuteNow}
        {busy}
        onOpen={() => open(row.practiceId)}
        onToggle={() => toggle(row.practiceId)}
        onAnswer={(slot) => openAnswer(row, slot)}
        onQuick={(action) => quick(row, action)}
      />
    {/each}
  </ul>
{/if}

{#if answerTarget}
  <AnswerDialog
    target={answerTarget}
    {isPastDay}
    {busy}
    {failure}
    onChoose={(choice) => answerTarget && chooseAnswer(answerTarget, choice)}
    onDone={close}
  />
{:else if malasTarget}
  <MalaDialog
    target={malasTarget}
    {busy}
    {failure}
    onDone={close}
    onSave={(malas, note) =>
      run(async () => {
        await saveMalas(malasTarget, malas, note);
        return null;
      })}
  />
{:else if minutesTarget}
  <MinutesDialog
    target={minutesTarget}
    {busy}
    {failure}
    onDone={close}
    onSave={(minutes, note) =>
      run(async () => {
        await saveMinutes(minutesTarget, minutes);
        await saveNote(minutesTarget.practiceId, minutesTarget.date, minutesTarget.slot.slotId ?? NO_SLOT, note);
        return null;
      })}
  />
{:else if noteDialog}
  <NoteDialog
    practiceName={noteDialog.practiceName}
    initial={noteDialog.text}
    {busy}
    {failure}
    onDone={close}
    onSave={(text) =>
      run(async () => {
        await saveNote(noteDialog.practiceId, noteDialog.date, noteDialog.slotId, text);
        return null;
      })}
  />
{:else if dialog?.kind === 'choose'}
  <TodayDialog title={t('today_choose_practice')} {busy} {failure} onDone={close}>
    <ul class="choices">
      {#each data.value?.active ?? [] as practice (practice.id)}
        <li>
          <button type="button" class="choice" onclick={() => addReminderTo(practice.id)}>{practice.name}</button>
        </li>
      {/each}
    </ul>
  </TodayDialog>
{/if}

<style>
  .primary,
  .today-button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 8px;
    background: none;
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  /* As the other buttons at the top right: the sign alone, in the middle of its place. */
  .add {
    display: grid;
    place-items: center;
    width: var(--dimen-compact-icon-button);
    height: var(--dimen-compact-icon-button);
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface-variant);
    cursor: pointer;
  }

  .primary {
    padding: 0 var(--space-lg);
    background: var(--primary);
    color: var(--on-primary);
  }

  .days {
    display: grid;
    grid-template-columns: auto 1fr auto;
    align-items: center;
    gap: var(--space-xs);
    padding: var(--space-sm) var(--space-sm) var(--space-md);
    background: var(--surface);
    color: var(--on-surface);
  }

  .step {
    display: grid;
    place-items: center;
    width: var(--dimen-min-touch-target);
    height: var(--dimen-min-touch-target);
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface);
    cursor: pointer;
  }

  .step:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  /* The way back to today is beside the date; under it only where there is no room. */
  .day {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: center;
    gap: var(--space-xs) var(--space-md);
    min-width: 0;
  }

  .day-name {
    margin: 0;
    font-size: var(--type-title-large, 1.375rem);
    text-align: center;
  }

  .today-button {
    min-height: 2.25rem;
    padding: 0 var(--space-sm);
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }

  .list {
    margin: 0;
    padding: 0 0 var(--space-xl);
    list-style: none;
  }

  .empty {
    display: grid;
    justify-items: start;
    gap: var(--space-md);
    padding: var(--space-lg);
  }

  .empty p {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .loading {
    display: block;
    width: 2.5rem;
    margin: var(--space-xxl) auto;
  }

  .message {
    margin: var(--space-md) var(--space-lg);
    padding: var(--space-md);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
    font-size: var(--type-body-medium);
  }

  .choices {
    display: grid;
    gap: var(--space-xs);
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .choice {
    min-height: 3.5rem;
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-highest, var(--surface-container));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
    text-align: start;
    cursor: pointer;
  }
</style>
