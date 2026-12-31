<script lang="ts">
  import type { PracticePeriod } from '../../domain/stats';
  import PracticeDot from '../components/PracticeDot.svelte';
  import { amountText } from './page-texts';

  // The totals of each week or month: its title, then what was done of each practice in it.
  let { periods, title }: { periods: PracticePeriod[]; title: (period: PracticePeriod) => string } = $props();
</script>

<div class="list">
  {#each periods as period (period.first)}
    <article class="period">
      <h3 class="date">{title(period)}</h3>
      {#each period.practices as practice (practice.practiceId)}
        <p class="amount"><PracticeDot color={practice.colorArgb} /> {practice.name}: {amountText(practice) ?? ''}</p>
      {/each}
    </article>
  {/each}
</div>

<style>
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

  .amount {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }
</style>
