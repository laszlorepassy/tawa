<script lang="ts">
  import { live, today, write } from '../../data/app-db.svelte';
  import type { PracticeRow } from '../../data/rows';
  import { arrangePractices, deletePractice, setArchived } from '../../data/practices';
  import { isGoalMet } from '../../domain/today';
  import PracticeDot from '../components/PracticeDot.svelte';
  import PracticeRowGround from '../components/PracticeRowGround.svelte';
  import ScreenTopBar from '../components/ScreenTopBar.svelte';
  import MoreButton, { type MoreItem } from '../components/MoreButton.svelte';
  import Icon from '../Icon.svelte';
  import { env } from '../env';
  import { language, t } from '../i18n.svelte';
  import { go } from '../nav.svelte';
  import { HOME } from '../routes';
  import { PRACTICE_COLORS } from '../theme';
  import ConfirmDialog from './ConfirmDialog.svelte';
  import { readPracticeList, sortPractices } from './practice-list';
  import { deleteBodyOf, practiceInfoText } from './practice-texts';

  // The screen the app opens on: the practices in the owner's order, what is done of each today, and the archive,
  // the order and the free timer. Every change is one database write; a second tap waits for the first.
  const data = live((db) => readPracticeList(db, today()));

  let showArchived = $state(false);
  let ordering = $state(false);
  let busy = $state(false);
  let message = $state<string | null>(null);
  let deleting = $state<PracticeRow | null>(null);
  let deleteBody = $state<string | null>(null);
  let askCount = 0;

  const sorted = $derived(data.value ? sortPractices(data.value.practices, data.value.places, language()) : []);
  const active = $derived(sorted.filter((p) => !p.archived));
  const archived = $derived(sorted.filter((p) => p.archived));
  const activeIds = $derived(active.map((p) => p.id));

  const menu = $derived<MoreItem[]>([
    ...(active.length > 0 ? [{ label: t('practice_list_add_practice'), onClick: create }] : []),
    ...(active.length > 1 ? [{ label: t('practice_order'), onClick: () => (ordering = true) }] : []),
    { label: t('practice_list_archived'), onClick: () => (showArchived = true) },
  ]);

  function create() {
    go({ name: 'editor', practiceId: null, from: HOME, addsReminder: false });
  }

  function open(practice: PracticeRow) {
    go({ name: 'practice', practiceId: practice.id, from: HOME });
  }

  /** Runs one change; a second one waits until it is done, and a failure is said, not hidden. */
  async function change(work: () => Promise<unknown>) {
    if (busy) return;
    busy = true;
    message = null;
    try {
      await work();
    } catch (failure) {
      console.error(failure);
      message = t('web_change_failed');
    } finally {
      busy = false;
    }
  }

  function move(ids: number[], from: number, to: number) {
    const next = [...ids];
    const [moved] = next.splice(from, 1);
    if (moved === undefined) return;
    next.splice(to, 0, moved);
    void change(() => write((db) => arrangePractices(db, next)));
  }

  /** Asks before a deletion, and says what goes with the practice once it has been read. */
  async function askDelete(practice: PracticeRow) {
    const ask = ++askCount;
    deleting = practice;
    deleteBody = null;
    try {
      const body = await write((db) => deleteBodyOf(db, practice));
      if (ask === askCount) deleteBody = body;
    } catch (failure) {
      console.error(failure);
      deleting = null;
      message = t('web_change_failed');
    }
  }

  function confirmDelete(practice: PracticeRow) {
    deleting = null;
    void change(() => write((db) => deletePractice(db, env, practice.id)));
  }

  function infoOf(practice: PracticeRow): string {
    const list = data.value;
    return list ? practiceInfoText(practice, list.rows.get(practice.id), list.mantras.get(practice.id), list.today) : '';
  }

  function isDone(practice: PracticeRow): boolean {
    const row = data.value?.rows.get(practice.id);
    return row !== undefined && isGoalMet(row);
  }
</script>

<ScreenTopBar title={t(showArchived ? 'practice_list_archived' : 'menu_practices')} onBack={showArchived ? () => (showArchived = false) : undefined}>
  {#snippet actions()}
    {#if ordering}
      <button type="button" class="text-action" onclick={() => (ordering = false)}>{t('practice_order_done')}</button>
    {:else if !showArchived && data.value}
      <MoreButton items={menu} />
    {/if}
  {/snippet}
</ScreenTopBar>

{#if !data.value}
  <progress class="loading" aria-label={t('menu_practices')}></progress>
{:else if showArchived}
  {#if message}<p class="message" role="alert">{message}</p>{/if}
  {#if archived.length === 0}
    <p class="empty">{t('practice_list_empty_archived')}</p>
  {:else}
    <ul class="list">
      {#each archived as practice (practice.id)}
        <li class="archived">
          <PracticeDot color={practice.colorArgb} />
          <span class="name">{practice.name}</span>
          <button type="button" class="action" disabled={busy} onclick={() => change(() => write((db) => setArchived(db, env, practice.id, false)))}>
            {t('practice_list_unarchive')}
          </button>
          <button type="button" class="action destructive" disabled={busy} onclick={() => askDelete(practice)}>
            {t('practice_list_delete')}
          </button>
        </li>
      {/each}
    </ul>
  {/if}
{:else if ordering}
  <ul class="list">
    {#each active as practice, place (practice.id)}
      <li class="ordering">
        <PracticeDot color={practice.colorArgb} />
        <span class="name">{practice.name}</span>
        <button type="button" class="icon" disabled={busy || place === 0} aria-label={t('practice_move_up', practice.name)} onclick={() => move(activeIds, place, place - 1)}>
          <Icon name="ChevronUp" />
        </button>
        <button type="button" class="icon" disabled={busy || place === activeIds.length - 1} aria-label={t('practice_move_down', practice.name)} onclick={() => move(activeIds, place, place + 1)}>
          <Icon name="ChevronDown" />
        </button>
      </li>
    {/each}
  </ul>
{:else}
  {#if message}<p class="message" role="alert">{message}</p>{/if}
  <ul class="list">
    {#if active.length === 0}
      <li class="empty-block">
        <p class="empty">{t('practice_list_empty_active')}</p>
        <button type="button" class="add" onclick={create}>+ {t('practice_list_add_practice')}</button>
      </li>
    {/if}
    {#each active as practice (practice.id)}
      <li>
        <PracticeRowGround isDone={isDone(practice)}>
          <button type="button" class="row" onclick={() => open(practice)}>
            <PracticeDot color={practice.colorArgb} />
            <span class="text">
              <span class="name">{practice.name}</span>
              <span class="info">{infoOf(practice)}</span>
            </span>
            {#if isDone(practice)}<Icon name="Check" />{/if}
          </button>
        </PracticeRowGround>
      </li>
    {/each}
    <li>
      <PracticeRowGround>
        <button type="button" class="row" onclick={() => go({ name: 'freeTimer' })}>
          <PracticeDot color={PRACTICE_COLORS.GREY} />
          <span class="text">
            <span class="name">{t('timer_open_practice')}</span>
            <span class="info">{t('free_timer_supporting')}</span>
          </span>
        </button>
      </PracticeRowGround>
    </li>
  </ul>
{/if}

{#if deleting}
  <ConfirmDialog
    title={t('practice_delete_dialog_title', deleting.name)}
    body={deleteBody ?? ''}
    confirmLabel={t('practice_delete_dialog_confirm')}
    destructive
    confirmDisabled={deleteBody === null}
    onConfirm={() => deleting && confirmDelete(deleting)}
    onCancel={() => (deleting = null)}
  />
{/if}

<style>
  .loading {
    display: block;
    width: 2.5rem;
    margin: var(--space-xxl) auto;
  }

  .list {
    margin: 0;
    padding: var(--space-xs) 0 var(--space-xl);
    list-style: none;
  }

  .list > li + li {
    border-top: 1px solid var(--outline-variant);
  }

  .row {
    display: flex;
    align-items: center;
    gap: var(--space-md);
    box-sizing: border-box;
    width: 100%;
    min-height: 4rem;
    padding: var(--space-sm) var(--space-lg);
    border: 0;
    background: none;
    color: var(--on-surface);
    font: inherit;
    text-align: start;
    cursor: pointer;
  }

  .text {
    display: grid;
    min-width: 0;
    flex: 1;
    gap: var(--space-xxs, 2px);
  }

  .name {
    overflow-wrap: anywhere;
    font-size: var(--type-body-large);
  }

  .info {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
  }

  .ordering,
  .archived {
    display: flex;
    align-items: center;
    gap: var(--space-sm);
    min-height: 4rem;
    padding: 0 var(--space-md) 0 var(--space-lg);
  }

  .ordering .name,
  .archived .name {
    flex: 1;
    min-width: 0;
    font-size: var(--type-body-large);
  }

  .icon,
  .action,
  .text-action,
  .add {
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-md);
    border: 0;
    border-radius: 8px;
    background: none;
    color: var(--primary);
    font: inherit;
    font-weight: 400;
    cursor: pointer;
  }

  .icon {
    display: grid;
    place-items: center;
    width: var(--dimen-min-touch-target);
    padding: 0;
  }

  .action,
  .text-action,
  .add {
    background: color-mix(in srgb, currentColor 12%, transparent);
  }

  .action.destructive {
    color: var(--error);
  }

  button:disabled {
    color: color-mix(in srgb, var(--on-surface) 38%, transparent);
    cursor: default;
  }

  .empty-block {
    display: grid;
    justify-items: start;
    gap: var(--space-sm);
    padding: var(--space-lg);
  }

  .empty {
    margin: 0;
    padding: var(--space-lg);
    color: var(--on-surface-variant);
    font-size: var(--type-body-large);
  }

  .empty-block .empty {
    padding: 0;
  }

  .message {
    margin: var(--space-md) var(--space-lg) 0;
    padding: var(--space-md);
    border-radius: 12px;
    background: var(--error-container);
    color: var(--on-error-container);
    font-size: var(--type-body-medium);
  }
</style>
