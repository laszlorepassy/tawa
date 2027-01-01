<script lang="ts">
  import MenuPage from '../components/MenuPage.svelte';
  import SettingsNavigationRow from '../components/SettingsNavigationRow.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import SettingsSwitchRow from '../components/SettingsSwitchRow.svelte';
  import ConfirmDialog from '../practice/ConfirmDialog.svelte';
  import { language, t } from '../i18n.svelte';
  import { exportBackup, importText, restoreLatestCopy, type Failure, type ImportResult } from './backup-actions';
  import { latestCopy } from './safety-copies';
  import MarkdownExportDialog from './MarkdownExportDialog.svelte';
  import { allowFolder, chooseFolder, folderBackup, folderBackupSupported, forgetFolder } from './folder-backup.svelte';
  import { setWeeklyBackupOn, weeklyBackupOn } from './weekly-download.svelte';
  import { today as todayOf } from '../../data/app-db.svelte';

  // The backup screen: the exports, the import and the copy of the data from before it, and the weekly download.
  let { onBack }: { onBack: () => void } = $props();

  type Message = { text: string; failed: boolean; undoable: boolean };
  let message = $state<Message | null>(null);
  // The data from before the last import, for Undo; kept as long as this screen lives.
  let replaced = $state<string | null>(null);
  let pendingFile = $state<File | null>(null);
  let restoring = $state(false);
  let markdownOpen = $state(false);
  let copy = $state(latestCopy());
  let weekly = $state(weeklyBackupOn());
  let busy = $state(false);
  let fileInput: HTMLInputElement;

  const failureText = (failure: Failure): string => {
    switch (failure.kind) {
      case 'unreadable':
        return t('portability_import_error_unreadable_file');
      case 'malformed':
        return t('portability_import_error_malformed_file');
      case 'unsupportedVersion':
        return t('portability_import_error_unsupported_version', failure.fileVersion);
      case 'noSafetyCopy':
        return t('portability_import_error_no_safety_copy');
    }
  };

  const longDate = (savedAt: string): string =>
    new Intl.DateTimeFormat(language(), { year: 'numeric', month: 'long', day: 'numeric' }).format(
      new Date(`${savedAt.slice(0, 10)}T12:00:00`),
    );

  const folderText = (): string => {
    const name = folderBackup.name ?? '';
    if (folderBackup.failed) return t('web_folder_failed', name);
    if (folderBackup.savedAt === null) return t('web_folder_chosen', name);
    const when = new Intl.DateTimeFormat(language(), { dateStyle: 'medium', timeStyle: 'short' }).format(folderBackup.savedAt);
    return t('web_folder_saved', name, when);
  };

  const reportImport = (result: ImportResult) => {
    if (result.ok) {
      replaced = result.replaced;
      message = { text: t('portability_import_success'), failed: false, undoable: true };
    } else {
      message = { text: failureText(result.failure), failed: true, undoable: replaced !== null };
    }
    copy = latestCopy();
  };

  const runExport = async () => {
    busy = true;
    let saved = false;
    try {
      saved = await exportBackup();
    } catch (failure) {
      console.error(failure);
    }
    busy = false;
    message = saved
      ? { text: t('portability_export_success'), failed: false, undoable: false }
      : { text: t('portability_export_failed'), failed: true, undoable: false };
  };

  const onPicked = (event: Event & { currentTarget: HTMLInputElement }) => {
    pendingFile = event.currentTarget.files?.[0] ?? null;
    event.currentTarget.value = '';
  };

  const confirmImport = async () => {
    const file = pendingFile;
    pendingFile = null;
    if (!file) return;
    busy = true;
    let text: string | null = null;
    try {
      text = await file.text();
    } catch {
      text = null;
    }
    reportImport(text === null ? { ok: false, failure: { kind: 'unreadable' } } : await importText(text));
    busy = false;
  };

  const confirmRestore = async () => {
    restoring = false;
    busy = true;
    const result = await restoreLatestCopy();
    busy = false;
    if (result !== null) reportImport(result);
  };

  const undo = async () => {
    if (replaced === null) return;
    busy = true;
    const result = await importText(replaced, false);
    busy = false;
    if (result.ok) {
      replaced = null;
      message = { text: t('portability_import_undone'), failed: false, undoable: false };
    } else {
      message = { text: t('portability_import_undo_failed'), failed: true, undoable: true };
    }
  };

  const markdownDone = (saved: boolean) => {
    message = saved
      ? { text: t('markdown_export_saved'), failed: false, undoable: false }
      : { text: t('markdown_export_failed'), failed: true, undoable: false };
  };

  const toggleWeekly = (on: boolean) => {
    setWeeklyBackupOn(on);
    weekly = on;
  };
</script>

<MenuPage title={t('export_title')} {onBack}>
  <div class="content">
    <SettingsNavigationRow title={t('markdown_export_title')} subtitle={t('markdown_export_supporting')} onclick={() => (markdownOpen = true)} />
    <SettingsRowDivider />
    <SettingsNavigationRow
      title={t('portability_export_action')}
      subtitle={t('portability_export_supporting')}
      onclick={() => void runExport()}
    />
    <SettingsRowDivider />
    <SettingsNavigationRow title={t('portability_import_action')} onclick={() => fileInput.click()} />
    <SettingsRowDivider />
    {#if copy}
      <SettingsNavigationRow
        title={t('portability_restore_action')}
        subtitle={t('portability_restore_supporting', longDate(copy.savedAt))}
        onclick={() => (restoring = true)}
      />
      <SettingsRowDivider />
    {/if}

    <input bind:this={fileInput} type="file" accept="application/json,.json" hidden onchange={onPicked} />

    {#if message}
      <div class="message" role="status">
        <p class={[message.failed && 'failed']}>{message.text}</p>
        <div class="actions">
          {#if message.undoable && replaced !== null}
            <button type="button" onclick={() => void undo()} disabled={busy}>{t('portability_import_undo')}</button>
          {/if}
          <button type="button" onclick={() => (message = null)}>{t('action_dismiss')}</button>
        </div>
      </div>
    {/if}

    {#if folderBackupSupported()}
      <!-- One block: what it does and where it stands, with its buttons under it. -->
      <section class="folder">
        <h2>{t('web_folder_title')}</h2>
        <p>{folderBackup.name === null ? t('web_folder_supporting') : folderText()}</p>
        {#if folderBackup.needsPermission}<p>{t('web_folder_permission')}</p>{/if}
        <div class="choices">
          {#if folderBackup.needsPermission}
            <button type="button" onclick={() => void allowFolder()}>{t('web_folder_allow')}</button>
          {/if}
          <button type="button" onclick={() => void chooseFolder()}>{t('web_folder_choose')}</button>
          {#if folderBackup.name !== null}
            <button type="button" onclick={() => void forgetFolder()}>{t('web_folder_stop')}</button>
          {/if}
        </div>
      </section>
      <SettingsRowDivider />
    {/if}

    <SettingsSwitchRow title={t('web_weekly_title')} checked={weekly} onchange={toggleWeekly} />
  </div>
</MenuPage>

{#if pendingFile}
  <ConfirmDialog
    title={t('portability_import_confirm_title')}
    body={t('portability_import_confirm_body')}
    confirmLabel={t('portability_import_confirm_action')}
    destructive
    onConfirm={() => void confirmImport()}
    onCancel={() => (pendingFile = null)}
  />
{/if}

{#if restoring}
  <ConfirmDialog
    title={t('portability_restore_action')}
    body={t('portability_restore_confirm_body')}
    confirmLabel={t('portability_import_confirm_action')}
    destructive
    onConfirm={() => void confirmRestore()}
    onCancel={() => (restoring = false)}
  />
{/if}

{#if markdownOpen}
  <MarkdownExportDialog today={todayOf()} onClose={() => (markdownOpen = false)} onDone={markdownDone} />
{/if}

<style>
  .content {
    display: flex;
    flex-direction: column;
    padding: var(--space-sm) 0 var(--space-xl);
  }

  .message {
    margin: var(--space-md) var(--space-lg) 0;
    color: var(--on-surface-variant);
  }

  .message p {
    margin: 0;
    line-height: 1.5rem;
  }

  .message .failed {
    color: var(--error);
  }

  .folder {
    padding: var(--space-md) var(--space-lg);
  }

  .folder h2 {
    margin: 0;
    font-size: var(--type-body-large);
    font-weight: 400;
    line-height: 1.5rem;
  }

  .folder p {
    margin: 0;
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
    overflow-wrap: anywhere;
  }

  .choices {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-sm);
    margin-top: var(--space-sm);
  }

  .choices button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    color: var(--primary);
    font: inherit;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: var(--space-sm);
    margin-top: var(--space-sm);
  }

  .actions button {
    font: inherit;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, currentColor 12%, transparent);
    color: var(--primary);
    cursor: pointer;
  }
</style>
