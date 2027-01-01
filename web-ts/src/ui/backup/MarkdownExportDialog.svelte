<script lang="ts">
  import { onMount, untrack } from 'svelte';
  import { t } from '../i18n.svelte';
  import type { ExportRange } from '../../data/export';
  import { addDays } from '../../domain/dates';
  import { canShareFiles, shareFile } from '../share';
  import { exportMarkdownFile, markdownFile } from './backup-actions';

  // The days to write as Markdown tables: both ends are included, and an end before the other takes it along.
  // Save makes the file; Cancel and Escape leave everything as it was. `onDone` says whether the file was saved.
  let { today, onClose, onDone }: { today: string; onClose: () => void; onDone: (saved: boolean) => void } = $props();

  let from = $state(untrack(() => addDays(today, -29)));
  let to = $state(untrack(() => today));
  let busy = $state(false);
  let dialog: HTMLDialogElement;
  let closed = false;

  // The file is made ahead: the share sheet opens only straight from the click.
  const shares = canShareFiles();
  let ready = $state.raw<{ name: string; text: string } | null>(null);
  $effect(() => {
    if (!shares || !from || !to) return;
    let stale = false;
    ready = null;
    markdownFile({ from, to }).then(
      (file) => !stale && (ready = file),
      (failure) => console.error(failure),
    );
    return () => (stale = true);
  });

  const shareIt = async () => {
    if (ready && (await shareFile(ready.name, ready.text, 'text/markdown'))) close();
  };

  onMount(() => dialog.showModal());

  const setFrom = (day: string) => {
    from = day;
    if (to < from) to = from;
  };
  const setTo = (day: string) => {
    to = day;
    if (from > to) from = to;
  };

  const close = () => {
    if (closed) return;
    closed = true;
    dialog.close();
    onClose();
  };

  const save = async () => {
    if (!from || !to || busy) return;
    busy = true;
    const range: ExportRange = { from, to };
    let saved = false;
    try {
      saved = await exportMarkdownFile(range);
    } catch (failure) {
      console.error(failure);
    }
    busy = false;
    closed = true;
    dialog.close();
    onDone(saved);
    onClose();
  };
</script>

<dialog bind:this={dialog} class="export" aria-labelledby="markdown-title" onclose={close}>
  <h2 id="markdown-title" class="title">{t('markdown_export_title')}</h2>
  <p class="supporting">{t('markdown_export_supporting')}</p>
  <div class="fields">
    <label>
      <span>{t('markdown_export_from')}</span>
      <input type="date" value={from} max={today} onchange={(event) => setFrom(event.currentTarget.value)} />
    </label>
    <label>
      <span>{t('markdown_export_to')}</span>
      <input type="date" value={to} max={today} onchange={(event) => setTo(event.currentTarget.value)} />
    </label>
  </div>
  <div class="buttons">
    <button type="button" class="cancel" onclick={close}>{t('action_cancel')}</button>
    {#if shares}
      <button type="button" class="cancel" disabled={!ready} onclick={shareIt}>{t('markdown_export_share')}</button>
    {/if}
    <button type="button" class="save" disabled={busy} onclick={save}>{t('markdown_export_save')}</button>
  </div>
</dialog>

<style>
  .export {
    box-sizing: border-box;
    width: min(92vw, 26rem);
    padding: var(--space-xl);
    border: 0;
    border-radius: 16px;
    background: var(--surface-container-high);
    color: var(--on-surface);
  }

  .export::backdrop {
    background: color-mix(in srgb, var(--scrim) 40%, transparent);
  }

  .title {
    margin: 0 0 var(--space-sm);
    font-size: var(--type-headline-small);
    font-weight: 400;
  }

  .supporting {
    margin: 0 0 var(--space-lg);
    color: var(--on-surface-variant);
  }

  .fields {
    display: flex;
    flex-direction: column;
    gap: var(--space-md);
  }

  label {
    display: flex;
    flex-direction: column;
    gap: var(--space-xs);
    color: var(--on-surface-variant);
  }

  input {
    box-sizing: border-box;
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface);
    color: var(--on-surface);
    font: inherit;
  }

  .buttons {
    display: flex;
    justify-content: flex-end;
    gap: var(--space-sm);
    margin-top: var(--space-xl);
  }

  button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    font: inherit;
    cursor: pointer;
  }

  .cancel {
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    border-radius: 8px;
  }

  .save {
    background: var(--primary);
    color: var(--on-primary);
  }

  .save:disabled {
    opacity: 0.6;
    cursor: default;
  }
</style>
