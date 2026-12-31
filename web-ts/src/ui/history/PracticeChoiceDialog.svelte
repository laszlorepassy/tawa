<script lang="ts">
  import type { PracticeRow } from '../../data/rows';
  import { t } from '../i18n.svelte';
  import PracticeDot from '../components/PracticeDot.svelte';
  import TodayDialog from '../today/TodayDialog.svelte';

  // The practice a forgotten day is added to, chosen from the practices that are not archived. Choosing one applies it at once.
  let { practices, onChoose, onDone }: {
    practices: PracticeRow[];
    onChoose: (practice: PracticeRow) => void;
    onDone: () => void;
  } = $props();
</script>

<TodayDialog title={t('stats_choose_practice')} {onDone}>
  {#if practices.length === 0}
    <p class="text">{t('stats_no_practice')}</p>
  {:else}
    <ul class="choices">
      {#each practices as practice (practice.id)}
        <li>
          <button type="button" class="choice" onclick={() => onChoose(practice)}>
            <PracticeDot color={practice.colorArgb} />
            <span>{practice.name}</span>
          </button>
        </li>
      {/each}
    </ul>
  {/if}
</TodayDialog>

<style>
  .text {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .choices {
    display: grid;
    gap: var(--space-xs);
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .choice {
    display: flex;
    align-items: center;
    gap: var(--space-md);
    width: 100%;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 12px;
    background: none;
    color: var(--on-surface);
    font: inherit;
    text-align: start;
    cursor: pointer;
  }

  .choice:hover {
    background: var(--surface-container-high);
  }
</style>
