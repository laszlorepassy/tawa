<script lang="ts">
  import { CHART_BARS, amountOf, chartBars, measuresOf, type ChartMeasure, type ChartStep } from '../../domain/chart';
  import type { LocalDate, PracticeType } from '../../domain/model';
  import type { PracticeDay } from '../../domain/stats';
  import { DARK_SCHEME, LIGHT_SCHEME, parseHex, practiceColorOn, toHex } from '../theme';
  import PracticeDot from '../components/PracticeDot.svelte';
  import { t } from '../i18n.svelte';
  import { barAmountText, barLabel, measureLabel, weekdayLabel } from './page-texts';

  // The last days, weeks or months of a practice as bars, under its name and what is counted. The step and the measure are chosen with the buttons above,
  // unless the step is given: then it is the view's, as on the Statistics screen. `onOpenMalas` leads to the malas of
  // each day of a counted practice.
  let { name, type, color, days, today, step: fixedStep, onOpenMalas }: {
    name: string;
    type: PracticeType;
    color: number;
    days: PracticeDay[];
    today: LocalDate;
    step?: ChartStep;
    onOpenMalas?: () => void;
  } = $props();

  const onLight = $derived(toHex(practiceColorOn(color, parseHex(LIGHT_SCHEME.surfaceContainer))));
  const onDark = $derived(toHex(practiceColorOn(color, parseHex(DARK_SCHEME.surfaceContainer))));

  const measures = $derived(measuresOf(type, days));
  let chosenStep = $state<ChartStep>('DAY');
  const step = $derived(fixedStep ?? chosenStep);
  let picked = $state<ChartMeasure | null>(null);
  const measure = $derived<ChartMeasure>(picked !== null && measures.includes(picked) ? picked : (measures[0] ?? 'TIMES'));

  const bars = $derived(chartBars(days, step, today, 1, CHART_BARS[step]));
  const amounts = $derived(bars.map((bar) => amountOf(bar, measure)));
  const most = $derived(Math.max(1, ...amounts));
  const anything = $derived(bars.some((bar) => amountOf(bar, measure) > 0));
  const spoken = $derived(
    bars
      .filter((bar) => amountOf(bar, measure) > 0)
      .map((bar) => `${barLabel(bar.first, step)}: ${barAmountText(amountOf(bar, measure), measure)}`)
      .join('; '),
  );

  // Where the bars do not fit, the chart opens at the newest.
  let strip = $state<HTMLElement>();
  $effect(() => {
    if (strip && bars.length > 0) strip.scrollLeft = strip.scrollWidth;
  });

  const STEPS: { id: ChartStep; label: 'stats_view_days' | 'stats_view_weeks' | 'stats_view_months' }[] = [
    { id: 'DAY', label: 'stats_view_days' },
    { id: 'WEEK', label: 'stats_view_weeks' },
    { id: 'MONTH', label: 'stats_view_months' },
  ];
</script>

<section class="chart" style:--light={onLight} style:--dark={onDark}>
  <header class="heading">
    <h3 class="title"><PracticeDot {color} />{name}</h3>
    <p class="counted">{measureLabel(measure)}</p>
  </header>
  {#if fixedStep === undefined}
    <div class="chips">
      {#each STEPS as item (item.id)}
        <button type="button" class="chip" aria-pressed={step === item.id} onclick={() => (chosenStep = item.id)}>{t(item.label)}</button>
      {/each}
    </div>
  {/if}
  {#if onOpenMalas}
    <div class="chips">
      <button type="button" class="chip" onclick={onOpenMalas}>{t('mantras_days')}</button>
    </div>
  {/if}
  {#if measures.length > 1}
    <div class="chips">
      {#each measures as item (item)}
        <button type="button" class="chip" aria-pressed={measure === item} onclick={() => (picked = item)}>{measureLabel(item)}</button>
      {/each}
    </div>
  {/if}
  {#if anything}
    <div class="bars" bind:this={strip} role="img" aria-label={spoken}>
      {#each bars as bar, index (bar.first)}
        <div class="bar">
          <span class="value">{amounts[index] > 0 ? amounts[index] : ''}</span>
          <div class="column">
            <div class={['fill', amounts[index] === 0 && 'empty']} style:height={`${Math.max(2, (80 * amounts[index]) / most)}px`}></div>
          </div>
          <span class="label">{barLabel(bar.first, step)}</span>
          {#if step === 'DAY'}<span class="label">{weekdayLabel(bar.first)}</span>{/if}
        </div>
      {/each}
    </div>
  {:else}
    <p class="empty">{t('stats_chart_empty')}</p>
  {/if}
</section>

<style>
  .chart {
    display: grid;
    gap: var(--space-md);
    padding: var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container);
    color: var(--on-surface);
  }

  .title {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    min-width: 0;
    overflow-wrap: anywhere;
    margin: 0;
    font-size: var(--type-title-medium);
    font-weight: 500;
  }

  .counted {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .chips {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-sm);
  }

  .chip {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 999px;
    background: none;
    color: var(--on-surface-variant);
    font: inherit;
    cursor: pointer;
  }

  .chip[aria-pressed='true'] {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }

  .bars {
    display: flex;
    align-items: flex-end;
    gap: var(--space-xs);
    overflow-x: auto;
  }

  .bar {
    display: grid;
    flex: 1 0 2rem;
    justify-items: center;
    gap: var(--space-xxs, 2px);
    min-width: 0;
  }

  .column {
    display: flex;
    align-items: flex-end;
    width: 100%;
    height: 80px;
  }

  .fill {
    width: 100%;
    max-width: 36px;
    margin: 0 auto;
    border-radius: 4px 4px 0 0;
    background: light-dark(var(--light), var(--dark));
  }

  .fill.empty {
    background: var(--surface-container-highest);
  }

  .value,
  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-label-small);
    white-space: nowrap;
  }

  .empty {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }
</style>
