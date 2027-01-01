<script lang="ts">
  import { onMount } from 'svelte';
  import { write } from '../../data/app-db.svelte';
  import type { PresetId } from '../../data/presets';
  import { createPractice, deletePractice, editPractice, findEarlierMalas, setArchived } from '../../data/practices';
  import { findPractice, slotsOfPractice } from '../../data/queries';
  import PrimaryPillButton from '../components/PrimaryPillButton.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import { env } from '../env';
  import { language, t } from '../i18n.svelte';
  import { back, guardLeaving, go } from '../nav.svelte';
  import { HOME, type Route } from '../routes';
  import ColourPicker from './ColourPicker.svelte';
  import ConfirmDialog from './ConfirmDialog.svelte';
  import KindFields from './KindFields.svelte';
  import ReminderTimes from './ReminderTimes.svelte';
  import TemplatesDialog from './TemplatesDialog.svelte';
  import {
    applyTemplate,
    blankForm,
    draftSlot,
    earlierMalasToSave,
    firstFreeTime,
    formOfPractice,
    hasRepeatedTime,
    newPracticeOf,
    signatureOf,
    slotInputsOf,
    type EditorForm,
  } from './editor-form';
  import { deleteBodyOf } from './practice-texts';

  // The form of a new practice (`practiceId` null) or of a stored one. Leaving with changes asks first; a save or a
  // removal can be done once. What is typed is kept while the question is asked.
  let { practiceId, from, addsReminder }: { practiceId: number | null; from: Route; addsReminder: boolean } = $props();

  type Question = { kind: 'discard' } | { kind: 'archive' } | { kind: 'delete'; body: string | null };

  let form = $state<EditorForm>(blankForm());
  // What the form held when it opened: the owner's changes are those that differ from it.
  let baseline = $state<EditorForm>(blankForm());
  const dirty = $derived(signatureOf(form) !== signatureOf(baseline));

  let ready = $state(false);
  let loadError = $state<string | null>(null);
  let nameError = $state(false);
  let saveError = $state<string | null>(null);
  let busy = $state(false);
  let templatesOpen = $state(false);
  let question = $state<Question | null>(null);
  let askCount = 0;

  function patch(changes: Partial<EditorForm>) {
    Object.assign(form, changes);
  }

  onMount(() => {
    const warnBeforeClosing = (event: BeforeUnloadEvent) => {
      if (dirty) event.preventDefault();
    };
    window.addEventListener('beforeunload', warnBeforeClosing);
    const release = guardLeaving(() => {
      if (!dirty) return true;
      question = { kind: 'discard' };
      return false;
    });
    if (practiceId === null) ready = true;
    else void load(practiceId);
    return () => {
      release();
      window.removeEventListener('beforeunload', warnBeforeClosing);
    };
  });

  /** Reads the stored practice into the form, once. Its reminder times are only those that ring. */
  async function load(id: number) {
    try {
      const stored = await write(async (db) => {
        const practice = await findPractice(db.exec, id);
        if (!practice) return null;
        const slots = (await slotsOfPractice(db.exec, id)).filter((s) => s.enabled);
        return { practice, slots, earlier: await findEarlierMalas(db, id) };
      });
      if (!stored) {
        loadError = t('web_practice_not_found');
        return;
      }
      form = formOfPractice(stored.practice, stored.slots, stored.earlier);
      baseline = formOfPractice(stored.practice, stored.slots, stored.earlier);
      if (addsReminder) {
        form.slots = [...form.slots, draftSlot(0, firstFreeTime(new Set(form.slots.map((s) => s.minuteOfDay))))];
      }
      ready = true;
    } catch (failure) {
      console.error(failure);
      loadError = t('web_load_failed');
    }
  }

  function chooseTemplate(id: PresetId) {
    form = applyTemplate(form, id, language());
    nameError = false;
    templatesOpen = false;
  }

  /** Leaves the form: at once when nothing is changed, otherwise after the owner has said so. */
  function leave() {
    if (dirty) question = { kind: 'discard' };
    else back(from);
  }

  async function save() {
    if (busy || !ready) return;
    if (form.name.trim() === '') {
      nameError = true;
      return;
    }
    if (hasRepeatedTime(form.slots)) return;
    busy = true;
    saveError = null;
    const id = form.practiceId;
    const input = newPracticeOf(form);
    const slots = slotInputsOf(form);
    const earlier = earlierMalasToSave(form, baseline);
    try {
      const savedId = await write(async (db) => {
        if (id === null) return createPractice(db, env, input, slots, earlier);
        const { timerMinutes: _unused, ...edit } = input;
        await editPractice(db, env, { ...edit, id }, slots, earlier);
        return id;
      });
      // A new practice opens on its page; an edited one goes back to where it was opened from.
      if (id === null) back({ name: 'practice', practiceId: savedId, from: HOME });
      else back(from);
    } catch (failure) {
      console.error(failure);
      saveError = t('web_save_failed');
      busy = false;
    }
  }

  /** Runs a removal of the stored practice, and then leaves the form. */
  async function removeStored(work: (id: number) => Promise<unknown>) {
    if (busy || form.practiceId === null) return;
    busy = true;
    saveError = null;
    try {
      await work(form.practiceId);
      back(from);
    } catch (failure) {
      console.error(failure);
      saveError = t('web_change_failed');
      busy = false;
    }
  }

  async function askDelete() {
    const ask = ++askCount;
    question = { kind: 'delete', body: null };
    try {
      const body = await write((db) => deleteBodyOf(db, { id: form.practiceId ?? 0, practiceType: form.practiceType }));
      if (ask === askCount && question?.kind === 'delete') question = { kind: 'delete', body };
    } catch (failure) {
      console.error(failure);
      question = null;
      saveError = t('web_change_failed');
    }
  }
</script>

<ScreenTopBar title={t(practiceId === null ? 'practice_editor_title_create' : 'practice_editor_title_edit')} onBack={leave} />

<div class="form">
  {#if loadError}
    <p class="message" role="alert">{loadError}</p>
  {/if}

  <fieldset class="fields" disabled={!ready}>
    {#if practiceId === null}
      <button type="button" class="templates-button" onclick={() => (templatesOpen = true)}>
        {t('presets_title')}
      </button>
    {/if}

    <label class="field">
      <span class="label">{t('practice_editor_name_label')}</span>
      <input
        type="text"
        bind:value={form.name}
        oninput={() => (nameError = false)}
        aria-invalid={nameError}
        aria-describedby={nameError ? 'practice-name-error' : undefined}
        autocomplete="off"
      />
      {#if nameError}
        <span id="practice-name-error" class="error" role="alert">{t('practice_editor_name_error')}</span>
      {/if}
    </label>

    <label class="field">
      <span class="label">{t('practice_editor_notes_label')}</span>
      <textarea rows="3" bind:value={form.notes}></textarea>
    </label>

    <KindFields {form} onChange={patch} />
    <ColourPicker selected={form.colorArgb} onChange={(argb) => patch({ colorArgb: argb })} />
    <ReminderTimes slots={form.slots} onChange={(slots) => patch({ slots })} />
  </fieldset>
</div>

<div class="savebar">
  {#if saveError}
    <p class="message" role="alert">{saveError}</p>
  {/if}
  <PrimaryPillButton text={t('practice_editor_save')} enabled={ready && !busy} onclick={save} />
</div>

<!-- Under the save bar, small and apart: reached only by scrolling to the end, and both ask first. -->
{#if practiceId !== null && ready}
  <div class="removal">
    <button type="button" class="link" disabled={busy} onclick={() => (question = { kind: 'archive' })}>
      {t('practice_list_archive')}
    </button>
    <button type="button" class="link destructive" disabled={busy} onclick={askDelete}>
      {t('practice_list_delete')}
    </button>
  </div>
{/if}

{#if templatesOpen}
  <TemplatesDialog onChoose={chooseTemplate} onDismiss={() => (templatesOpen = false)} />
{/if}

{#if question?.kind === 'discard'}
  <ConfirmDialog
    title={t('practice_editor_discard_title')}
    body={t('practice_editor_discard_body')}
    confirmLabel={t('practice_editor_discard_confirm')}
    destructive
    onConfirm={() => {
      question = null;
      back(from);
    }}
    onCancel={() => (question = null)}
  />
{:else if question?.kind === 'archive'}
  <ConfirmDialog
    title={t('practice_archive_title')}
    body={dirty ? `${t('practice_archive_body')} ${t('practice_archive_unsaved')}` : t('practice_archive_body')}
    confirmLabel={t('practice_list_archive')}
    onConfirm={() => {
      question = null;
      void removeStored((id) => write((db) => setArchived(db, env, id, true)));
    }}
    onCancel={() => (question = null)}
  />
{:else if question?.kind === 'delete'}
  <ConfirmDialog
    title={t('practice_delete_dialog_title', form.name)}
    body={question.body ?? ''}
    confirmLabel={t('practice_delete_dialog_confirm')}
    destructive
    confirmDisabled={question.body === null}
    onConfirm={() => {
      question = null;
      void removeStored((id) => write((db) => deletePractice(db, env, id)));
    }}
    onCancel={() => (question = null)}
  />
{/if}

<style>
  .form {
    box-sizing: border-box;
    padding: var(--space-sm) var(--space-lg) var(--space-xl);
  }

  .fields {
    display: grid;
    gap: var(--space-xl);
    margin: 0;
    padding: 0;
    border: 0;
    min-width: 0;
  }

  .field {
    display: grid;
    gap: var(--space-xs);
  }

  .label {
    color: var(--on-surface-variant);
    font-size: var(--type-label-large);
  }

  input[type='text'],
  textarea {
    box-sizing: border-box;
    width: 100%;
    padding: var(--space-md);
    border: 1px solid var(--outline);
    border-radius: 8px;
    background: var(--surface-container-highest);
    color: var(--on-surface);
    font: inherit;
    font-size: var(--type-body-large);
  }

  input[type='text'] {
    min-height: var(--dimen-field);
    padding: 0 var(--space-md);
  }

  input[aria-invalid='true'] {
    border-color: var(--error);
  }

  .error {
    color: var(--error);
    font-size: var(--type-body-medium);
  }

  .templates-button {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-lg);
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
    border: 0;
    border-radius: 8px;
    background: color-mix(in srgb, var(--primary) 12%, transparent);
  }

  .removal {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: var(--space-xl);
    padding: var(--space-xl) var(--space-lg);
  }

  .link {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-sm);
    border: 0;
    background: none;
    color: var(--on-surface-variant);
    font: inherit;
    font-size: var(--type-body-medium);
    text-decoration: underline;
    cursor: pointer;
  }

  .link.destructive {
    color: var(--error);
  }

  button:disabled {
    cursor: default;
    opacity: 0.6;
  }

  .savebar {
    position: sticky;
    bottom: 0;
    box-sizing: border-box;
    padding: var(--space-md) var(--space-lg) calc(var(--space-md) + env(safe-area-inset-bottom));
    background: var(--surface);
  }

  .message {
    margin: 0 0 var(--space-sm);
    padding: var(--space-md);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
    font-size: var(--type-body-medium);
  }
</style>
