<script lang="ts">
  // The page of one practice, as the Kotlin app's PracticePage.kt: what is done today on top, then the facts, the malas
  // when they are counted, and under them everything there has been of the practice: the chart, the days, the weeks,
  // the months and the calendar, with the notes and the corrections. Starting a timed sitting is a later task.
  import { live, today } from '../../data/app-db.svelte';
  import { readPracticePage } from '../../data/practice-page';
  import type { LocalDate } from '../../domain/model';
  import { goalOfPractice } from '../../domain/today';
  import type { PracticeOfDay } from '../../domain/stats';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { clockText } from '../practice/practice-texts';
  import { t } from '../i18n.svelte';
  import { back, go, openSubView } from '../nav.svelte';
  import type { Route } from '../routes';
  import NoteDialog from '../today/NoteDialog.svelte';
  import ChangeMalasDialog from './ChangeMalasDialog.svelte';
  import DayAdditionDialog from './DayAdditionDialog.svelte';
  import DayCorrectionDialog from './DayCorrectionDialog.svelte';
  import History from './History.svelte';
  import MalaRecords from './MalaRecords.svelte';
  import MantraCounter from './MantraCounter.svelte';
  import MantraDays from './MantraDays.svelte';
  import NotesView from './NotesView.svelte';
  import TodayCard from './TodayCard.svelte';
  import { countOneMantra, saveNoteOfSlot, setMalasOfDay } from './page-actions';
  import { weekText } from './page-texts';
  import { createRunner } from './runner.svelte';

  let { practiceId, from, onBeginSitting }: {
    practiceId: number;
    /** The page the practice was opened from; Back returns to it. */
    from: Route;
    /** Where a timed sitting is begun: a placeholder until the timer is built. */
    onBeginSitting: (practiceId: number) => void;
  } = $props();

  let loadFailed = $state(false);
  // Reads the practice again after every change; `null` when it is gone or archived.
  const data = live((db) =>
    readPracticePage(db, practiceId, today()).then(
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
  const page = $derived(data.value);

  const runner = createRunner();

  /** The parts of the page: the practice itself, or one of the counter's and the mantra screens. */
  type View = 'page' | 'counter' | 'days' | 'notes';
  let view = $state<View>('page');
  let closeView = $state.raw<() => void>(() => {});
  function show(next: View) {
    closeView = openSubView(() => (view = 'page'));
    view = next;
  }

  /** The question open now, with what it is about as it was when it was opened. */
  type Dialog =
    | { kind: 'correct'; date: LocalDate; practice: PracticeOfDay }
    | { kind: 'add'; date: LocalDate }
    | { kind: 'malas'; date: LocalDate }
    | { kind: 'note'; date: LocalDate; slotId: number };
  let dialog = $state.raw<Dialog | null>(null);
  const correcting = $derived(dialog?.kind === 'correct' ? dialog : null);
  const adding = $derived(dialog?.kind === 'add' ? dialog : null);
  const changingMalas = $derived(dialog?.kind === 'malas' ? dialog : null);
  const noting = $derived(dialog?.kind === 'note' ? dialog : null);

  function open(next: Dialog) {
    runner.clearFailure();
    dialog = next;
  }
  function close() {
    dialog = null;
  }

  const saveMalas = async (date: LocalDate, malas: number) => {
    await setMalasOfDay(practiceId, date, malas);
    close();
  };

  const saveNote = (text: string) => {
    const current = noting;
    if (!current) return;
    void runner.run(async () => {
      await saveNoteOfSlot(practiceId, current.date, current.slotId, text);
      close();
    });
  };

  function edit() {
    go({ name: 'editor', practiceId, from: { name: 'practice', practiceId, from }, addsReminder: false });
  }

  const facts = $derived.by(() => {
    if (!page) return [];
    const items: { label: string | null; text: string }[] = [];
    if (page.row.week) items.push({ label: null, text: t('week_progress', page.row.week.done, page.row.week.target) });
    if (page.practice.practiceType !== 'COUNT') items.push({ label: t('practice_week'), text: weekText(page.days, page.today) });
    const times = page.slots
      .filter((s) => s.enabled)
      .map((s) => s.minuteOfDay)
      .sort((a, b) => a - b)
      .map(clockText)
      .join(', ');
    items.push({ label: t('menu_reminders'), text: times === '' ? t('practice_no_reminder') : times });
    return items;
  });

  const dailyGoal = $derived.by(() => {
    const target = page ? goalOfPractice(page.practice).target : 1;
    return target > 1 ? target : null;
  });
</script>

{#if page === undefined}
  {#if loadFailed}
    <ScreenTopBar title={t('menu_practices')} onBack={() => back(from)} />
    <p class="state" role="alert">{t('web_load_failed')}</p>
  {:else}
    <progress class="loading" aria-label={t('menu_practices')}></progress>
  {/if}
{:else if page === null}
  <ScreenTopBar title={t('menu_practices')} onBack={() => back(from)} />
  <p class="state" role="alert">{t('web_practice_not_found')}</p>
{:else if view === 'counter' && page.mantra}
  <MantraCounter
    mantra={page.mantra}
    today={page.today}
    {dailyGoal}
    onCount={() => countOneMantra(practiceId, page.today)}
    onBack={closeView}
  />
{:else if view === 'days' && page.mantra}
  <MantraDays mantra={page.mantra} onBack={closeView} onChangeDay={(date) => open({ kind: 'malas', date })} />
{:else if view === 'notes'}
  <NotesView days={page.days} onBack={closeView} />
{:else}
  <ScreenTopBar title={page.practice.name} onBack={() => back(from)}>
    {#snippet actions()}
      <button type="button" class="text-action" onclick={edit}>{t('practice_edit')}</button>
    {/snippet}
  </ScreenTopBar>
  <div class="body">
    {#if page.practice.notes}<p class="description">{page.practice.notes}</p>{/if}
    {#if runner.failure && !dialog}<p class="failure" role="alert">{runner.failure}</p>{/if}

    <section class="card">
      <h2 class="heading">{t('practice_facts_today')}</h2>
      <TodayCard
        {page}
        {runner}
        {onBeginSitting}
        onCounter={() => show('counter')}
        onDays={() => show('days')}
        onMalas={() => open({ kind: 'malas', date: page.today })}
        onFinished={(slotId) => open({ kind: 'note', date: page.today, slotId })}
      />
    </section>

    <section class="card low">
      <ul class="facts">
        {#each facts as fact, index (index)}
          <li>
            {#if fact.label}<span class="label">{fact.label}</span>{/if}
            <span>{fact.text}</span>
          </li>
        {/each}
      </ul>
    </section>

    {#if page.mantra}<MalaRecords records={page.records} today={page.today} />{/if}

    <section class="history">
      <div class="history-head">
        <h2 class="heading">{t('menu_statistics')}</h2>
        <button type="button" class="secondary" onclick={() => show('notes')}>{t('notes_title')}</button>
      </div>
      <History
        type={page.practice.practiceType}
        color={page.practice.colorArgb}
        days={page.days}
        today={page.today}
        onChange={(date, practice) => open({ kind: 'correct', date, practice })}
        onAdd={(date) => open({ kind: 'add', date })}
      />
    </section>
  </div>
{/if}

{#if page}
  {#if correcting}
    <DayCorrectionDialog practice={correcting.practice} date={correcting.date} mantra={page.mantra} {runner} onDone={close} />
  {/if}
  {#if adding}
    <DayAdditionDialog practice={page.practice} date={adding.date} {runner} onDone={close} />
  {/if}
  {#if changingMalas && page.mantra}
    <ChangeMalasDialog
      mantra={page.mantra}
      initial={changingMalas.date}
      title={page.practice.name}
      {runner}
      onSave={saveMalas}
      onDone={close}
    />
  {/if}
  {#if noting}
    <NoteDialog
      practiceName={page.practice.name}
      initial=""
      busy={runner.busy}
      failure={runner.failure}
      onDone={close}
      onSave={saveNote}
    />
  {/if}
{/if}

<style>
  .body {
    display: grid;
    gap: var(--space-lg);
    padding: var(--space-md) var(--space-lg) var(--space-xl);
  }

  .description {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
    white-space: pre-line;
    overflow-wrap: anywhere;
  }

  .card,
  .history {
    display: grid;
    gap: var(--space-md);
    padding: var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container);
    color: var(--on-surface);
  }

  .card.low {
    background: var(--surface-container-low);
  }

  .heading {
    margin: 0;
    font-size: var(--type-title-medium);
    font-weight: 500;
  }

  .history-head {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-sm);
  }

  .facts {
    display: grid;
    gap: var(--space-sm);
    margin: 0;
    padding: 0;
    list-style: none;
    font-size: var(--type-body-large);
  }

  .facts li {
    display: grid;
    gap: var(--space-xxs, 2px);
  }

  .facts .label {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .failure,
  .state {
    margin: 0;
    padding: var(--space-md) var(--space-lg);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
    font-size: var(--type-body-medium);
  }

  .state {
    background: none;
    color: var(--on-surface);
    font-size: var(--type-body-large);
    text-align: center;
  }

  .loading {
    display: block;
    width: 2.5rem;
    margin: var(--space-xl) auto;
  }

  .text-action,
  .secondary {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 999px;
    background: none;
    color: var(--primary);
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }

  .text-action {
    border: 0;
  }
</style>
