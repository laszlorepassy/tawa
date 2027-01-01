<script lang="ts">
  // The page of one practice, as the Kotlin app's PracticePage.kt: what is done today on top, then the facts and the
  // malas' times when they are counted, and at the foot the way to the counter. Its history is on the History screen.
  import { live, today } from '../../data/app-db.svelte';
  import { readPracticePage } from '../../data/practice-page';
  import type { LocalDate } from '../../domain/model';
  import { goalOfPractice } from '../../domain/today';
  import MoreButton from '../components/MoreButton.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import Icon from '../Icon.svelte';
  import { clockText } from '../practice/practice-texts';
  import { t } from '../i18n.svelte';
  import { LIGHT_SCHEME, contrastingInk, parseHex, practiceFill, toHex } from '../theme';
  import { back, go, openSubView } from '../nav.svelte';
  import type { Route } from '../routes';
  import NoteDialog from '../today/NoteDialog.svelte';
  import ChangeMalasDialog from './ChangeMalasDialog.svelte';
  import ChangeTimesDialog from './ChangeTimesDialog.svelte';
  import MalaRecords from './MalaRecords.svelte';
  import MantraCounter from './MantraCounter.svelte';
  import TodayCard from './TodayCard.svelte';
  import { countOneMantra, resetMala, saveDayNote, saveNoteOfSlot, setMalasOfDay, setTimesOf } from './page-actions';
  import { goalEstimateText, mantraSummary, sittingsTodaySentence, weekText } from './page-texts';
  import { createRunner } from './runner.svelte';

  let { practiceId, from, onBeginSitting }: {
    practiceId: number;
    /** The page the practice was opened from; Back returns to it. */
    from: Route;
    /** Begins a timed sitting of the practice. */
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

  /** The page itself, or the counter over it. */
  type View = 'page' | 'counter';
  let view = $state<View>('page');
  let closeView = $state.raw<() => void>(() => {});
  function show(next: View) {
    closeView = openSubView(() => (view = 'page'));
    view = next;
  }

  /** The question open now: the malas of a day, or the note of a finished one, as it was when it was opened. */
  type Dialog = { kind: 'times' } | { kind: 'malas'; date: LocalDate } | { kind: 'note'; date: LocalDate; slotId: number };
  let dialog = $state.raw<Dialog | null>(null);
  const changingMalas = $derived(dialog?.kind === 'malas' ? dialog : null);
  const noting = $derived(dialog?.kind === 'note' ? dialog : null);

  function open(next: Dialog) {
    runner.clearFailure();
    dialog = next;
  }
  function close() {
    dialog = null;
  }

  const saveMalas = async (date: LocalDate, malas: number, note: string | null) => {
    await setMalasOfDay(practiceId, date, malas);
    if (note !== null) await saveDayNote(practiceId, date, note);
    close();
  };

  const saveTimes = async (date: LocalDate, times: number, note: string | null) => {
    await setTimesOf(practiceId, date, times);
    if (note !== null) await saveDayNote(practiceId, date, note);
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

  const dailyGoal = $derived.by(() => {
    const target = page ? goalOfPractice(page.practice).target : 1;
    return target > 1 ? target : null;
  });
  const facts = $derived.by(() => {
    if (!page) return [];
    const items: { label: string | null; text: string }[] = [];
    if (page.row.week) items.push({ label: null, text: t('week_progress', page.row.week.done, page.row.week.target) });
    if (page.mantra) items.push({ label: null, text: mantraSummary(page.mantra, dailyGoal, page.today) });
    if (page.goalEstimate) items.push({ label: null, text: goalEstimateText(page.goalEstimate) });
    if (page.practice.practiceType === 'TIMED') items.push({ label: null, text: sittingsTodaySentence(page.row.done, page.row.goal.target) });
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

  const fill = $derived(practiceFill(page?.practice.colorArgb ?? 0, parseHex(LIGHT_SCHEME.surfaceContainer)));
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
    onReset={() => resetMala(practiceId)}
    onBack={closeView}
  />
{:else}
  <div class="page">
    <ScreenTopBar title={page.practice.name} onBack={() => back(from)}>
      {#snippet actions()}
        <MoreButton items={[{ label: t('practice_edit'), onClick: edit }]} />
      {/snippet}
    </ScreenTopBar>
    <div class="body">
      {#if page.practice.notes}<p class="description selectable">{page.practice.notes}</p>{/if}
      {#if runner.failure && !dialog}<p class="failure" role="alert">{runner.failure}</p>{/if}

      <section class="card">
        <TodayCard
          {page}
          {runner}
          {onBeginSitting}
          onMalas={() => open({ kind: 'malas', date: page.today })}
          onTimes={() => open({ kind: 'times' })}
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
    </div>

    {#if page.mantra}
      <!-- At the foot of the screen, apart from the keeping of the malas. -->
      <div class="foot">
        <button type="button" class="counter-bar" style:background={toHex(fill)} style:color={toHex(contrastingInk(fill))} onclick={() => show('counter')}>
          <Icon name="Beads" />
          <span>{t('mantras_counter')}</span>
          <Icon name="ChevronEnd" />
        </button>
      </div>
    {/if}
  </div>
{/if}

{#if page}
  {#if changingMalas && page.mantra}
    <ChangeMalasDialog
      mantra={page.mantra}
      days={page.days}
      initial={changingMalas.date}
      title={page.practice.name}
      {runner}
      onSave={saveMalas}
      onDone={close}
    />
  {/if}
  {#if dialog?.kind === 'times'}
    <ChangeTimesDialog
      days={page.days}
      practiceId={page.practice.id}
      today={page.today}
      title={page.practice.name}
      {runner}
      onSave={saveTimes}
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
  /* Fills the screen above the navigation bar, so that the counter's bar is at its foot. */
  .page {
    display: flex;
    flex-direction: column;
    min-height: calc(100dvh - var(--navigation-height, 0px));
  }

  .foot {
    position: sticky;
    bottom: var(--navigation-height, 0px);
    margin-top: auto;
    padding: var(--space-md) var(--space-lg);
    background: var(--background);
  }

  .counter-bar {
    display: flex;
    align-items: center;
    gap: var(--space-md);
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: var(--space-lg);
    border: 0;
    border-radius: 16px;
    font: inherit;
    font-size: var(--type-title-medium);
    text-align: start;
    cursor: pointer;
  }

  .counter-bar span {
    flex: 1;
  }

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

  .card {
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

</style>
