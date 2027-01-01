<script lang="ts">
  import type { PracticePageData } from '../../data/practice-page';
  import { isSettledToday } from '../../domain/today';
  import { openSlotOf } from '../today/today-data';
  import { plural, t } from '../i18n.svelte';
  import { todayCount } from './today-count';
  import { addOneMala, finishToday, saveTimerLength } from './page-actions';
  import Icon from '../Icon.svelte';
  import TimerSetupCard from '../sitting/TimerSetupCard.svelte';
  import type { Runner } from './runner.svelte';

  // What is done with the practice today: the timer's length and the begin of a sitting, the
  // malas to count, or the "Done" of a practice that is only done or not. Every change is one write, a second tap waits.
  // Once "Done" has nothing left to answer, "+1" adds one more time, whatever the goal.
  let { page, runner, onBeginSitting, onMalas, onTimes, onFinished }: {
    page: PracticePageData;
    runner: Runner;
    onBeginSitting: (practiceId: number) => void;
    onMalas: () => void;
    onTimes: () => void;
    onFinished: (slotId: number) => void;
  } = $props();

  const practice = $derived(page.practice);
  const row = $derived(page.row);

  const count = $derived(todayCount(row.done, row.goal.target));
  const doneText = $derived(
    count.kind === 'of'
      ? `${count.done} / ${count.target}`
      : count.kind === 'times'
        ? `${t('practice_done')}, ${plural('markdown_times', count.done, count.done)}`
        : t('practice_not_done'),
  );
  const settled = $derived(isSettledToday(row));

  // The length is kept as soon as it is chosen; a sitting begins when it is written.
  const chooseMinutes = (minutes: number) => void runner.run(() => saveTimerLength(practice.id, minutes));
  const begin = () => {
    if (!runner.busy) onBeginSitting(practice.id);
  };

  const addMala = () => void runner.run(() => addOneMala(practice.id, page.today));

  const finish = () => {
    const open = openSlotOf(row);
    void runner.run(async () => {
      const slotId = await finishToday(practice.id, page.today, open);
      onFinished(slotId);
    });
  };
</script>

{#if practice.practiceType === 'TIMED'}
  <TimerSetupCard setupKey={practice.createdAt} minutes={practice.timerMinutes} disabled={runner.busy} onMinutes={chooseMinutes} onBegin={begin} />
{:else if practice.practiceType === 'COUNT' && page.mantra}
  <div class="actions">
    <button type="button" class="primary" disabled={runner.busy} onclick={addMala}>{t('mantras_add_one')}</button>
    <button type="button" class="pencil" aria-label={t('mantras_change')} disabled={runner.busy} onclick={onMalas}>
      <Icon name="Pencil" />
    </button>
  </div>
{:else}
  <p class="sentence">{t('practice_today', doneText)}</p>
  <div class="actions">
    <button type="button" class="primary" disabled={runner.busy || settled} onclick={finish}>{t('practice_finish')}</button>
    {#if settled}
      <button type="button" class="more" disabled={runner.busy} onclick={finish}>{t('practice_add_one')}</button>
    {/if}
    {#if practice.practiceType === 'UNTIMED'}
      <button type="button" class="pencil" aria-label={t('practice_change_times')} disabled={runner.busy} onclick={onTimes}>
        <Icon name="Pencil" />
      </button>
    {/if}
  </div>
{/if}

<style>
  .sentence {
    margin: 0;
    font-size: var(--type-title-medium);
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-sm);
  }

  .primary {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border-radius: 8px;
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .primary {
    flex: 1;
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }

  .pencil {
    display: grid;
    place-items: center;
    width: var(--dimen-min-touch-target);
    height: var(--dimen-min-touch-target);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
    color: var(--primary);
    cursor: pointer;
  }

  .more {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  button:disabled {
    opacity: 0.38;
    cursor: default;
  }
</style>
