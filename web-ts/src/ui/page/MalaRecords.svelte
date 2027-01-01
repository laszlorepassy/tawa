<script lang="ts">
  import type { MalaRecord } from '../../data/entries';
  import type { LocalDate } from '../../domain/model';
  import { RECORDS_AT_FIRST, shownMalaRecords } from '../../domain/mala-records';
  import Icon from '../Icon.svelte';
  import { language, t } from '../i18n.svelte';
  import { clockText, malasText } from '../practice/practice-texts';
  import { shortDay } from './page-texts';

  // When malas of the practice were recorded, newest first: those of today, or the last few. Opened with its title.
  let { records, today }: { records: MalaRecord[]; today: LocalDate } = $props();

  let open = $state(false);
  let whole = $state(false);

  const all = $derived(shownMalaRecords(records, today));
  const shown = $derived(open ? (whole ? all : all.slice(0, RECORDS_AT_FIRST)) : []);

  const dayOf = (date: LocalDate): string =>
    new Intl.DateTimeFormat(language(), { month: 'long', day: 'numeric' }).format(new Date(`${date}T12:00:00`));

  const amountOf = (malas: number, day: LocalDate | null, syncd: boolean): string => {
    let text = `${malas < 0 ? '−' : ''}${malasText(Math.abs(malas))}`;
    if (day !== null) text = t('mala_record_of_day', text, dayOf(day));
    return syncd ? t('mala_record_synced', text) : text;
  };
</script>

{#if records.length > 0}
  <section class="card">
    <button type="button" class="toggle" aria-expanded={open} onclick={() => (open = !open)}>
      {t('mala_records')}<Icon name={open ? 'ChevronUp' : 'ChevronDown'} size="1.25rem" />
    </button>
    {#if open}
      <ul class="records">
        {#each shown as record, index (index)}
          <li>
            <span class="time">
              {record.recordedOn ? `${shortDay(record.recordedOn)} ` : ''}{clockText(record.minuteOfDay)}
            </span>
            <span class="amount">{amountOf(record.malas, record.day, record.isFromSync)}</span>
          </li>
        {/each}
      </ul>
      {#if !whole && shown.length < all.length}
        <button type="button" class="link" onclick={() => (whole = true)}>{t('mala_records_all', all.length)}</button>
      {/if}
    {/if}
  </section>
{/if}

<style>
  .card {
    display: grid;
    gap: var(--space-sm);
    padding: var(--space-lg);
    border-radius: 16px;
    background: var(--surface-container-low);
    color: var(--on-surface);
  }

  .toggle {
    display: flex;
    align-items: center;
    gap: var(--space-xs);
    min-height: var(--dimen-min-touch-target);
    padding: 0;
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-title-medium);
    text-align: start;
    cursor: pointer;
  }

  .records {
    display: grid;
    gap: var(--space-xs);
    margin: 0;
    padding: 0;
    list-style: none;
  }

  .records li {
    display: flex;
    flex-wrap: wrap;
    justify-content: space-between;
    gap: var(--space-sm);
    font-size: var(--type-body-medium);
  }

  .time {
    color: var(--on-surface-variant);
  }

  .link {
    justify-self: start;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    font: inherit;
    cursor: pointer;
    border-radius: 8px;
  }
</style>
