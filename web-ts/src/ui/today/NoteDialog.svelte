<script lang="ts">
  import { untrack } from 'svelte';
  import { t } from '../i18n.svelte';
  import TodayDialog from './TodayDialog.svelte';

  // After a "Yes": what was practised, if the owner wants to add it. Skipping it writes nothing.
  let { practiceName, initial, busy, failure, onDone, onSave }: {
    practiceName: string;
    initial: string;
    busy: boolean;
    failure: string | null;
    onDone: () => void;
    onSave: (text: string) => void;
  } = $props();

  const start = untrack(() => initial);
  let text = $state(start);
  const changed = $derived(text !== start);
</script>

<TodayDialog title={practiceName} locked={busy || changed} {busy} {failure} {onDone} cancelLabel="practice_note_skip">
  <label class="field">
    <span>{t('practice_note_title')}</span>
    <textarea rows="3" value={text} disabled={busy} oninput={(event) => (text = event.currentTarget.value)}></textarea>
  </label>
  {#snippet actions()}
    <button type="button" class="save" disabled={busy} onclick={() => onSave(text.trim())}>{t('mala_count_save')}</button>
  {/snippet}
</TodayDialog>

<style>
  .field {
    display: grid;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  textarea {
    box-sizing: border-box;
    width: 100%;
    padding: var(--space-sm) var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
    resize: vertical;
  }

  .save {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 999px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }

  .save:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
