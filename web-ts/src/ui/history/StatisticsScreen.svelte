<script lang="ts">
  // The Statistics screen, as StatisticsScreen.kt: what was done, by day, week or month, or on a calendar. Each practice
  // chosen has its chart, which follows the view; a day can be corrected, and a forgotten one added to. The malas of a
  // counted practice open over the screen, and the notes can be searched.
  import { live, today } from '../../data/app-db.svelte';
  import type { PracticeRow } from '../../data/rows';
  import type { LocalDate } from '../../domain/model';
  import { onlyOf, practiceMonths, practiceWeeks, practicesOf, type PracticeOfDay } from '../../domain/stats';
  import Icon from '../Icon.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import PracticeDot from '../components/PracticeDot.svelte';
  import { t, type TextKey } from '../i18n.svelte';
  import { openSubView } from '../nav.svelte';
  import ChangeMalasDialog from '../page/ChangeMalasDialog.svelte';
  import DayAdditionDialog from '../page/DayAdditionDialog.svelte';
  import DayCorrectionDialog from '../page/DayCorrectionDialog.svelte';
  import DayList from '../page/DayList.svelte';
  import MantraDays from '../page/MantraDays.svelte';
  import NotesView from '../page/NotesView.svelte';
  import PeriodList from '../page/PeriodList.svelte';
  import PracticeCalendar from '../page/PracticeCalendar.svelte';
  import PracticeChart from '../page/PracticeChart.svelte';
  import { saveDayNote, setMalasOfDay } from '../page/page-actions';
  import { monthTitle, rangeText } from '../page/page-texts';
  import { createRunner } from '../page/runner.svelte';
  import PracticeChoiceDialog from './PracticeChoiceDialog.svelte';
  import { readStatistics } from './statistics-data';
  import { STATISTICS_VIEWS, chartStepOf, chosenOf, shownPractices, toggledChoice, withAdded, type StatisticsView } from './statistics-view';

  const VIEW_LABELS: Record<StatisticsView, TextKey> = {
    days: 'stats_view_days',
    weeks: 'stats_view_weeks',
    months: 'stats_view_months',
    calendar: 'stats_view_calendar',
  };

  let loadFailed = $state(false);
  // Reads every day again after each change; the day it is comes from `today()`, read before any `await`.
  const data = live((db) =>
    readStatistics(db, today()).then(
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
  const loaded = $derived(data.value);

  let view = $state<StatisticsView>('days');
  // Empty while every practice is shown.
  let chosenIds = $state<number[]>([]);

  const practices = $derived<PracticeOfDay[]>(loaded ? practicesOf(loaded.days) : []);
  const chosen = $derived(chosenOf(practices, chosenIds));
  const shown = $derived(shownPractices(practices, chosenIds));
  const shownDays = $derived(loaded ? onlyOf(loaded.days, new Set(shown.map((p) => p.practiceId))) : []);
  const step = $derived(chartStepOf(view));

  const mantraOf = (practiceId: number) => loaded?.mantras.find((m) => m.practiceId === practiceId) ?? null;
  /** Only the malas of a counted practice that is not archived can be changed. */
  const canChange = (practice: PracticeOfDay): boolean => practice.type !== 'COUNT' || mantraOf(practice.practiceId) !== null;

  /** The page over the screen: the notes, or the daily malas of one counted practice. */
  type Sub = { kind: 'notes' } | { kind: 'malas'; practiceId: number };
  let sub = $state.raw<Sub | null>(null);
  let closeSub = $state.raw<() => void>(() => {});
  function openSub(next: Sub) {
    closeSub = openSubView(() => (sub = null));
    sub = next;
  }
  const subMalas = $derived(sub?.kind === 'malas' ? mantraOf(sub.practiceId) : null);

  /** The question open now, with what it is about as it was when it was opened. */
  type Dialog =
    | { kind: 'correct'; date: LocalDate; practice: PracticeOfDay }
    | { kind: 'choose'; date: LocalDate }
    | { kind: 'add'; date: LocalDate; practice: PracticeRow }
    | { kind: 'malas'; date: LocalDate; practiceId: number };
  let dialog = $state.raw<Dialog | null>(null);
  const correcting = $derived(dialog?.kind === 'correct' ? dialog : null);
  const choosing = $derived(dialog?.kind === 'choose' ? dialog : null);
  const adding = $derived(dialog?.kind === 'add' ? dialog : null);
  const changingMalas = $derived(dialog?.kind === 'malas' ? dialog : null);
  const changingMantra = $derived(changingMalas ? mantraOf(changingMalas.practiceId) : null);

  const runner = createRunner();
  function open(next: Dialog) {
    runner.clearFailure();
    dialog = next;
  }
  const close = () => {
    dialog = null;
  };

  const saveMalas = async (practiceId: number, date: LocalDate, malas: number, note: string | null) => {
    await setMalasOfDay(practiceId, date, malas);
    if (note !== null) await saveDayNote(practiceId, date, note);
    close();
  };

  const correct = (date: LocalDate, practice: PracticeOfDay) => open({ kind: 'correct', date, practice });
</script>

{#if loaded === undefined}
  <ScreenTopBar title={t('menu_statistics')} />
  {#if loadFailed}
    <p class="state" role="alert">{t('web_load_failed')}</p>
  {:else}
    <progress class="loading" aria-label={t('menu_statistics')}></progress>
  {/if}
{:else if sub?.kind === 'notes'}
  <NotesView days={loaded.days} onBack={() => closeSub()} />
{:else if subMalas}
  <MantraDays
    mantra={subMalas}
    onBack={() => closeSub()}
    onChangeDay={(date) => open({ kind: 'malas', date, practiceId: subMalas.practiceId })}
  />
{:else}
  <ScreenTopBar title={t('menu_statistics')}>
    {#snippet actions()}
      <button type="button" class="icon" aria-label={t('notes_search')} onclick={() => openSub({ kind: 'notes' })}>
        <Icon name="Search" />
      </button>
    {/snippet}
  </ScreenTopBar>

  <div class="body">
    <div class="chips" role="group" aria-label={t('menu_statistics')}>
      {#each STATISTICS_VIEWS as item (item)}
        <button type="button" class="chip" aria-pressed={view === item} onclick={() => (view = item)}>{t(VIEW_LABELS[item])}</button>
      {/each}
    </div>

    {#if practices.length > 1}
      <div class="practices" role="group" aria-label={t('stats_all_practices')}>
        <button type="button" class="chip" aria-pressed={chosen.length === 0} onclick={() => (chosenIds = [])}>
          {t('stats_all_practices')}
        </button>
        {#each practices as practice (practice.practiceId)}
          <button
            type="button"
            class="chip"
            aria-pressed={chosen.includes(practice)}
            onclick={() => (chosenIds = toggledChoice(practices, chosenIds, practice.practiceId))}
          >
            <PracticeDot color={practice.colorArgb} />
            {practice.name}
          </button>
        {/each}
      </div>
    {/if}

    {#if view === 'calendar'}
      <PracticeCalendar days={shownDays} today={loaded.today} onChange={correct} onAdd={(date) => open({ kind: 'choose', date })} {canChange} />
    {:else if shownDays.length === 0}
      <p class="hint">{t('stats_empty')}</p>
    {:else}
      {#each shown as practice (practice.practiceId)}
        <PracticeChart
          name={practice.name}
          type={practice.type}
          color={practice.colorArgb}
          days={onlyOf(shownDays, new Set([practice.practiceId]))}
          today={loaded.today}
          step={step ?? undefined}
          onOpenMalas={mantraOf(practice.practiceId) ? () => openSub({ kind: 'malas', practiceId: practice.practiceId }) : undefined}
        />
      {/each}
      {#if view === 'days'}
        <DayList days={shownDays} {canChange} onChange={correct} />
      {:else if view === 'weeks'}
        <PeriodList periods={practiceWeeks(shownDays, 1)} title={(period) => rangeText(period.first, period.last)} />
      {:else}
        <PeriodList periods={practiceMonths(shownDays)} title={(period) => monthTitle(period.first)} />
      {/if}
    {/if}
  </div>
{/if}

{#if loaded}
  {#if correcting}
    <DayCorrectionDialog
      practice={correcting.practice}
      date={correcting.date}
      mantra={mantraOf(correcting.practice.practiceId)}
      days={loaded.days}
      {runner}
      onDone={close}
    />
  {/if}
  {#if choosing}
    <PracticeChoiceDialog practices={loaded.active} onChoose={(practice) => open({ kind: 'add', date: choosing.date, practice })} onDone={close} />
  {/if}
  {#if adding}
    <DayAdditionDialog
      practice={adding.practice}
      date={adding.date}
      {runner}
      onDone={close}
      onSaved={() => (chosenIds = withAdded(chosenIds, adding.practice.id))}
    />
  {/if}
  {#if changingMalas}
    {#if changingMantra}
      <ChangeMalasDialog
        mantra={changingMantra}
        initial={changingMalas.date}
        title={changingMantra.name}
        {runner}
        days={loaded.days}
        onSave={(date, malas, note) => saveMalas(changingMantra.practiceId, date, malas, note)}
        onDone={close}
      />
    {/if}
  {/if}
{/if}

<style>
  .body {
    display: grid;
    gap: var(--space-lg);
    padding: var(--space-md) var(--space-lg) var(--space-xl);
  }

  .chips,
  .practices {
    display: flex;
    gap: var(--space-sm);
  }

  .chips {
    flex-wrap: wrap;
  }

  /* One row, scrolled sideways, so that many practices leave room for what is below. */
  .practices {
    overflow-x: auto;
    padding-bottom: var(--space-xxs, 2px);
  }

  .chip {
    display: inline-flex;
    flex: none;
    align-items: center;
    gap: var(--space-xs);
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    color: var(--on-surface-variant);
    font: inherit;
    white-space: nowrap;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .chip[aria-pressed='true'] {
    background: var(--primary);
    color: var(--on-primary);
  }

  .icon {
    display: grid;
    place-items: center;
    flex: none;
    width: var(--dimen-compact-icon-button);
    height: var(--dimen-compact-icon-button);
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface-variant);
    cursor: pointer;
  }

  .hint,
  .state {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .state {
    padding: var(--space-lg);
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
