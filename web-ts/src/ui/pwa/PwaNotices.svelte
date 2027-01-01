<script lang="ts">
  // The notes over the app, one at a time: the come-back reminder, the weekly backup, the permanent storage,
  // the notifications, and the install offer (or the iPhone guide). Those that ask for a permission, the installation
  // among them, are dialogs that cover the page (PermissionDialog); the others are at the bottom and block nothing.
  import { untrack } from 'svelte';
  import { live } from '../../data/app-db.svelte';
  import { allPractices, allSlots } from '../../data/queries';
  import { dismissPersistOffer, readPersistState, requestPersist } from '../../pwa/persist';
  import { persistNoticeFor, type PersistState } from '../../pwa/persist-rules';
  import { askForNotifications, notifications, offerNotifications, putOffNotifications } from '../../pwa/notify.svelte';
  import { closeInstallAsk, dismissInstallOffer, installAsk, installNotice, promptInstall } from '../../pwa/install.svelte';
  import { findPushKey, push, pushAsk, turnPushOnQuietly } from '../../pwa/push.svelte';
  import { folderDialogDue, pushAutoDue } from '../../pwa/permission-rules';
  import { comeBack, dismissComeBack, refreshPush } from '../../pwa/reminders.svelte';
  import { allowFolder, folderBackup, putOffFolder } from '../backup/folder-backup.svelte';
  import { putOffWeeklyBackup, saveWeeklyBackup, weeklyNotice } from '../backup/weekly-download.svelte';
  import { t } from '../i18n.svelte';
  import Notice from './Notice.svelte';
  import PermissionDialog from './PermissionDialog.svelte';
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

  // The reminders of the closed app are not asked about: they are turned on once the notifications are allowed.
  const slots = live((db) => allSlots(db.exec));
  const hasReminder = $derived(slots.value?.some((slot) => slot.enabled) ?? false);
  // The relay's key is asked for early, so that it is at hand at the click that allows the notifications.
  $effect(() => {
    if (hasReminder && !push.on && !push.declined) void findPushKey();
  });
  const pushOn = () =>
    void turnPushOnQuietly().then((done) => {
      if (done) void refreshPush();
    });
  $effect(() => {
    const due = pushAutoDue({ hasReminder, on: push.on, declined: push.declined, triedThisVisit: pushAsk.thisVisit, permission: notifications.permission });
    if (due && push.key !== null) untrack(pushOn);
  });
  // Straight from the click, as some browsers subscribe only within one.
  const allowNotifications = () => {
    if (push.key === null || push.declined) {
      void askForNotifications();
      return;
    }
    putOffNotifications();
    pushOn();
  };

  // A page opened for installing (the web site's button) says nothing else until that is settled.
  let waiting = $state(false);
  const notNow = () => {
    dismissInstallOffer();
    closeInstallAsk();
  };
  const askText = $derived.by(() => {
    switch (installAsk()) {
      case 'PREPARING':
        return t('web_install_preparing');
      case 'IPHONE':
        return t('web_install_text');
      case 'MAC':
        return t('web_install_mac_text');
      case 'DONE':
        return t('web_install_done');
      default:
        return t('web_install_other');
    }
  });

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
  {#if installAsk() === 'BUTTON'}
    <PermissionDialog
      message={t('web_install_offer')}
      laterLabel={t('web_notifications_later')}
      onLater={notNow}
      allowLabel={t('web_install_button')}
      onAllow={promptInstall}
    />
  {:else if installAsk() === 'PREPARING' && waiting}
    <!-- The tap that the browser asks for has been made: the window stays until the button can be shown. -->
    <PermissionDialog message={t('web_install_waiting')} allowLabel={t('web_notifications_later')} onAllow={notNow} />
  {:else if installAsk() === 'PREPARING'}
    <PermissionDialog message={askText} allowLabel={t('web_backup_dismiss')} onAllow={() => (waiting = true)} />
  {:else if installAsk() !== 'NONE'}
    <PermissionDialog message={askText} allowLabel={t('web_backup_dismiss')} onAllow={closeInstallAsk} />
  {:else if comeBack.shown}
    <Notice message={t('come_back_message')}>
      <button type="button" onclick={dismissComeBack}>{t('web_backup_dismiss')}</button>
    </Notice>
  {:else if folderDialogDue(folderBackup)}
    <PermissionDialog
      message={t('web_folder_permission')}
      laterLabel={t('web_notifications_later')}
      onLater={putOffFolder}
      allowLabel={t('web_folder_allow')}
      onAllow={() => void allowFolder()}
    />
  {:else if weeklyNotice.due}
    <Notice message={t('web_weekly_due_text')}>
      <button type="button" onclick={putOffWeeklyBackup}>{t('web_notifications_later')}</button>
      <button type="button" onclick={() => void saveWeeklyBackup().catch(console.error)}>{t('mala_count_save')}</button>
    </Notice>
  {:else if hasRecords && persistNotice.kind === 'ASK'}
    <PermissionDialog
      message={withHint(t('web_persist_text'), persistNotice.hint)}
      laterLabel={t('web_persist_later')}
      onLater={laterPersist}
      allowLabel={t('web_persist_allow')}
      onAllow={allowPersist}
    />
  {:else if hasRecords && persistNotice.kind === 'REFUSED'}
    <PermissionDialog
      message={withHint(t('web_persist_refused'), persistNotice.hint)}
      allowLabel={t('web_backup_dismiss')}
      onAllow={() => (refusedThisVisit = false)}
    />
  {:else if hasRecords && persistNotice.kind === 'UNSUPPORTED'}
    <Notice message={t('web_persist_unsupported')}>
      <button type="button" onclick={laterPersist}>{t('web_backup_dismiss')}</button>
    </Notice>
  {:else if offerNotifications(hasReminder)}
    <PermissionDialog
      message={t('web_notifications_prompt')}
      laterLabel={t('web_notifications_later')}
      onLater={putOffNotifications}
      allowLabel={t('web_notifications_allow')}
      onAllow={allowNotifications}
    />
  {:else if installNotice() === 'PROMPT'}
    <PermissionDialog
      message={t('web_install_offer')}
      laterLabel={t('web_notifications_later')}
      onLater={dismissInstallOffer}
      allowLabel={t('web_install_button')}
      onAllow={promptInstall}
    />
  {:else if installNotice() === 'GUIDE' || installNotice() === 'MAC'}
    <PermissionDialog
      message={t(installNotice() === 'MAC' ? 'web_install_mac_text' : 'web_install_text')}
      allowLabel={t('web_backup_dismiss')}
      onAllow={dismissInstallOffer}
    />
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
