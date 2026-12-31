<script lang="ts">
  // The notes over the app, one at a time: a new version, the come-back reminder, the weekly backup, the permanent storage,
  // the reminders of the closed app, the notifications, and the install offer (or the iPhone guide). None blocks the app.
  import { live } from '../../data/app-db.svelte';
  import { allPractices, allSlots } from '../../data/queries';
  import { dismissPersistOffer, readPersistState, requestPersist } from '../../pwa/persist';
  import { persistNoticeFor, type PersistState } from '../../pwa/persist-rules';
  import { askForNotifications, notifications, offerNotifications, putOffNotifications } from '../../pwa/notify.svelte';
  import { dismissInstallOffer, installNotice, promptInstall } from '../../pwa/install.svelte';
  import { findPushKey, forgetLostPush, push, turnPushOn } from '../../pwa/push.svelte';
  import { comeBack, dismissComeBack, refreshPush } from '../../pwa/reminders.svelte';
  import { allowFolder, folderBackup } from '../backup/folder-backup.svelte';
  import { putOffWeeklyBackup, saveWeeklyBackup, weeklyNotice } from '../backup/weekly-download.svelte';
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
  // Put off until the next visit.
  let folderPutOff = $state(false);
  const hasRecords = $derived((practices.value?.length ?? 0) > 0);

  // The reminders of the closed app are offered once there is a reminder to tell of.
  const PUSH_OFFER_KEY = 'tawa.push-offer-dismissed';
  const slots = live((db) => allSlots(db.exec));
  const hasReminder = $derived(slots.value?.some((slot) => slot.enabled) ?? false);
  let pushDismissed = $state(localStorage.getItem(PUSH_OFFER_KEY) !== null);
  const pushWanted = $derived(hasReminder && !push.on && !pushDismissed && notifications.permission !== 'denied');
  $effect(() => {
    if (pushWanted || push.lost) void findPushKey();
  });
  const dismissPushOffer = () => {
    localStorage.setItem(PUSH_OFFER_KEY, '1');
    pushDismissed = true;
    // Not asked about the notifications right after.
    putOffNotifications();
  };
  // Straight from the click: the browser asks for the notifications within it.
  const allowPush = () => {
    void turnPushOn().then((done) => {
      if (done) void refreshPush();
    });
  };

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
  {:else if comeBack.shown}
    <Notice message={t('come_back_message')}>
      <button type="button" onclick={dismissComeBack}>{t('web_backup_dismiss')}</button>
    </Notice>
  {:else if folderBackup.needsPermission && !folderPutOff}
    <Notice message={t('web_folder_permission')}>
      <button type="button" onclick={() => (folderPutOff = true)}>{t('web_notifications_later')}</button>
      <button type="button" onclick={() => void allowFolder()}>{t('web_folder_allow')}</button>
    </Notice>
  {:else if weeklyNotice.due}
    <Notice message={t('web_weekly_due_text')}>
      <button type="button" onclick={putOffWeeklyBackup}>{t('web_notifications_later')}</button>
      <button type="button" onclick={() => void saveWeeklyBackup().catch(console.error)}>{t('mala_count_save')}</button>
    </Notice>
  {:else if hasRecords && persistNotice.kind === 'ASK'}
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
  {:else if push.lost && push.key !== null}
    <Notice message={t('web_push_lost')}>
      <button type="button" onclick={forgetLostPush}>{t('web_notifications_later')}</button>
      <button type="button" onclick={allowPush}>{t('web_push_turn_on')}</button>
    </Notice>
  {:else if pushWanted && push.key !== null}
    <Notice message={t('web_push_offer')}>
      <button type="button" onclick={dismissPushOffer}>{t('web_notifications_later')}</button>
      <button type="button" onclick={allowPush}>{t('web_push_turn_on')}</button>
    </Notice>
  {:else if offerNotifications()}
    <Notice message={t('web_notifications_prompt')}>
      <button type="button" onclick={putOffNotifications}>{t('web_notifications_later')}</button>
      <button type="button" onclick={askForNotifications}>{t('web_notifications_allow')}</button>
    </Notice>
  {:else if installNotice() === 'PROMPT'}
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
