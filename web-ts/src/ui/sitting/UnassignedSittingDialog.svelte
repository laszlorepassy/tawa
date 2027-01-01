<script lang="ts">
  // "Which practice was it?": the sitting whose practice was deleted waits until the owner says which practice it belonged
  // to, or that it is not to be recorded (SittingRecorder.assign). It cannot be closed without an answer.
  import { live } from '../../data/app-db.svelte';
  import { allPractices } from '../../data/queries';
  import { t } from '../i18n.svelte';
  import { answerUnassigned, sittingView } from './sitting.svelte';

  const practices = live((db) => allPractices(db.exec));
  const waiting = $derived(sittingView.unassigned.length > 0);
  // Only the timed practices a sitting can belong to, and those not archived.
  const choices = $derived((practices.value ?? []).filter((p) => !p.archived && p.practiceType === 'TIMED'));

  // State, so that the effect runs again once the element is bound.
  let dialog: HTMLDialogElement | undefined = $state();

  $effect(() => {
    if (!dialog) return;
    if (waiting && !dialog.open) dialog.showModal();
    else if (!waiting && dialog.open) dialog.close();
  });
</script>

<dialog bind:this={dialog} class="sheet" aria-labelledby="unassigned-title" oncancel={(event) => event.preventDefault()}>
  <h2 id="unassigned-title" class="title">{t('sitting_question_title')}</h2>
  <p class="body">{t('web_sitting_unassigned_note')}</p>
  <div class="choices">
    {#each choices as practice (practice.id)}
      <button type="button" class="choice" onclick={() => void answerUnassigned(practice.id)}>{practice.name}</button>
    {/each}
    <button type="button" class="text" onclick={() => void answerUnassigned(null)}>{t('web_sitting_unassigned_skip')}</button>
  </div>
</dialog>

<style>
  .sheet {
    box-sizing: border-box;
    width: min(92vw, 420px);
    max-height: 88dvh;
    padding: var(--space-xl);
    overflow-y: auto;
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
  }

  .body {
    margin: 0 0 var(--space-lg);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .choices {
    display: grid;
    gap: var(--space-sm);
  }

  button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border-radius: 8px;
    font: inherit;
    font-weight: 400;
    cursor: pointer;
    text-align: left;
  }

  .choice {
    color: var(--on-surface);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .text {
    border: 0;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    border-radius: 8px;
  }
</style>
