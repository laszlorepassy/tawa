<script lang="ts">
  import type { LocalDate } from '../../domain/model';
  import type { PracticeDay, PracticeOfDay } from '../../domain/stats';
  import DayCard from './DayCard.svelte';

  // Every practice of every day, newest day first, each with its button to change it where that is allowed.
  let { days, canChange = () => true, onChange }: {
    days: PracticeDay[];
    /** Whether a practice of a day can be changed; one that cannot shows no change button. */
    canChange?: (practice: PracticeOfDay) => boolean;
    onChange?: (date: LocalDate, practice: PracticeOfDay) => void;
  } = $props();
</script>

<div class="list">
  {#each days as day (day.date)}
    {#each day.practices as practice (practice.practiceId)}
      <DayCard
        date={day.date}
        {practice}
        onChange={onChange && canChange(practice) ? () => onChange(day.date, practice) : undefined}
      />
    {/each}
  {/each}
</div>

<style>
  .list {
    display: grid;
    gap: var(--space-md);
  }
</style>
