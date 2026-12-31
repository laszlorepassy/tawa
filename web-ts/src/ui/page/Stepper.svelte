<script lang="ts">
  import { t } from '../i18n.svelte';

  // A whole number that can be typed, or stepped with the two buttons beside it. `blankAtZero`: zero is an empty field,
  // so that typing does not add digits to the zero.
  let { label, value, min, max, onChange, disabled = false, blankAtZero = false }: {
    label: string;
    value: number;
    min: number;
    max: number;
    onChange: (value: number) => void;
    disabled?: boolean;
    blankAtZero?: boolean;
  } = $props();

  const inputId = $props.id();

  const clamp = (n: number): number => Math.min(max, Math.max(min, n));
  const typed = (text: string): void => {
    const n = text.trim() === '' ? 0 : Number(text);
    if (Number.isInteger(n)) onChange(clamp(n));
  };
</script>

<div class="stepper">
  <label class="label" for={inputId}>{label}</label>
  <div class="row">
    <button type="button" class="step" disabled={disabled || value <= min} onclick={() => onChange(clamp(value - 1))}>
      {t('practice_editor_decrement')}
    </button>
    <input
      id={inputId}
      type="number"
      inputmode="numeric"
      {min}
      {max}
      step="1"
      {disabled}
      value={blankAtZero && value === 0 ? '' : String(value)}
      oninput={(event) => typed(event.currentTarget.value)}
    />
    <button type="button" class="step" disabled={disabled || value >= max} onclick={() => onChange(clamp(value + 1))}>
      {t('practice_editor_increment')}
    </button>
  </div>
</div>

<style>
  .stepper {
    display: grid;
    gap: var(--space-xxs, 2px);
  }

  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .row {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
  }

  .step {
    flex: none;
    width: var(--dimen-min-touch-target);
    height: var(--dimen-min-touch-target);
    border: 1px solid var(--outline);
    border-radius: 50%;
    background: none;
    color: var(--primary);
    font: inherit;
    font-size: var(--type-title-large);
    cursor: pointer;
  }

  .step:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  input {
    box-sizing: border-box;
    flex: 1;
    min-width: 0;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-title-large);
    text-align: center;
  }
</style>
