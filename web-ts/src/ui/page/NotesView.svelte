<script lang="ts">
  import { sittingNotes, type PracticeDay } from '../../domain/stats';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { t } from '../i18n.svelte';
  import { dayTitle } from './page-texts';

  // What was written about the sittings of the practice, newest first, with a search in the texts and the name.
  let { days, onBack }: { days: PracticeDay[]; onBack: () => void } = $props();

  let query = $state('');
  const hasNotes = $derived(sittingNotes(days).length > 0);
  const found = $derived(sittingNotes(days, query));
</script>

<ScreenTopBar title={t('notes_title')} {onBack} />
<div class="body">
  {#if !hasNotes}
    <p class="hint">{t('notes_empty')}</p>
  {:else}
    <label class="search">
      <span>{t('notes_search')}</span>
      <input type="search" bind:value={query} />
    </label>
    {#if found.length === 0}
      <p class="hint">{t('notes_no_match')}</p>
    {:else}
      <ul class="notes">
        {#each found as note (`${note.date}-${note.slotId}`)}
          <li class="note">
            <h3>{dayTitle(note.date)}</h3>
            <p class="selectable">{note.text}</p>
          </li>
        {/each}
      </ul>
    {/if}
  {/if}
</div>

<style>
  .body {
    display: grid;
    gap: var(--space-md);
    padding: var(--space-lg);
  }

  .search {
    display: grid;
    gap: var(--space-xxs, 2px);
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .search input {
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 12px;
    background: var(--surface-container-highest, var(--surface));
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  .notes {
    display: grid;
    gap: var(--space-md);
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .note {
    display: grid;
    gap: var(--space-xs);
    padding: var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container);
    color: var(--on-surface);
  }

  .note h3 {
    margin: 0;
    font-size: var(--type-title-medium);
    font-weight: 500;
  }

  .note p {
    margin: 0;
    white-space: pre-line;
    overflow-wrap: anywhere;
  }

  .hint {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }
</style>
