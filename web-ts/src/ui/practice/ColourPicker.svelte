<script lang="ts">
  import { t, type TextKey } from '../i18n.svelte';
  import { PRACTICE_COLORS, currentColor, PRACTICE_ORDERED, isPracticePreset, practiceColorLabelKey, toHex } from '../theme';

  // The colours of a practice: the palette in a grid of native radio buttons. A colour an earlier version mixed is
  // kept, and shown as a custom one until another is chosen.
  let { selected, onChange }: { selected: number; onChange: (argb: number) => void } = $props();

  const group = $props.id();
  const swatches = $derived(
    PRACTICE_ORDERED.map((name) => ({ argb: PRACTICE_COLORS[name], label: t(practiceColorLabelKey(name) as TextKey) })),
  );
</script>

<fieldset class="colours">
  <legend>{t('practice_editor_color_label')}</legend>
  <div class="grid">
    {#each swatches as { argb, label } (argb)}
      <label class="swatch" title={label}>
        <input type="radio" name={group} value={argb} checked={argb === currentColor(selected)} onchange={() => onChange(argb)} />
        <span class="dot" style:background={toHex(argb)}></span>
        <span class="sr">{label}</span>
      </label>
    {/each}
    {#if !isPracticePreset(currentColor(selected))}
      <label class="swatch" title={t('practice_color_custom')}>
        <input type="radio" name={group} value={selected} checked onchange={() => undefined} />
        <span class="dot" style:background={toHex(selected)}></span>
        <span class="sr">{t('practice_color_custom')}</span>
      </label>
    {/if}
  </div>
</fieldset>

<style>
  .colours {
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

  .grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(var(--dimen-min-touch-target), 1fr));
    gap: var(--space-xs);
    max-width: 24rem;
  }

  .swatch {
    position: relative;
    display: grid;
    place-items: center;
    min-height: 3rem;
    border-radius: 50%;
    cursor: pointer;
  }

  .swatch input {
    position: absolute;
    inset: 0;
    margin: 0;
    opacity: 0;
    cursor: pointer;
  }

  .dot {
    width: var(--dimen-color-dot);
    height: var(--dimen-color-dot);
    border-radius: 50%;
    pointer-events: none;
  }

  .swatch:has(input:checked) .dot {
    box-shadow: 0 0 0 3px var(--surface), 0 0 0 5px var(--on-surface);
  }

  .swatch:has(input:focus-visible) .dot {
    outline: 2px solid var(--primary);
    outline-offset: 3px;
  }

  .sr {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
    white-space: nowrap;
  }
</style>
