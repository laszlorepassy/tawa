<script lang="ts">
  import type { LocalDate, PracticeType } from '../../domain/model';
  import { practiceMonths, practiceWeeks, type PracticeDay, type PracticeOfDay } from '../../domain/stats';
  import { t } from '../i18n.svelte';
  import DayCard from './DayCard.svelte';
  import PracticeCalendar from './PracticeCalendar.svelte';
  import PracticeChart from './PracticeChart.svelte';
  import { amountText, monthTitle, rangeText } from './page-texts';

  // What was done of the practice: the chart, then the days in one of four views. Every day can be corrected, and a day
  // can be added to, from any of them.
  let { type, color, days, today, onChange, onAdd }: {
    type: PracticeType;
    color: number;
    days: PracticeDay[];
    today: LocalDate;
    onChange: (date: LocalDate, practice: PracticeOfDay) => void;
    onAdd: (date: LocalDate) => void;
  } = $props();

  type View = 'calendar' | 'days' | 'weeks' | 'months';
  let view = $state<View>('calendar');

  const weeks = $derived(practiceWeeks(days, 1));
  const months = $derived(practiceMonths(days));
</script>

<PracticeChart {type} {color} {days} {today} />

<div class="views">
  <button type="button" class="view" aria-pressed={view === 'calendar'} onclick={() => (view = 'calendar')}>{t('stats_view_calendar')}</button>
  <button type="button" class="view" aria-pressed={view === 'days'} onclick={() => (view = 'days')}>{t('stats_view_days')}</button>
  <button type="button" class="view" aria-pressed={view === 'weeks'} onclick={() => (view = 'weeks')}>{t('stats_view_weeks')}</button>
  <button type="button" class="view" aria-pressed={view === 'months'} onclick={() => (view = 'months')}>{t('stats_view_months')}</button>
  <button type="button" class="view add" onclick={() => onAdd(today)}>{t('stats_add_practice')}</button>
</div>

{#if view === 'calendar'}
  <PracticeCalendar {days} {today} {onChange} {onAdd} />
{:else if view === 'days'}
  {#if days.length === 0}
    <p class="hint">{t('stats_empty')}</p>
  {:else}
    <div class="list">
      {#each days as day (day.date)}
        {#each day.practices as practice (practice.practiceId)}
          <DayCard date={day.date} {practice} onChange={() => onChange(day.date, practice)} />
        {/each}
      {/each}
    </div>
  {/if}
{:else if view === 'weeks'}
  {#if weeks.length === 0}
    <p class="hint">{t('stats_empty')}</p>
  {:else}
    <div class="list">
      {#each weeks as period (period.first)}
        <article class="period">
          <h3 class="date">{rangeText(period.first, period.last)}</h3>
          {#each period.practices as practice (practice.practiceId)}
            <p class="amount">{amountText(practice) ?? ''}</p>
          {/each}
        </article>
      {/each}
    </div>
  {/if}
{:else if months.length === 0}
  <p class="hint">{t('stats_empty')}</p>
{:else}
  <div class="list">
    {#each months as period (period.first)}
      <article class="period">
        <h3 class="date">{monthTitle(period.first)}</h3>
        {#each period.practices as practice (practice.practiceId)}
          <p class="amount">{amountText(practice) ?? ''}</p>
        {/each}
      </article>
    {/each}
  </div>
{/if}

<style>
  .views {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-sm);
  }

  .view {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 999px;
    background: none;
    color: var(--on-surface-variant);
    font: inherit;
    cursor: pointer;
  }

  .view[aria-pressed='true'] {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }

  .view.add {
    border-color: transparent;
    background: var(--primary);
    color: var(--on-primary);
    font-weight: 500;
  }

  .list {
    display: grid;
    gap: var(--space-md);
  }

  .period {
    display: grid;
    gap: var(--space-xs);
    padding: var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container);
    color: var(--on-surface);
  }

  .date {
    margin: 0;
    font-size: var(--type-title-medium);
    font-weight: 500;
  }

  .amount,
  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }
</style>
