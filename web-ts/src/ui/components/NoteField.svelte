<script lang="ts">
  import { t } from '../i18n.svelte';

  // The note of what was practised, in a dialog.
  let { value, disabled = false, onChange }: { value: string; disabled?: boolean; onChange: (text: string) => void } = $props();
</script>

<label class="note-field">
    <span>{t('practice_note_title')}</span>
    <textarea rows="3" {value} {disabled} oninput={(event) => onChange(event.currentTarget.value)}></textarea>
  </label>

<style>
  .note-field {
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

  textarea:disabled {
    opacity: 0.38;
  }
</style>
