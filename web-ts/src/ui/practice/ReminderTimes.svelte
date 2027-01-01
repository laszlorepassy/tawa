<script lang="ts">
  import { t } from '../i18n.svelte';
  import { draftSlot, firstFreeTime, hasRepeatedTime, minuteOfTimeValue, timeValueOf, type SlotDraft } from './editor-form';

  // The daily reminder times of the practice: any number of native time fields, or none, in which case nothing rings.
  let { slots, onChange }: { slots: SlotDraft[]; onChange: (slots: SlotDraft[]) => void } = $props();

  // The time that was added last is the one that gets the focus.
  let fresh = $state<number | null>(null);
  const sorted = $derived([...slots].sort((a, b) => a.minuteOfDay - b.minuteOfDay));
  const repeated = $derived(hasRepeatedTime(slots));

  function add() {
    const slot = draftSlot(0, firstFreeTime(new Set(slots.map((s) => s.minuteOfDay))));
    fresh = slot.key;
    onChange([...slots, slot]);
  }

  function setTime(key: number, value: string, field: HTMLInputElement) {
    const minute = minuteOfTimeValue(value);
    if (minute === null) {
      field.value = timeValueOf(slots.find((s) => s.key === key)?.minuteOfDay ?? 0);
      return;
    }
    onChange(slots.map((s) => (s.key === key ? { ...s, minuteOfDay: minute } : s)));
  }

  function remove(key: number) {
    onChange(slots.filter((s) => s.key !== key));
  }

  // Focuses the field of a new time, once.
  const focusWhen = (isNew: boolean) => (node: HTMLInputElement) => {
    if (isNew) node.focus();
  };
</script>

<fieldset class="times">
  <legend>{t('practice_editor_slots_label')}</legend>
  {#if slots.length === 0}
    <p class="hint">{t('practice_editor_reminder_time_none')}</p>
  {/if}
  <ul>
    {#each sorted as slot (slot.key)}
      <li>
        <input
          type="time"
          aria-label={t('practice_editor_slots_label')}
          value={timeValueOf(slot.minuteOfDay)}
          onchange={(event) => setTime(slot.key, event.currentTarget.value, event.currentTarget)}
          {@attach focusWhen(slot.key === fresh)}
        />
        <button type="button" class="remove" onclick={() => remove(slot.key)}>{t('practice_editor_slot_remove')}</button>
      </li>
    {/each}
  </ul>
  <button type="button" class="add" onclick={add}>{t('practice_editor_slot_add')}</button>
  {#if repeated}
    <p class="error" role="alert">{t('practice_editor_slot_repeated')}</p>
  {/if}
</fieldset>

<style>
  .times {
    margin: var(--space-xl) 0 0;
    padding: 0;
    border: 0;
    min-width: 0;
  }

  legend {
    padding: 0;
    margin-bottom: var(--space-sm);
    color: var(--on-surface-variant);
    font-size: var(--type-label-large);
  }

  ul {
    display: grid;
    gap: var(--space-sm);
    margin: 0 0 var(--space-sm);
    padding: 0;
    list-style: none;
  }

  li {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
  }

  input[type='time'] {
    box-sizing: border-box;
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface-container-highest);
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .remove {
    color: var(--on-surface-variant);
  }

  .add {
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .hint {
    margin: 0 0 var(--space-sm);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .error {
    margin: var(--space-xs) 0 0;
    color: var(--error);
    font-size: var(--type-body-medium);
  }
</style>
