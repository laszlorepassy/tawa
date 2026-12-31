<script lang="ts" generics="T extends string | number">
  import { onMount } from 'svelte';
  import { t } from '../i18n.svelte';

  // A single-choice dialog: choosing an option applies it at once; Cancel and Escape close it.
  let { title, options, selected, onSelect, onDismiss }: {
    title: string;
    options: { value: T; label: string }[];
    selected: T;
    onSelect: (value: T) => void;
    onDismiss: () => void;
  } = $props();

  const group = $props.id();
  let dialog: HTMLDialogElement;

  onMount(() => dialog.showModal());
</script>

<dialog bind:this={dialog} class="choice" aria-label={title} onclose={onDismiss}>
  <h2 class="title">{title}</h2>
  <div class="options" role="radiogroup">
    {#each options as option (option.value)}
      <label class="option">
        <input
          type="radio"
          name={group}
          value={String(option.value)}
          checked={option.value === selected}
          onchange={() => onSelect(option.value)}
        />
        <span>{option.label}</span>
      </label>
    {/each}
  </div>
  <div class="buttons">
    <button type="button" onclick={() => dialog.close()}>{t('action_cancel')}</button>
  </div>
</dialog>

<style>
  .choice {
    box-sizing: border-box;
    width: min(90vw, 420px);
    padding: var(--space-xl) var(--space-xl) var(--space-lg);
    border: 0;
    border-radius: 28px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .choice::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .title {
    margin: 0 0 var(--space-md);
    font-size: var(--type-headline-small);
    font-weight: 400;
    line-height: 2rem;
  }

  .option {
    display: flex;
    align-items: center;
    min-height: var(--dimen-min-touch-target);
    gap: var(--space-lg);
    cursor: pointer;
  }

  .option input {
    margin: 0;
    width: 1.25rem;
    height: 1.25rem;
    accent-color: var(--primary);
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
    margin-top: var(--space-lg);
  }

  .buttons button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 999px;
    background: none;
    color: var(--primary);
    font: inherit;
    font-weight: 500;
    cursor: pointer;
  }
</style>
