<script lang="ts">
  import { untrack } from 'svelte';
  import { MAX_MALAS_PER_ANSWER, parseMalaCount } from '../../data/entries';
  import { t } from '../i18n.svelte';
  import type { Target } from './today-answers';
  import TodayDialog from './TodayDialog.svelte';

  // How many malas a "Yes" means, and what was practised. Nothing is lost on a failed save: the typed words stay.
  let { target, busy, failure, onDone, onSave }: {
    target: Target;
    busy: boolean;
    failure: string | null;
    onDone: () => void;
    onSave: (malas: number, note: string) => void;
  } = $props();

  const start = untrack(() => ({
    text: target.slot.value == null ? '' : String(target.slot.value),
    note: target.slot.note ?? '',
  }));
  let text = $state(start.text);
  let note = $state(start.note);

  const malas = $derived(parseMalaCount(text));
  const typed = $derived(text.trim() !== '');
  const changed = $derived(text !== start.text || note !== start.note);

  function save() {
    if (malas === null || busy) return;
    onSave(malas, note.trim());
  }
</script>

<TodayDialog title={target.practiceName} locked={busy || changed} {busy} {failure} {onDone}>
  <label class="field">
    <span>{t('mala_count_label')}</span>
    <input
      type="number"
      inputmode="numeric"
      min="1"
      max={MAX_MALAS_PER_ANSWER}
      step="1"
      value={text}
      disabled={busy}
      oninput={(event) => (text = event.currentTarget.value)}
      onkeydown={(event) => {
        if (event.key === 'Enter') {
          event.preventDefault();
          save();
        }
      }}
      aria-invalid={typed && malas === null}
      aria-describedby={typed && malas === null ? 'mala-range' : undefined}
    />
  </label>
  {#if typed && malas === null}<p id="mala-range" class="hint">{t('web_today_malas_range')}</p>{/if}
  <label class="field">
    <span>{t('practice_note_title')}</span>
    <textarea rows="3" value={note} disabled={busy} oninput={(event) => (note = event.currentTarget.value)}></textarea>
  </label>
  {#snippet actions()}
    <button type="button" class="save" disabled={busy || malas === null} onclick={save}>{t('mala_count_save')}</button>
  {/snippet}
</TodayDialog>

<style>
  .field {
    display: grid;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  input,
  textarea {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: var(--space-sm) var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  textarea {
    resize: vertical;
  }

  input[aria-invalid='true'] {
    border-color: var(--error);
  }

  .hint {
    margin: 0;
    color: var(--error);
    font-size: var(--type-body-medium);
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
    background: color-mix(in srgb, var(--on-surface) 12%, transparent);
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
