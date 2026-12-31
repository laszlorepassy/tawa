<script lang="ts">
  // The notes over the app, in the order of the released app: a new version, the permanent storage, the notifications,
  // the come-back reminder, and the install offer (or the iPhone guide). Each has its buttons; none blocks the app.
  import { live } from '../../data/app-db.svelte';
  import { allPractices } from '../../data/queries';
  import { dismissPersistOffer, readPersistState, requestPersist } from '../../pwa/persist';
  import { persistNoticeFor, type PersistState } from '../../pwa/persist-rules';
  import { askForNotifications, offerNotifications, putOffNotifications } from '../../pwa/notify.svelte';
  import { dismissInstallOffer, installNotice, promptInstall } from '../../pwa/install.svelte';
  import { comeBack, dismissComeBack } from '../../pwa/reminders.svelte';
  import { takeUpdate, updates } from '../../pwa/updates.svelte';
  import { t } from '../i18n.svelte';
  import Notice from './Notice.svelte';
  import { withHint } from './pwa-texts';

  // The notice about the storage is asked only once there are records to keep: the first start is not greeted with a warning.
  const practices = live((db) => allPractices(db.exec));

  let persist = $state<PersistState | null>(null);
  let refusedThisVisit = $state(false);
  $effect(() => {
    void readPersistState(false).then((state) => (persist = state));
  });

  const persistNotice = $derived(persist ? persistNoticeFor({ ...persist, refused: refusedThisVisit }) : { kind: 'HIDDEN' as const });
  const hasRecords = $derived((practices.value?.length ?? 0) > 0);

  // The request goes out at once, from the click; only its answer is waited for.
  const allowPersist = () => {
    const answer = requestPersist();
    void answer.then((granted) => {
      if (!persist) return;
      if (granted) {
        persist = { ...persist, persisted: true };
        refusedThisVisit = false;
      } else {
        dismissPersistOffer();
        refusedThisVisit = true;
        persist = { ...persist, dismissed: true };
      }
    });
  };
  const laterPersist = () => {
    dismissPersistOffer();
    if (persist) persist = { ...persist, dismissed: true };
  };
</script>

<div class="stack">
  {#if updates.waiting}
    <Notice message={t('web_update_offer')}>
      <button type="button" onclick={takeUpdate}>{t('web_update_button')}</button>
    </Notice>
  {/if}

  {#if hasRecords && persistNotice.kind === 'ASK'}
    <Notice message={withHint(t('web_persist_text'), persistNotice.hint)}>
      <button type="button" onclick={laterPersist}>{t('web_persist_later')}</button>
      <button type="button" onclick={allowPersist}>{t('web_persist_allow')}</button>
    </Notice>
  {:else if hasRecords && persistNotice.kind === 'REFUSED'}
    <Notice message={withHint(t('web_persist_refused'), persistNotice.hint)}>
      <button type="button" onclick={() => (refusedThisVisit = false)}>{t('web_backup_dismiss')}</button>
    </Notice>
  {:else if hasRecords && persistNotice.kind === 'UNSUPPORTED'}
    <Notice message={t('web_persist_unsupported')}>
      <button type="button" onclick={laterPersist}>{t('web_backup_dismiss')}</button>
    </Notice>
  {/if}

  {#if offerNotifications()}
    <Notice message={t('web_notifications_prompt')}>
      <button type="button" onclick={putOffNotifications}>{t('web_notifications_later')}</button>
      <button type="button" onclick={askForNotifications}>{t('web_notifications_allow')}</button>
    </Notice>
  {/if}

  {#if comeBack.shown}
    <Notice message={t('come_back_message')}>
      <button type="button" onclick={dismissComeBack}>{t('web_backup_dismiss')}</button>
    </Notice>
  {/if}

  {#if installNotice() === 'PROMPT'}
    <Notice message={t('web_install_offer')}>
      <button type="button" onclick={dismissInstallOffer}>{t('web_notifications_later')}</button>
      <button type="button" onclick={promptInstall}>{t('web_install_button')}</button>
    </Notice>
  {:else if installNotice() === 'GUIDE' || installNotice() === 'MAC'}
    <Notice message={t(installNotice() === 'MAC' ? 'web_install_mac_text' : 'web_install_text')}>
      <button type="button" onclick={dismissInstallOffer}>{t('web_notifications_later')}</button>
    </Notice>
  {/if}
</div>

<style>
  /* Above the app's bottom bar, and clear of the home indicator. The stack takes no room when it is empty. */
  .stack {
    position: fixed;
    left: 0;
    right: 0;
    bottom: calc(88px + env(safe-area-inset-bottom));
    z-index: 10;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: var(--space-sm);
    padding: 0 var(--space-md);
    box-sizing: border-box;
    pointer-events: none;
  }
</style>
