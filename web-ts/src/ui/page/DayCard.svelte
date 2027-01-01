<script lang="ts">
  import type { LocalDate } from '../../domain/model';
  import type { PracticeOfDay } from '../../domain/stats';
  import PracticeDot from '../components/PracticeDot.svelte';
  import { amountText, changeLabelOf, dayTitle, sittingsText } from './page-texts';

  // One day of the practice: what was done on it, its sittings and their notes, and the button that changes it.
  let { date, practice, onChange }: { date: LocalDate; practice: PracticeOfDay; onChange?: () => void } = $props();

  const amount = $derived(amountText(practice));
  const sittings = $derived(sittingsText(practice));
</script>

<article class="day">
  <h3 class="date">{dayTitle(date)}</h3>
  <div class="line">
    <PracticeDot color={practice.colorArgb} />
    <div class="texts">
      <p class="name">{practice.name}</p>
      {#if amount}<p class="amount">{amount}</p>{/if}
      {#if sittings}<p class="sittings">{sittings}</p>{/if}
      {#each practice.sittings as sitting, index (index)}
        {#if sitting.note}<p class="note selectable">{sitting.note}</p>{/if}
      {/each}
    </div>
  </div>
  {#if onChange}
    <button type="button" class="change" onclick={onChange}>{changeLabelOf(practice.type)}</button>
  {/if}
</article>

<style>
  .name {
    margin: 0;
    overflow-wrap: anywhere;
    font-weight: 500;
  }

  .day {
    display: grid;
    gap: var(--space-sm);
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

  .line {
    display: flex;
    gap: var(--space-sm);
    align-items: flex-start;
  }

  .texts {
    display: grid;
    gap: var(--space-xxs, 2px);
    min-width: 0;
  }

  p {
    margin: 0;
    overflow-wrap: anywhere;
  }

  .amount {
    font-size: var(--type-body-large);
  }

  .sittings {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .note {
    font-style: italic;
    white-space: pre-line;
    font-size: var(--type-body-medium);
  }

  .change {
    justify-self: start;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    color: var(--primary);
    font: inherit;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }
</style>
