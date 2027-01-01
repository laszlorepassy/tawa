<script lang="ts">
  import { untrack } from 'svelte';
  import { MAX_SITTING_MINUTES, amountFromText } from '../../data/entries';
  import NoteField from '../components/NoteField.svelte';
  import { t } from '../i18n.svelte';
  import type { Target } from './today-answers';
  import TodayDialog from './TodayDialog.svelte';

  // How long the sitting was, and its note. A value that cannot be saved is said, and the typed text stays.
  let { target, busy, failure, onDone, onSave }: {
    target: Target;
    busy: boolean;
    failure: string | null;
    onDone: () => void;
    onSave: (minutes: number, note: string) => void;
  } = $props();

  const start = untrack(() => (target.slot.minutes == null ? '' : String(target.slot.minutes)));
  let text = $state(start);
  const startNote = untrack(() => target.slot.note ?? '');
  let note = $state(startNote);

  const minutes = $derived(amountFromText('TIMED', text));
  const typed = $derived(text.trim() !== '');
  const changed = $derived(text !== start || note !== startNote);

  function save() {
    if (minutes === null || busy) return;
    onSave(minutes, note);
  }
</script>

<TodayDialog title={target.practiceName} locked={busy || changed} {busy} {failure} {onDone}>
  <label class="field">
    <span>{t('stats_minutes_question')}</span>
    <input
      type="number"
      inputmode="numeric"
      min="1"
      max={MAX_SITTING_MINUTES}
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
      aria-invalid={typed && minutes === null}
      aria-describedby={typed && minutes === null ? 'minutes-range' : undefined}
    />
  </label>
  {#if typed && minutes === null}<p id="minutes-range" class="hint">{t('web_today_minutes_range')}</p>{/if}
  <NoteField value={note} disabled={busy} onChange={(next) => (note = next)} />
  {#snippet actions()}
    <button type="button" class="save" disabled={busy || minutes === null} onclick={save}>{t('mala_count_save')}</button>
  {/snippet}
</TodayDialog>

<style>
  .field {
    display: grid;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  input {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-field);
    padding: var(--space-sm) var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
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
    border-radius: 8px;
    background: var(--primary);
    color: var(--on-primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .save:disabled {
    background: color-mix(in srgb, var(--on-surface) 12%, transparent);
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }
</style>
