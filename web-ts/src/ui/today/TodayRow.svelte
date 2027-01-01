<script lang="ts">
  import type { EntryStatus } from '../../domain/model';
  import { isGoalMet, type TodayPracticeRow, type TodaySlot } from '../../domain/today';
  import PracticeDot from '../components/PracticeDot.svelte';
  import PracticeRowGround from '../components/PracticeRowGround.svelte';
  import Icon from '../Icon.svelte';
  import { t, type TextKey } from '../i18n.svelte';
  import { quickActionOf, sortedSlots, type QuickAction } from './today-data';
  import { markOf, singleSlotLine, statusText, summaryText, timeText } from './today-texts';

  // One practice of Today. A practice with one reminder time is a line with its answer; one with several has the
  // times under it, which open when asked. Every action is a visible button, so nothing waits for a gesture.
  let { row, isPastDay, expanded, minuteNow, busy, onOpen, onToggle, onAnswer, onQuick }: {
    row: TodayPracticeRow;
    isPastDay: boolean;
    expanded: boolean;
    minuteNow: number;
    busy: boolean;
    onOpen: () => void;
    onToggle: () => void;
    onAnswer: (slot: TodaySlot) => void;
    onQuick: (action: Exclude<QuickAction, null>) => void;
  } = $props();

  const QUICK_LABELS: Record<Exclude<QuickAction, null>, TextKey> = {
    begin: 'timer_begin',
    malas: 'today_answer_yes',
    done: 'today_answer_done_sentence',
    extra: 'today_answer_done_sentence',
  };

  const multiple = $derived(row.slots.length > 1);
  const onlySlot = $derived(row.slots[0]);
  const slots = $derived(sortedSlots(row.slots));
  const quick = $derived(quickActionOf(row, isPastDay));
  const mark = $derived(markOf(row));
  const goalMet = $derived(isGoalMet(row));

</script>

{#snippet markOfStatus(status: EntryStatus)}
  <span class="mark" role="img" aria-label={statusText(status)}>
    {#if status === 'COMPLETED'}
      <Icon name="Check" size="1.25rem" />
    {:else}
      <span class="dash" aria-hidden="true"></span>
    {/if}
  </span>
{/snippet}

<li>
  <PracticeRowGround isDone={goalMet}>
    <!-- One line as high as a row of the practices; the buttons go under it only where there is no room. -->
    <div class="card">
    <div class="head">
      {#if isPastDay}
        <PracticeDot color={row.colorArgb} />
      {:else}
        <!-- A second way to the page the name opens, so it is left out of the keyboard's and the reader's order. -->
        <button type="button" class="dot-link" tabindex="-1" aria-hidden="true" onclick={onOpen}>
          <PracticeDot color={row.colorArgb} />
        </button>
      {/if}
      <div class="text">
        {#if isPastDay}
          <span class="name">{row.practiceName}</span>
        {:else}
          <button type="button" class="name link" onclick={onOpen}>{row.practiceName}</button>
        {/if}
        {#if multiple}
          <span class="segments" aria-hidden="true">
            {#each row.slots as slot, index (index)}
              <span class={["segment", slot.status === 'COMPLETED' && "lit"]}></span>
            {/each}
          </span>
          <span class="info">{summaryText(row, minuteNow)}</span>
        {:else if onlySlot}
          <span class="info">{singleSlotLine(row, onlySlot)}</span>
        {/if}
      </div>
      {#if mark}{@render markOfStatus(mark)}{/if}
    </div>

    <div class="actions">
      {#if quick}
        <button type="button" class="quick" disabled={busy} onclick={() => onQuick(quick)}>{t(QUICK_LABELS[quick])}</button>
      {/if}
      {#if multiple}
        <button type="button" class="plain" aria-expanded={expanded} onclick={onToggle}>
          {expanded ? t('today_collapse') : t('today_expand')}
          <Icon name={expanded ? 'ChevronUp' : 'ChevronDown'} size="1.25rem" />
        </button>
      {:else if onlySlot}
        <button type="button" class="plain" disabled={busy} onclick={() => onAnswer(onlySlot)}>{t('web_today_answer')}</button>
      {/if}
    </div>

    {#if multiple && expanded}
      <ul class="slots">
        {#each slots as slot, index (index)}
          <li class="slot">
            <span class="time">{timeText(slot.minuteOfDay)}</span>
            {#if row.goal.type === 'COUNT' && slot.value != null}
              <span class="malas">{slot.value}</span>
            {/if}
            <span class="status">{statusText(slot.status)}</span>
            <button type="button" class="plain" disabled={busy} onclick={() => onAnswer(slot)}>{t('web_today_answer')}</button>
          </li>
        {/each}
      </ul>
    {/if}
    </div>
  </PracticeRowGround>
</li>

<style>
  li + li {
    border-top: 1px solid var(--outline-variant);
  }

  .card {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    min-height: 4rem;
  }

  .head {
    display: flex;
    flex: 1 1 9rem;
    min-width: 0;
    align-items: center;
    gap: var(--space-md);
    padding: var(--space-sm) var(--space-lg);
  }

  .text {
    display: grid;
    min-width: 0;
    flex: 1;
    gap: var(--space-xxs, 2px);
  }

  .name {
    overflow-wrap: anywhere;
    font-size: var(--type-body-large);
    text-align: start;
  }

  /* As large as a finger needs, without moving the dot or the name from their places. */
  .dot-link {
    display: grid;
    flex: none;
    place-items: center;
    margin: calc(var(--space-md) * -1);
    padding: var(--space-md);
    border: 0;
    background: none;
    cursor: pointer;
  }

  .link {
    justify-self: start;
    padding: 0;
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
    text-align: start;
    cursor: pointer;
  }

  .info {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .segments {
    display: flex;
    gap: 4px;
    margin-top: var(--space-xxs, 2px);
  }

  .segment {
    flex: 1;
    max-width: 2rem;
    height: 6px;
    border-radius: 3px;
    background: var(--outline-variant);
  }

  .segment.lit {
    background: var(--primary);
  }

  .mark {
    display: grid;
    flex: none;
    place-items: center;
    width: 2rem;
    color: var(--on-surface-variant);
  }

  .dash {
    width: 0.9rem;
    height: 3px;
    border-radius: 2px;
    background: var(--on-surface-variant);
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: flex-end;
    gap: var(--space-xs);
    margin-left: auto;
    padding: var(--space-sm) var(--space-md);
  }

  .quick,
  .plain {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .plain[aria-expanded] {
    display: inline-flex;
    align-items: center;
    gap: var(--space-xs);
  }

  .quick {
    background: var(--primary);
    color: var(--on-primary);
  }

  button:disabled {
    cursor: default;
    opacity: 0.6;
  }

  .slots {
    flex-basis: 100%;
    margin: 0;
    padding: 0 var(--space-md) var(--space-sm) calc(var(--space-lg) + 2.25rem);
    list-style: none;
  }

  .slot {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--space-sm);
    min-height: 3rem;
    border-top: 0;
  }

  .slot + .slot {
    border-top: 0;
  }

  .time {
    min-width: 4.5rem;
    font-size: var(--type-body-large);
  }

  .malas,
  .status {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .slot .plain {
    margin-left: auto;
  }
</style>
