<script lang="ts">
  import type { LocalDate } from '../../domain/model';
  import type { MantraStats } from '../../domain/stats';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { language, plural, t } from '../i18n.svelte';
  import { weekdayName } from '../weekday';
  import { malasText } from '../practice/practice-texts';
  import { dayTitle } from './page-texts';

  // The malas of the practice day by day: the last week as bars, then every day with malas, newest first. A tap on a
  // day changes its number.
  let { mantra, onBack, onChangeDay }: {
    mantra: MantraStats;
    onBack: () => void;
    onChangeDay: (date: LocalDate) => void;
  } = $props();

  const most = $derived(Math.max(1, ...mantra.days.map((day) => day.malas)));
  const week = $derived(mantra.days.reduce((sum, day) => sum + day.malas, 0));
  const weekday = (date: LocalDate): string =>
    weekdayName(new Date(`${date}T12:00:00`), language(), { weekday: 'short' });
</script>

<ScreenTopBar title={t('mantras_days')} {onBack} />
<div class="body">
  <p class="name">{mantra.name}</p>
  <div class="week" role="img" aria-label={`${t('practice_week')}: ${malasText(week)}`}>
    {#each mantra.days as day (day.date)}
      <div class="bar">
        <span class="value">{day.malas}</span>
        <div class="column">
          <div class={['fill', day.malas === 0 && 'empty']} style:height={`${Math.max(2, (48 * day.malas) / most)}px`}></div>
        </div>
        <span class="label">{weekday(day.date)}</span>
      </div>
    {/each}
  </div>
  <p class="hint">{t('practice_week')}: {malasText(week)}</p>
  <ul class="history">
    {#each mantra.history as day (day.date)}
      <li>
        <button type="button" class="row" onclick={() => onChangeDay(day.date)}>
          <span>{dayTitle(day.date)}</span>
          <span class="malas">{plural('markdown_malas', day.malas, day.malas)}</span>
        </button>
      </li>
    {/each}
  </ul>
</div>

<style>
  .body {
    display: grid;
    gap: var(--space-md);
    padding: var(--space-lg);
  }

  .name {
    margin: 0;
    font-size: var(--type-title-medium);
  }

  .week {
    display: flex;
    align-items: flex-end;
    gap: var(--space-xs);
    padding: var(--space-md) 0;
  }

  .bar {
    display: grid;
    flex: 1;
    justify-items: center;
    gap: var(--space-xxs, 2px);
    min-width: 0;
  }

  .column {
    display: flex;
    align-items: flex-end;
    width: 100%;
    height: 48px;
  }

  .fill {
    width: 100%;
    border-radius: 4px 4px 0 0;
    background: var(--primary);
  }

  .fill.empty {
    background: var(--surface-container-highest);
  }

  .value,
  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-label-small);
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .history {
    display: grid;
    gap: var(--space-xs);
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .row {
    display: flex;
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    justify-content: space-between;
    align-items: center;
    gap: var(--space-md);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container);
    color: var(--on-surface);
    font: inherit;
    text-align: start;
    cursor: pointer;
  }

  .malas {
    color: var(--on-surface-variant);
    white-space: nowrap;
  }
</style>
