<script lang="ts">
  // The rows of the web app in Settings: the install, the notifications, the reminders while the app is closed, and the
  // permanent storage. Each row says the state and has the one button that changes it; the state is read when shown.
  import { onMount } from 'svelte';
  import SectionHeader from '../components/SectionHeader.svelte';
  import SettingsRowDivider from '../components/SettingsRowDivider.svelte';
  import SettingsSwitchRow from '../components/SettingsSwitchRow.svelte';
  import { t, type TextKey } from '../i18n.svelte';
  import { install, installOption, promptInstall } from '../../pwa/install.svelte';
  import { askForNotifications, notificationStatus, refreshNotifications, notifications } from '../../pwa/notify.svelte';
  import { findPushKey, pushOffered, push, turnPushOff, turnPushOn } from '../../pwa/push.svelte';
  import { refreshPush } from '../../pwa/reminders.svelte';
  import { gongOn, remindersPaused, setGongOn, setRemindersPaused } from '../../pwa/reminder-settings';
  import { dismissPersistOffer, readPersistState, requestPersist } from '../../pwa/persist';
  import { persistHintFor, type PersistState } from '../../pwa/persist-rules';
  import type { NotificationStatus } from '../../pwa/notice-rules';
  import { withHint } from '../pwa/pwa-texts';

  let persist = $state<PersistState | null>(null);
  // The reminders' switches, as WebReminders.kt has them; the state is read when shown.
  let paused = $state(remindersPaused());
  let gong = $state(gongOn());

  onMount(() => {
    refreshNotifications();
    void findPushKey();
    void readPersistState(false).then((state) => (persist = state));
  });

  const NOTIFICATION_TEXT: Record<NotificationStatus, TextKey> = {
    ON: 'web_notifications_on',
    OFF: 'web_notifications_off',
    DENIED: 'web_notifications_denied',
    UNSUPPORTED: 'web_notifications_unsupported',
  };

  // The switch turns on from the click itself: the browser asks for the notifications only then.
  const onPush = (on: boolean) => {
    if (!on) {
      void turnPushOff();
      return;
    }
    void turnPushOn().then((done) => {
      if (done) void refreshPush();
    });
  };

  // Paused, no reminder is posted and the plan for the closed app is empty; the plan is made again at once.
  const onPaused = (on: boolean) => {
    setRemindersPaused(on);
    paused = on;
    void refreshPush();
  };
  const onGong = (on: boolean) => {
    setGongOn(on);
    gong = on;
  };

  // The request goes out at once, from the click; its answer is shown when it comes.
  const allowPersist = () => {
    void requestPersist().then((granted) => {
      if (!persist) return;
      if (granted) persist = { ...persist, persisted: true };
      else {
        dismissPersistOffer();
        persist = { ...persist, dismissed: true };
      }
    });
  };
</script>

<SectionHeader title={t('web_settings_app_title')} />

{#if install.macSafari && !install.installed}
  <div class="row">
    <span class="name">
      {t('web_install_title')}
      <span class="support">{t('web_install_mac_text')}</span>
    </span>
  </div>
  <SettingsRowDivider />
{:else if installOption() !== 'NONE'}
  <div class="row">
    <span class="name">
      {t('web_install_title')}
      <span class="support">
        {#if installOption() === 'INSTALLED'}{t('web_install_installed')}{:else if installOption() === 'GUIDE'}{t('web_install_text')}{:else}{t('web_install_offer')}{/if}
      </span>
    </span>
    {#if installOption() === 'PROMPT'}
      <button type="button" class="action" onclick={promptInstall}>{t('web_install_button')}</button>
    {/if}
  </div>
  <SettingsRowDivider />
{/if}

<div class="row">
  <span class="name">
    {t('web_notifications_title')}
    <span class="support">{t(NOTIFICATION_TEXT[notificationStatus()])}</span>
  </span>
  {#if notifications.permission === 'default'}
    <button type="button" class="action" onclick={askForNotifications}>{t('web_notifications_allow')}</button>
  {/if}
</div>
<SettingsRowDivider />

<SectionHeader title={t('menu_reminders')} />

<SettingsSwitchRow title={t('web_reminders_pause')} checked={paused} onchange={onPaused} />
<SettingsRowDivider />
<SettingsSwitchRow title={t('web_reminders_sound')} checked={gong} onchange={onGong} />
<SettingsRowDivider />

{#if paused}
  <div class="row">
    <span class="name">{t('today_paused')}</span>
    <button type="button" class="action" onclick={() => onPaused(false)}>{t('web_sitting_resume')}</button>
  </div>
  <SettingsRowDivider />
{/if}

{#if pushOffered()}
  <SettingsSwitchRow
    title={t('web_push_title')}
    subtitle={t('web_push_text')}
    checked={push.on}
    onchange={onPush}
  />
  <SettingsRowDivider />
{/if}

{#if persist}
  {#if !persist.supported}
    <div class="row">
      <span class="name">
        {t('web_persist_title')}
        <span class="support">{t('web_persist_unsupported')}</span>
      </span>
    </div>
  {:else}
    <div class="row">
      <span class="name">
        {t('web_persist_title')}
        <span class="support">{withHint(t(persist.persisted ? 'web_persist_on' : 'web_persist_off'), persistHintFor(persist.browser, persist.installed))}</span>
      </span>
      {#if !persist.persisted}
        <button type="button" class="action" onclick={allowPersist}>{t('web_persist_allow')}</button>
      {/if}
    </div>
  {/if}
  <SettingsRowDivider />
{/if}

<style>
  .row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-md);
    box-sizing: border-box;
    width: 100%;
    min-height: var(--dimen-settings-row);
    padding: var(--space-md) var(--space-lg);
    color: var(--on-surface);
  }

  .name {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-width: 0;
    font-size: var(--type-body-large);
    line-height: 1.5rem;
  }

  .support {
    color: var(--on-surface-variant);
    font-size: var(--type-body-medium);
    line-height: 1.25rem;
  }

  .action {
    flex: none;
    min-height: var(--dimen-min-touch-target);
    padding: 0 var(--space-sm);
    border: 0;
    background: none;
    color: var(--primary);
    font: inherit;
    font-size: var(--type-label-large);
    font-weight: 500;
    cursor: pointer;
  }
</style>
