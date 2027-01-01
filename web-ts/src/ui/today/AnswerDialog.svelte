<script lang="ts">
  import { canBeginSitting } from '../../domain/today';
  import type { EntryStatus } from '../../domain/model';
  import type { TextKey } from '../i18n.svelte';
  import { t } from '../i18n.svelte';
  import { clockText } from '../practice/practice-texts';
  import type { InAppStatus, Target } from './today-answers';
  import TodayDialog from './TodayDialog.svelte';

  export type AnswerChoice = 'begin' | 'clear' | 'minutes' | 'note' | InAppStatus;

  // What can be said of a reminder time: begin the sitting, or answer it, or take the answer back; a done one has its note here.
  let { target, isPastDay, busy, failure, onChoose, onDone }: {
    target: Target;
    isPastDay: boolean;
    busy: boolean;
    failure: string | null;
    onChoose: (choice: AnswerChoice) => void;
    onDone: () => void;
  } = $props();

  const OPTIONS: { status: InAppStatus; label: TextKey }[] = [
    { status: 'COMPLETED', label: 'today_answer_done_sentence' },
    { status: 'MISSED', label: 'today_answer_not_done_sentence' },
    { status: 'SKIPPED', label: 'today_answer_later_sentence' },
  ];

  const status: EntryStatus = $derived(target.slot.status);
  const begins = $derived(canBeginSitting(target.slot, target.type, isPastDay));
  const clearable = $derived(!isPastDay && status !== 'UNKNOWN');
  const changesMinutes = $derived(target.type === 'TIMED' && status === 'COMPLETED');
  const subtitle = $derived(target.slot.minuteOfDay === null ? undefined : clockText(target.slot.minuteOfDay));
</script>

<TodayDialog title={target.practiceName} {subtitle} locked={busy} {busy} {failure} {onDone}>
  <ul class="choices">
    {#if begins}
      <li>
        <button type="button" class="choice filled" disabled={busy} onclick={() => onChoose('begin')}>
          {t('today_answer_begin_sentence')}
        </button>
      </li>
    {/if}
    {#each OPTIONS as option (option.status)}
      <li>
        <button
          type="button"
          class="choice"
          aria-current={status === option.status ? 'true' : undefined}
          disabled={busy}
          onclick={() => onChoose(option.status)}
        >
          <span class="mark" aria-hidden="true">{status === option.status ? '✓' : ''}</span>
          {t(option.label)}
        </button>
      </li>
    {/each}
    {#if clearable}
      <li>
        <button type="button" class="choice" disabled={busy} onclick={() => onChoose('clear')}>
          <span class="mark" aria-hidden="true"></span>
          {t('today_answer_not_answered')}
        </button>
      </li>
    {/if}
  </ul>
  {#if status === 'COMPLETED'}
    <button type="button" class="text start" disabled={busy} onclick={() => onChoose('note')}>
      {t('practice_note_title')}
    </button>
    {#if target.slot.note}<p class="note selectable">{target.slot.note}</p>{/if}
  {/if}
  {#if changesMinutes}
    <button type="button" class="text start" disabled={busy} onclick={() => onChoose('minutes')}>
      {t('stats_change_minutes')}
    </button>
  {/if}
</TodayDialog>

<style>
  .choices {
    display: grid;
    gap: var(--space-xs);
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .choice {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    width: 100%;
    min-height: 3.5rem;
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-highest, var(--surface-container));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
    text-align: start;
    cursor: pointer;
  }

  .choice.filled {
    justify-content: center;
    background: var(--primary);
    color: var(--on-primary);
    font-weight: 400;
  }

  .choice[aria-current='true'] {
    background: var(--secondary-container);
    color: var(--on-secondary-container);
  }

  .mark {
    display: inline-block;
    width: 1.25rem;
    text-align: center;
  }

  .note {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    white-space: pre-line;
    overflow-wrap: anywhere;
  }

  .choice:disabled {
    cursor: default;
    opacity: 0.6;
  }

  .start {
    justify-self: start;
    margin-top: var(--space-sm);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .start:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
