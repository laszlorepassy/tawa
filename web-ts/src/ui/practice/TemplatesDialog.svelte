<script lang="ts">
  import { onMount } from 'svelte';
  import { PRESET_IDS, PRESETS, presetName, type PresetId } from '../../data/presets';
  import { language, t, type TextKey } from '../i18n.svelte';
  import { presetDetailText } from './practice-texts';

  // The templates of a new practice. A tap on one fills the form with it; Cancel and Escape leave the form as it is.
  let { onChoose, onDismiss }: { onChoose: (id: PresetId) => void; onDismiss: () => void } = $props();

  let dialog: HTMLDialogElement;
  let chosen = false;

  onMount(() => dialog.showModal());

  function choose(id: PresetId) {
    chosen = true;
    dialog.close();
    onChoose(id);
  }
</script>

<dialog bind:this={dialog} class="templates" aria-labelledby="templates-title" onclose={() => !chosen && onDismiss()}>
  <h2 id="templates-title" class="title">{t('presets_title')}</h2>
  <ul>
    {#each PRESET_IDS as id (id)}
      <li>
        <button type="button" onclick={() => choose(id)}>
          <span class="name">{presetName(id, language())}</span>
          {#if PRESETS[id].descriptionKey}<span class="detail">{t(PRESETS[id].descriptionKey as TextKey)}</span>{/if}
          <span class="detail">{presetDetailText(id)}</span>
        </button>
      </li>
    {/each}
  </ul>
  <div class="buttons">
    <button type="button" class="cancel" onclick={() => dialog.close()}>{t('action_cancel')}</button>
  </div>
</dialog>

<style>
  .templates {
    box-sizing: border-box;
    width: min(92vw, 480px);
    max-height: 85vh;
    padding: var(--space-xl) var(--space-lg) var(--space-lg);
    border: 0;
    border-radius: 28px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .templates::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .title {
    margin: 0 0 var(--space-md);
    font-size: var(--type-headline-small);
    font-weight: 400;
    line-height: 2rem;
  }

  ul {
    margin: 0;
    padding: 0;
    list-style: none;
  }

  li + li {
    border-top: 1px solid var(--outline-variant);
  }

  button {
    display: grid;
    gap: var(--space-xs);
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-settings-row);
    padding: var(--space-md) var(--space-sm);
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    text-align: start;
    cursor: pointer;
  }

  button:focus-visible {
    outline: 2px solid var(--primary);
    outline-offset: -2px;
  }

  .name {
    font-size: var(--type-body-large);
  }

  .detail {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
    margin-top: var(--space-md);
  }

  .cancel {
    min-height: var(--dimen-min-touch-target);
    width: auto;
    padding: 0 var(--space-md);
    border-radius: 999px;
    color: var(--primary);
    font-weight: 500;
  }
</style>
