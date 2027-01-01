<script lang="ts">
  import { untrack } from 'svelte';
  import { addDays } from '../../domain/dates';
  import type { LocalDate } from '../../domain/model';
  import { calendarWeeks, type PracticeDay, type PracticeOfDay } from '../../domain/stats';
  import Icon from '../Icon.svelte';
  import { language, t } from '../i18n.svelte';
  import { weekdayName } from '../weekday';
  import DayCard from './DayCard.svelte';
  import { dayTitle, monthTitle } from './page-texts';

  // A month at a time: the days with something done are filled, and a tap on a day shows it below. A day that is not
  // today or before can be chosen too, to add what was forgotten.
  let { days, today, onChange, onAdd, canChange = () => true }: {
    days: PracticeDay[];
    today: LocalDate;
    onChange: (date: LocalDate, practice: PracticeOfDay) => void;
    onAdd: (date: LocalDate) => void;
    /** Whether a practice of a day can be changed; one that cannot shows no change button. */
    canChange?: (practice: PracticeOfDay) => boolean;
  } = $props();

  const FIRST_DAY = 1;
  /** How far back a forgotten day can be added: ten years, as in the Kotlin app. */
  const YEARS_BACK_DAYS = 3652;

  const byDate = $derived(new Map(days.map((d) => [d.date, d])));
  const monthOf = (date: LocalDate): string => date.slice(0, 7);
  const shift = (month: string, by: number): string => {
    const [year = 1970, mon = 1] = month.split('-').map(Number);
    return new Date(Date.UTC(year, mon - 1 + by, 1)).toISOString().slice(0, 7);
  };
  const earliest = $derived([monthOf(days.at(-1)?.date ?? today), monthOf(addDays(today, -YEARS_BACK_DAYS)), monthOf(today)].sort()[0] ?? monthOf(today));
  const latest = $derived([monthOf(days[0]?.date ?? today), monthOf(today)].sort().at(-1) ?? monthOf(today));

  let month = $state(untrack(() => monthOf(today)));
  let chosen = $state<LocalDate | null>(null);
  /** The chosen day, when something was done on it. */
  const chosenDay = $derived(chosen === null ? undefined : byDate.get(chosen));
  /** The chosen day, when it is not after today: a forgotten day can be added to it. */
  const addableDay = $derived(chosen !== null && chosen <= today ? chosen : null);

  const weeks = $derived(calendarWeeks(Number(month.slice(0, 4)), Number(month.slice(5, 7)), FIRST_DAY));
  const weekdays = Array.from({ length: 7 }, (_, index) =>
    weekdayName(new Date(Date.UTC(2024, 0, 1 + index)), language(), { weekday: 'short', timeZone: 'UTC' }),
  );

  const move = (by: number) => {
    month = shift(month, by);
    chosen = null;
  };
</script>

<div class="calendar">
  <div class="head">
    <button type="button" class="nav" disabled={month <= earliest} aria-label={t('stats_previous_month')} onclick={() => move(-1)}>
      <Icon name="ChevronStart" />
    </button>
    <h3 class="month">{monthTitle(`${month}-01`)}</h3>
    <button type="button" class="nav" disabled={month >= latest} aria-label={t('stats_next_month')} onclick={() => move(1)}>
      <Icon name="ChevronEnd" />
    </button>
  </div>
  <div class="grid">
    {#each weekdays as name (name)}
      <span class="weekday" aria-hidden="true">{name}</span>
    {/each}
    {#each weeks as week, weekIndex (weekIndex)}
      {#each week as date, dayIndex (dayIndex)}
        {#if date === null}
          <span class="cell"></span>
        {:else}
          <button
            type="button"
            class={['cell day', byDate.has(date) && 'done', date === today && 'today']}
            aria-pressed={chosen === date}
            aria-label={dayTitle(date)}
            disabled={date > today}
            onclick={() => (chosen = date)}
          >
            {Number(date.slice(8))}
          </button>
        {/if}
      {/each}
    {/each}
  </div>
  {#if chosen === null}
    <p class="hint">{t('stats_calendar_hint')}</p>
  {:else}
    {#if chosenDay}
      {#each chosenDay.practices as practice (practice.practiceId)}
        <DayCard
          date={chosenDay.date}
          {practice}
          onChange={canChange(practice) ? () => onChange(chosenDay.date, practice) : undefined}
        />
      {/each}
    {:else}
      <p class="hint">{t('stats_day_empty')}</p>
    {/if}
    {#if addableDay}
      <button type="button" class="add" onclick={() => onAdd(addableDay)}>{t('stats_add_practice')}</button>
    {/if}
  {/if}
</div>

<style>
  .calendar {
    display: grid;
    gap: var(--space-md);
  }

  .head {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
  }

  .month {
    flex: 1;
    margin: 0;
    text-align: center;
    font-size: var(--type-title-medium);
    font-weight: 500;
  }

  .nav {
    display: grid;
    place-items: center;
    width: var(--dimen-min-touch-target);
    height: var(--dimen-min-touch-target);
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--primary);
    cursor: pointer;
  }

  .nav:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  .grid {
    display: grid;
    grid-template-columns: repeat(7, minmax(0, 1fr));
    gap: var(--space-xxs, 2px);
    justify-items: center;
  }

  .weekday {
    color: var(--on-surface-variant);
    font-size: var(--type-label-medium);
  }

  .cell {
    display: grid;
    place-items: center;
    width: 100%;
    max-width: 2.75rem;
    aspect-ratio: 1;
  }

  .day {
    padding: 0;
    border: 0;
    border-radius: 50%;
    background: none;
    color: var(--on-surface-variant);
    font: inherit;
    cursor: pointer;
  }

  .day.done {
    background: var(--primary-container);
    color: var(--on-primary-container);
  }

  .day.today {
    outline: 1px solid var(--outline);
  }

  .day[aria-pressed='true'] {
    background: var(--primary);
    color: var(--on-primary);
  }

  .day:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .add {
    justify-self: start;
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
</style>
