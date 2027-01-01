<script lang="ts">
  // One reminder's question: "Later", "No" and "Yes" (or "Begin" for a timed practice). A counted practice asks for its
  // malas first. Closed with Escape, the reminder stays open on Today, as it does on Kotlin's dialog.
  import { onMount } from 'svelte';
  import { parseMalaCount } from '../../data/entries';
  import { closeReminderQuestion, reminderQuestion } from '../../pwa/reminders.svelte';
  import { yesLabelKey, type Notice } from '../../pwa/reminder-question';
  import { t } from '../i18n.svelte';

  let { notice }: { notice: Notice } = $props();

  let dialog: HTMLDialogElement;
  let asksMalas = $state(false);
  let text = $state('');
  const malas = $derived(parseMalaCount(text));

  onMount(() => dialog.showModal());

  // The answers take the reminder off the page at once (the dialog leaves with it); a failure is only logged, as the
  // reminder is still open on Today.
  const failed = (failure: unknown) => console.error(failure);

  // Called straight from the tap: the sitting of a timed practice must start within it.
  const yes = () => {
    reminderQuestion.yes(notice).then((after) => {
      if (after === 'ASK_MALAS') asksMalas = true;
    }, failed);
  };
  const no = () => void reminderQuestion.no(notice).catch(failed);
  const later = () => reminderQuestion.later(notice);
  const saveMalas = () => {
    if (malas === null) return;
    void reminderQuestion.malas(notice, malas).catch(failed);
  };
</script>

<dialog
  bind:this={dialog}
  class="sheet"
  aria-labelledby="reminder-title"
  onclose={() => closeReminderQuestion(notice.occurrenceId)}
>
  <h2 id="reminder-title" class="title">{notice.practiceName}</h2>
  {#if asksMalas}
    <label class="field">
      <span>{t('mala_count_label')}</span>
      <!-- Not bound: a bound number field gives a number, and the parser reads text. -->
      <input type="number" inputmode="numeric" min="1" value={text} oninput={(event) => (text = event.currentTarget.value)} />
    </label>
    <div class="row">
      <button type="button" class="text" onclick={() => dialog.close()}>{t('action_cancel')}</button>
      <button type="button" class="filled" disabled={malas === null} onclick={saveMalas}>{t('action_ok')}</button>
    </div>
  {:else}
    <p class="body">{t('web_notification_reminder')}</p>
    <div class="row">
      <button type="button" class="outlined" onclick={later}>{t('notification_action_later')}</button>
      <button type="button" class="outlined" onclick={no}>{t('notification_action_no')}</button>
      <button type="button" class="filled" onclick={yes}>{t(yesLabelKey(notice.practiceType))}</button>
    </div>
  {/if}
</dialog>

<style>
  .sheet {
    box-sizing: border-box;
    width: min(92vw, 420px);
    padding: var(--space-xl);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .sheet::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .title {
    margin: 0 0 var(--space-md);
    font-size: var(--type-headline-small);
    font-weight: 400;
    line-height: 2rem;
    overflow-wrap: anywhere;
  }

  .body {
    margin: 0 0 var(--space-xl);
    font-size: var(--type-body-large);
  }

  .field {
    display: grid;
    gap: var(--space-xs);
    margin-bottom: var(--space-xl);
  }

  .field input {
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface);
    color: var(--on-surface);
    font: inherit;
  }

  .row {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--space-sm);
  }

  button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border-radius: 8px;
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  button:disabled {
    cursor: default;
    opacity: 0.38;
  }

  .text {
    border: 0;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    border-radius: 8px;
  }

  .outlined {
    color: var(--primary);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .filled {
    border: 0;
    background: var(--primary);
    color: var(--on-primary);
  }
</style>
